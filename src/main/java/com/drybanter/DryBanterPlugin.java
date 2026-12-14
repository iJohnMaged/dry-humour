package com.drybanter;

import com.google.common.collect.ImmutableSet;
import com.google.gson.Gson;
import com.google.inject.Provides;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Named;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.ScriptID;
import net.runelite.api.Skill;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.CommandExecuted;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.NpcLootReceived;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.client.util.Text;
import net.runelite.http.api.loottracker.LootRecordType;

@Slf4j
@PluginDescriptor(
	name = "Dry Humour",
	description = "Your character roasts your dry streak overhead, based on the collection log items you are missing. Client-side only.",
	tags = {"dry", "humour", "humor", "dryness", "dry streak", "drop rate", "luck", "rng", "spoon", "collection log", "clog", "pet",
		"overhead", "funny", "banter", "boss", "raids", "clue"}
)
public class DryBanterPlugin extends Plugin
{
	static final String BARRONITE = "barronite";
	static final String WINTERTODT = "wintertodt";
	private static final String WINTERTODT_KC = "wintertodt.kc";
	/** Ticks a pet message waits for its loot (some bosses' loot comes up to 10 ticks after death). */
	static final int PET_TICKS = 12;
	/** Ticks a pet waits for a reward chest claimed well after the pet message (about a minute). */
	static final int CLAIM_PET_TICKS = 100;
	/** Sources whose loot event fires when a reward chest is claimed, after the pet message. */
	private static final Set<String> CLAIMED_LATER = ImmutableSet.of("fortis-colosseum", "doom-of-mokhaiotl");
	private static final int[] TOB_ORBS = {
		VarbitID.TOB_CLIENT_P0, VarbitID.TOB_CLIENT_P1, VarbitID.TOB_CLIENT_P2, VarbitID.TOB_CLIENT_P3, VarbitID.TOB_CLIENT_P4};

	@Inject
	private Client client;

	@Inject
	private DryBanterConfig config;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ItemManager itemManager;

	@Inject
	private Gson gson;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	@Named("developerMode")
	private boolean developerMode;

	private DevCommands devCommands;

	private SourceCatalog catalog;
	private CollectionLog collectionLog;
	private BanterEngine engine;
	private Speaker speaker;
	private DepositWatcher deposits;
	private final RaidTracker raids = new RaidTracker();
	private Source lastSource;
	private int lastAttemptTick = Integer.MIN_VALUE;
	/** Tick of a pet message waiting for its loot event, or MIN_VALUE. */
	private int petTick = Integer.MIN_VALUE;
	/** A new pet named by a "New item added" message, waiting for the next loot of a source with that pet. */
	private String namedPet;
	/** Tick the same-tick branch last credited a pet, so its log message doesn't credit it again. */
	private int petCreditTick = Integer.MIN_VALUE;

	@Provides
	DryBanterConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(DryBanterConfig.class);
	}

	@Override
	protected void startUp()
	{
		catalog = SourceCatalog.load(gson);
		StreakStore store = new ProfileStore(configManager);
		collectionLog = new CollectionLog(store);
		Random random = new Random();
		engine = new BanterEngine(collectionLog, store, new LinePicker(BanterLines.load(gson), random), random,
			System::currentTimeMillis);
		engine.setTicks(client::getTickCount);
		speaker = new Speaker(client, chatMessageManager);
		deposits = new DepositWatcher(ItemID.CAMDOZAAL_BARRONITE_DEPOSIT);
		devCommands = new DevCommands(catalog, engine,
			text -> client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", text, null),
			line -> speaker.say(line, config.overhead(), config.chatbox()));
	}

	@Subscribe
	public void onCommandExecuted(CommandExecuted event)
	{
		if (developerMode && DevCommands.COMMAND.equalsIgnoreCase(event.getCommand()))
		{
			engine.setChattiness(config.chattiness());
			devCommands.run(event.getArguments());
		}
	}

	@Override
	protected void shutDown()
	{
		catalog = null;
		engine = null;
		lastSource = null;
		petTick = Integer.MIN_VALUE;
		namedPet = null;
		petCreditTick = Integer.MIN_VALUE;
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		collectionLog.reload();
		lastSource = null;
		petTick = Integer.MIN_VALUE;
		namedPet = null;
		petCreditTick = Integer.MIN_VALUE;
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() != GameState.LOGGED_IN)
		{
			deposits.reset();
		}
	}

	@Subscribe
	public void onNpcLootReceived(NpcLootReceived event)
	{
		Source source = catalog.byNpc(event.getNpc().getId(), event.getNpc().getName());
		if (source != null)
		{
			attempt(source, 1, names(event.getItems()));
		}
	}

	@Subscribe
	public void onLootReceived(LootReceived event)
	{
		// NPC kills already arrive as NpcLootReceived
		if (event.getType() == LootRecordType.NPC)
		{
			return;
		}
		Source source = catalog.byEvent(event.getName());
		if (source == null)
		{
			return;
		}
		if (source.isRaid())
		{
			attempt(source, 1, names(event.getItems()), raids.takeChance(source.getRaid()));
			return;
		}
		int attempts = WINTERTODT.equals(source.getId()) ? wintertodtGames() : Math.max(1, event.getAmount());
		attempt(source, attempts, names(event.getItems()));
	}

	/**
	 * The reward cart holds the rewards of several games and is looted in several goes, so count
	 * the games since the last cart loot from the Wintertodt kill count.
	 */
	private int wintertodtGames()
	{
		int kc = client.getVarpValue(VarPlayerID.TOTAL_WINTERTODT_KILLS);
		StreakStore store = new ProfileStore(configManager);
		int last = store.getInt(WINTERTODT_KC);
		store.setInt(WINTERTODT_KC, kc);
		return wintertodtGames(last, kc);
	}

	static int wintertodtGames(int lastKc, int kc)
	{
		if (lastKc <= 0 || kc <= 0 || kc < lastKc)
		{
			return 1;
		}
		return kc - lastKc;
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
		{
			return;
		}
		String message = Text.removeTags(event.getMessage());
		raids.onGameMessage(message);
		String item = CollectionLog.newItem(message);
		if (item != null)
		{
			int tick = client.getTickCount();
			collectionLog.addFromMessage(item, tick);
			boolean justCredited = petCreditTick != Integer.MIN_VALUE && tick - petCreditTick <= PET_TICKS;
			if (catalog.byPet(item) != null && !justCredited)
			{
				// A new pet: still new whenever its loot is counted (a chest claimed minutes later)
				settleNamedPet();
				collectionLog.keepMissing(item);
				namedPet = item;
			}
			return;
		}
		if (PetMessages.isPetDrop(message))
		{
			int tick = client.getTickCount();
			if (lastSource != null && lastSource.pet() != null && lastAttemptTick == tick)
			{
				// The loot came first this tick
				attempt(lastSource, 0, Collections.singletonList(lastSource.pet().getName()));
			}
			else
			{
				// Usually the pet message comes first: it belongs to the next attempt
				petTick = tick;
			}
		}
	}

	@Subscribe
	public void onScriptPostFired(ScriptPostFired event)
	{
		if (event.getScriptId() != ScriptID.COLLECTION_DRAW_LIST)
		{
			return;
		}
		Widget items = client.getWidget(InterfaceID.Collection.ITEMS);
		if (items == null || items.getDynamicChildren() == null)
		{
			return;
		}
		Map<String, Boolean> page = new LinkedHashMap<>();
		for (Widget w : items.getDynamicChildren())
		{
			String name = Text.removeTags(w.getName());
			if (!name.isEmpty())
			{
				// Missing items are drawn faded
				page.put(name, w.getOpacity() == 0);
			}
		}
		collectionLog.readPage(page);
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		trackRaids();
		if (!config.skilling())
		{
			return;
		}
		ItemContainer inv = client.getItemContainer(InventoryID.INV);
		Map<Integer, Integer> counts = new HashMap<>();
		if (inv != null)
		{
			for (Item item : inv.getItems())
			{
				if (item.getId() >= 0)
				{
					counts.merge(item.getId(), item.getQuantity(), Integer::sum);
				}
			}
		}
		DepositWatcher.Crush crush = deposits.tick(counts, client.getSkillExperience(Skill.SMITHING));
		if (crush.getDeposits() > 0)
		{
			List<String> gained = new ArrayList<>();
			for (int id : crush.getGainedItemIds())
			{
				gained.add(itemManager.getItemComposition(id).getName());
			}
			attempt(catalog.byId(BARRONITE), crush.getDeposits(), gained);
		}
	}

	/** Remembers raid points, party size and raid level while inside a raid. */
	private void trackRaids()
	{
		if (client.getVarbitValue(VarbitID.RAIDS_CLIENT_INDUNGEON) == 1)
		{
			raids.cox(client.getVarpValue(VarPlayerID.RAIDS_PLAYERSCORE));
		}
		if (client.getVarbitValue(VarbitID.TOA_CLIENT_PARTYSTATUS) > 0)
		{
			raids.toa(client.getVarbitValue(VarbitID.TOA_CLIENT_RAID_LEVEL),
				client.getVarpValue(VarPlayerID.TOA_PERSONAL_CONTRIBUTION));
		}
		if (client.getVarbitValue(VarbitID.TOB_CLIENT_PARTYSTATUS) > 0)
		{
			int players = 0;
			for (int orb : TOB_ORBS)
			{
				players += client.getVarbitValue(orb) != 0 ? 1 : 0;
			}
			raids.tobParty(players);
		}
	}

	private void attempt(Source source, int attempts, Collection<String> items)
	{
		attempt(source, attempts, items, source.getRaidChance());
	}

	private void attempt(Source source, int attempts, Collection<String> items, double raidChance)
	{
		if (source == null)
		{
			return;
		}
		// Any matched loot, even one that adds no attempts (a later loot of the same Wintertodt cart),
		// takes a waiting pet if it is this source's, and ends the wait either way
		int tick = client.getTickCount();
		lastSource = source;
		lastAttemptTick = tick;
		boolean gotPet = source.pet() != null && petWaiting(source, tick);
		petTick = Integer.MIN_VALUE;
		if (gotPet)
		{
			petCreditTick = tick;
		}
		if (source.pet() != null && items.contains(source.pet().getName()))
		{
			petCreditTick = tick;
		}
		if (!enabled(source.getCategory()))
		{
			if (gotPet)
			{
				// Not counted, so the pet must not stay "missing"
				settleNamedPet();
			}
			return;
		}
		if (gotPet)
		{
			// The engine counts the pet and settles it in the log
			namedPet = null;
			items = new ArrayList<>(items);
			items.add(source.pet().getName());
		}
		engine.setChattiness(config.chattiness());
		String line = engine.onAttempts(source, attempts, items, raidChance);
		log.debug("{} +{} (dry {}): {}", source.getId(), attempts, engine.dryCount(source), line);
		if (line != null)
		{
			speaker.say(line, config.overhead(), config.chatbox());
		}
	}

	private void settleNamedPet()
	{
		if (namedPet != null)
		{
			collectionLog.settle(namedPet);
			namedPet = null;
		}
	}

	/**
	 * A pet arrived for this loot: a log message named this source's pet (no time limit: Doom's chest
	 * can be claimed several delve levels later), or a pet message came with the loot. That message
	 * doesn't say which pet, so it must be recent (a skilling pet at a minigame must not count), except
	 * for chests claimed well after the kill.
	 */
	private boolean petWaiting(Source source, int tick)
	{
		Unique pet = source.pet();
		if (namedPet != null && (namedPet.equalsIgnoreCase(pet.getName()) || namedPet.equalsIgnoreCase(pet.logName())))
		{
			return true;
		}
		int window = CLAIMED_LATER.contains(source.getId()) ? CLAIM_PET_TICKS : PET_TICKS;
		return petTick != Integer.MIN_VALUE && tick - petTick <= window;
	}

	private boolean enabled(Category category)
	{
		switch (category)
		{
			case BOSS:
				return config.bosses();
			case RAID:
				return config.raids();
			case CLUE:
				return config.clues();
			case MINIGAME:
				return config.minigames();
			case MONSTER:
				return config.monsters();
			case SKILLING:
				return config.skilling();
			default:
				return false;
		}
	}

	private List<String> names(Collection<ItemStack> items)
	{
		List<String> out = new ArrayList<>();
		for (ItemStack stack : items)
		{
			out.add(itemManager.getItemComposition(stack.getId()).getName());
		}
		return out;
	}
}
