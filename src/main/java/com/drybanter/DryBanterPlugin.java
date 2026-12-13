package com.drybanter;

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
	name = "Dry Banter",
	description = "Your character comments on how dry you are going for a drop. Client-side only.",
	tags = {"dry", "drop", "luck", "banter", "overhead", "collection log", "funny", "clue"}
)
public class DryBanterPlugin extends Plugin
{
	static final String BARRONITE = "barronite";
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
	private long lastAttemptAt;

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
		speaker = new Speaker(client);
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
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		collectionLog.reload();
		lastSource = null;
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
		attempt(source, Math.max(1, event.getAmount()), names(event.getItems()));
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
			collectionLog.add(item);
			return;
		}
		if (PetMessages.isPetDrop(message) && lastSource != null
			&& System.currentTimeMillis() - lastAttemptAt <= PetMessages.WINDOW_MILLIS)
		{
			Unique pet = lastSource.pet();
			if (pet != null)
			{
				attempt(lastSource, 0, Collections.singletonList(pet.getName()));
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
		if (source == null || !enabled(source.getCategory()))
		{
			return;
		}
		if (attempts > 0)
		{
			lastSource = source;
			lastAttemptAt = System.currentTimeMillis();
		}
		engine.setChattiness(config.chattiness());
		String line = engine.onAttempts(source, attempts, items, raidChance);
		log.debug("{} +{} (dry {}): {}", source.getId(), attempts, engine.dryCount(source), line);
		if (line != null)
		{
			speaker.say(line, config.overhead(), config.chatbox());
		}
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
