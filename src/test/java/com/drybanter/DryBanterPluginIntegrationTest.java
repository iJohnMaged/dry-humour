package com.drybanter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.google.gson.Gson;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameTick;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.NpcLootReceived;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.http.api.loottracker.LootRecordType;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

/** The plugin wired to mocked RuneLite services, driven by game events. */
public class DryBanterPluginIntegrationTest
{
	private static final int HAMMER_ID = ItemID.IMCANDO_HAMMER_BROKEN;
	private static final int SHARDS_ID = 1;
	private static final int BONES_ID = 2;
	private static final int ARMOUR_ID = 3;
	private static final int VISAGE_ID = 4;

	private final Client client = mock(Client.class);
	private final Player player = mock(Player.class);
	private final ConfigManager configManager = mock(ConfigManager.class);
	private final ItemManager itemManager = mock(ItemManager.class);
	private final net.runelite.client.chat.ChatMessageManager chatMessageManager =
		mock(net.runelite.client.chat.ChatMessageManager.class);
	private int tick;
	private final Map<String, String> profile = new HashMap<>();
	private final Map<Integer, String> itemNames = new HashMap<>();
	private boolean bosses = true;
	private boolean developerMode = true;
	private DryBanterPlugin plugin;

	@Before
	public void setUp()
	{
		when(client.getLocalPlayer()).thenReturn(player);
		when(player.getName()).thenReturn("Me");
		when(configManager.getRSProfileConfiguration(eq(DryBanterConfig.GROUP), anyString()))
			.thenAnswer(a -> profile.get(a.getArgument(1)));
		org.mockito.Mockito.doAnswer(a ->
		{
			profile.put(a.getArgument(1), String.valueOf((Object) a.getArgument(2)));
			return null;
		}).when(configManager).setRSProfileConfiguration(eq(DryBanterConfig.GROUP), anyString(), org.mockito.ArgumentMatchers.any());

		itemNames.put(HAMMER_ID, "Imcando hammer (broken)");
		itemNames.put(SHARDS_ID, "Barronite shards");
		itemNames.put(BONES_ID, "Superior dragon bones");
		itemNames.put(ARMOUR_ID, "Ahrim's hood");
		itemNames.put(VISAGE_ID, "Skeletal visage");
		when(client.getTickCount()).thenAnswer(a -> tick);
		when(itemManager.getItemComposition(anyInt())).thenAnswer(a ->
		{
			ItemComposition c = mock(ItemComposition.class);
			when(c.getName()).thenReturn(itemNames.getOrDefault((Integer) a.getArgument(0), "Junk"));
			return c;
		});

		DryBanterConfig config = new DryBanterConfig()
		{
			@Override
			public boolean bosses()
			{
				return bosses;
			}
		};
		plugin = new DryBanterPlugin();
		Guice.createInjector(new AbstractModule()
		{
			@Override
			protected void configure()
			{
				bind(Client.class).toInstance(client);
				bind(DryBanterConfig.class).toInstance(config);
				bind(ConfigManager.class).toInstance(configManager);
				bind(ItemManager.class).toInstance(itemManager);
				bind(net.runelite.client.chat.ChatMessageManager.class).toInstance(chatMessageManager);
				bind(Gson.class).toInstance(new Gson());
				bindConstant().annotatedWith(com.google.inject.name.Names.named("developerMode")).to(developerMode);
			}
		}).injectMembers(plugin);
		plugin.startUp();
	}

	private void killVorkath(int... itemIds)
	{
		NPC npc = mock(NPC.class);
		when(npc.getId()).thenReturn(8061);
		when(npc.getName()).thenReturn("Vorkath");
		ItemStack[] stacks = Arrays.stream(itemIds).mapToObj(id -> new ItemStack(id, 1)).toArray(ItemStack[]::new);
		plugin.onNpcLootReceived(new NpcLootReceived(npc, Arrays.asList(stacks)));
	}

	private static ChatMessage game(String text)
	{
		return new ChatMessage(null, ChatMessageType.GAMEMESSAGE, "", text, null, 0);
	}

	private String saidOverhead()
	{
		ArgumentCaptor<String> line = ArgumentCaptor.forClass(String.class);
		verify(player, org.mockito.Mockito.atLeastOnce()).setOverheadText(line.capture());
		return line.getValue();
	}

	@Test
	public void passingTwiceTheRateSpeaksOverheadAndInChat()
	{
		double rate = Dryness.combinedRate(SourceCatalog.load(new Gson()).byId("vorkath").getUniques());
		profile.put("dry.vorkath", "1071");
		profile.put("exp.vorkath", Double.toString(2 - rate / 2));
		killVorkath(BONES_ID);
		assertEquals("1072", profile.get("dry.vorkath"));
		assertNotNull(saidOverhead());
		verify(player).setOverheadCycle(Speaker.OVERHEAD_CYCLES);
		// In the chatbox as a game message, never as public chat other plugins could relay
		ArgumentCaptor<net.runelite.client.chat.QueuedMessage> chat =
			ArgumentCaptor.forClass(net.runelite.client.chat.QueuedMessage.class);
		verify(chatMessageManager).queue(chat.capture());
		assertEquals(ChatMessageType.GAMEMESSAGE, chat.getValue().getType());
		assertTrue(chat.getValue().getRuneLiteFormattedMessage().contains("Me"));
		verify(client, org.mockito.Mockito.never()).addChatMessage(eq(ChatMessageType.PUBLICCHAT), anyString(),
			anyString(), org.mockito.ArgumentMatchers.any());
	}

	@Test
	public void petMessageAfterAKillIsARelief()
	{
		profile.put("dry.vorkath", "40");
		killVorkath(BONES_ID);
		plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		assertEquals("0", profile.get("dry.vorkath"));
		assertTrue(profile.get(CollectionLog.KEY).contains("vorki"));
	}

	@Test
	public void petMessageBeforeTheKillBelongsToThatKill()
	{
		profile.put("dry.vorkath", "40");
		tick = 10;
		plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		tick = 11;
		killVorkath(BONES_ID);
		assertEquals("0", profile.get("dry.vorkath"));
		assertTrue(profile.get(CollectionLog.KEY).contains("vorki"));
	}

	@Test
	public void petMessageIsNotCreditedToAnOlderOrMuchLaterKill()
	{
		profile.put("dry.vorkath", "40");
		tick = 5;
		killVorkath(BONES_ID);
		tick = 8;
		plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		assertEquals("41", profile.get("dry.vorkath"));
		tick = 30;
		killVorkath(BONES_ID);
		assertEquals("42", profile.get("dry.vorkath"));
		assertEquals(null, profile.get(CollectionLog.KEY));
	}

	@Test
	public void collectionLogMessageBeforeTheDropStillCountsAsTheDrop()
	{
		profile.put("dry.vorkath", "600");
		profile.put("exp.vorkath", "0.3");
		tick = 3;
		plugin.onChatMessage(game("New item added to your collection log: <col=ef1020>Skeletal visage</col>"));
		killVorkath(VISAGE_ID);
		// A relief: dryness starts over (a duplicate would have made it 601)
		assertEquals("0", profile.get("dry.vorkath"));
		assertNotNull(saidOverhead());

		// Much later the same item is a real duplicate
		tick = 100;
		killVorkath(VISAGE_ID);
		assertEquals("1", profile.get("dry.vorkath"));
	}

	@Test
	public void wintertodtCountsGamesSinceTheLastCartLoot()
	{
		profile.put("wintertodt.kc", "10");
		when(client.getVarpValue(net.runelite.api.gameval.VarPlayerID.TOTAL_WINTERTODT_KILLS)).thenReturn(14);
		LootReceived cart = new LootReceived("Reward cart (Wintertodt)", -1, LootRecordType.EVENT,
			Collections.singletonList(new ItemStack(BONES_ID, 1)), 1, null);
		plugin.onLootReceived(cart);
		assertEquals("4", profile.get("dry.wintertodt"));
		// Looting the rest of the same cart adds no games
		plugin.onLootReceived(cart);
		assertEquals("4", profile.get("dry.wintertodt"));
	}

	@Test
	public void petMessageThenALaterLootOfTheSameCart()
	{
		petOnALaterLootOfTheSameCart(true);
	}

	@Test
	public void laterLootOfTheSameCartThenThePetMessage()
	{
		petOnALaterLootOfTheSameCart(false);
	}

	private void petOnALaterLootOfTheSameCart(boolean messageFirst)
	{
		profile.put("wintertodt.kc", "10");
		when(client.getVarpValue(net.runelite.api.gameval.VarPlayerID.TOTAL_WINTERTODT_KILLS)).thenReturn(16);
		LootReceived cart = new LootReceived("Reward cart (Wintertodt)", -1, LootRecordType.EVENT,
			Collections.singletonList(new ItemStack(BONES_ID, 1)), 1, null);
		tick = 50;
		plugin.onLootReceived(cart);
		assertEquals("6", profile.get("dry.wintertodt"));

		// The third loot of the same cart (no new games) brings the Phoenix
		tick = 52;
		if (messageFirst)
		{
			plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
			plugin.onLootReceived(cart);
		}
		else
		{
			plugin.onLootReceived(cart);
			plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		}
		assertEquals("0", profile.get("dry.wintertodt"));
		assertTrue(profile.get(CollectionLog.KEY).contains("phoenix"));
	}

	@Test
	public void petFromABossWhoseChestIsClaimedLater()
	{
		profile.put("dry.fortis-colosseum", "12");
		tick = 200;
		plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		tick = 220;
		plugin.onLootReceived(new LootReceived("Fortis Colosseum", -1, LootRecordType.EVENT,
			Collections.singletonList(new ItemStack(BONES_ID, 1)), 1, null));
		assertEquals("0", profile.get("dry.fortis-colosseum"));
		assertTrue(profile.get(CollectionLog.KEY).contains("smol heredit"));
	}

	@Test
	public void newPetNamedInTheLogBeforeTheChestIsStillARelief()
	{
		profile.put("dry.fortis-colosseum", "12");
		tick = 200;
		plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		plugin.onChatMessage(game("New item added to your collection log: Smol heredit"));
		tick = 260;
		plugin.onLootReceived(colosseum());
		// A relief, not a duplicate: the streak starts over
		assertEquals("0", profile.get("dry.fortis-colosseum"));

		// Claiming another chest later is not a second pet
		tick = 400;
		plugin.onLootReceived(colosseum());
		assertEquals("1", profile.get("dry.fortis-colosseum"));
	}

	@Test
	public void skillingPetAtAMinigameIsNotItsPet()
	{
		profile.put("dry.tempoross", "30");
		tick = 100;
		plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		tick = 120;
		plugin.onLootReceived(new LootReceived("Reward pool (Tempoross)", -1, LootRecordType.EVENT,
			Collections.singletonList(new ItemStack(BONES_ID, 1)), 1, null));
		assertEquals("31", profile.get("dry.tempoross"));
		assertEquals(null, profile.get(CollectionLog.KEY));
	}

	@Test
	public void anyMatchedLootEndsTheWaitForAPet()
	{
		profile.put("dry.fortis-colosseum", "12");
		tick = 100;
		plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		tick = 102;
		killVorkath(BONES_ID);
		assertTrue("the kill took Vorki", profile.get(CollectionLog.KEY).contains("vorki"));
		tick = 120;
		plugin.onLootReceived(colosseum());
		assertEquals("13", profile.get("dry.fortis-colosseum"));
		assertTrue(!profile.get(CollectionLog.KEY).contains("smol"));
	}

	@Test
	public void lootFromASwitchedOffSourceAlsoEndsTheWait()
	{
		bosses = false;
		setUp();
		profile.put("dry.reward-casket-master", "50");
		tick = 100;
		plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		tick = 101;
		killVorkath(BONES_ID);
		tick = 102;
		plugin.onLootReceived(new LootReceived("Clue Scroll (Master)", -1, LootRecordType.EVENT,
			Collections.singletonList(new ItemStack(BONES_ID, 1)), 1, null));
		assertEquals("51", profile.get("dry.reward-casket-master"));
	}

	@Test
	public void namedPetWaitsForAChestClaimedMinutesLater()
	{
		profile.put("dry.doom-of-mokhaiotl", "8");
		tick = 100;
		plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		plugin.onChatMessage(game("New item added to your collection log: Dom"));
		tick = 900;
		plugin.onLootReceived(new LootReceived("Doom of Mokhaiotl", -1, LootRecordType.EVENT,
			Collections.singletonList(new ItemStack(BONES_ID, 1)), 1, null));
		assertEquals("0", profile.get("dry.doom-of-mokhaiotl"));
	}

	@Test
	public void phoenixNamedAtTheEndOfAGameCountsAtTheCart()
	{
		profile.put("dry.wintertodt", "300");
		profile.put("wintertodt.kc", "10");
		when(client.getVarpValue(net.runelite.api.gameval.VarPlayerID.TOTAL_WINTERTODT_KILLS)).thenReturn(11);
		tick = 100;
		plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		plugin.onChatMessage(game("New item added to your collection log: Phoenix"));
		tick = 400;
		plugin.onLootReceived(new LootReceived("Reward cart (Wintertodt)", -1, LootRecordType.EVENT,
			Collections.singletonList(new ItemStack(BONES_ID, 1)), 1, null));
		assertEquals("0", profile.get("dry.wintertodt"));
	}

	@Test
	public void petIsNotCreditedTwiceWhenTheLogMessageComesLast()
	{
		profile.put("dry.vorkath", "40");
		tick = 10;
		killVorkath(BONES_ID);
		plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		plugin.onChatMessage(game("New item added to your collection log: Vorki"));
		assertEquals("0", profile.get("dry.vorkath"));
		tick = 50;
		killVorkath(BONES_ID);
		assertEquals("1", profile.get("dry.vorkath"));
	}

	@Test
	public void bossLootDelayedAfterDeathStillGetsThePet()
	{
		profile.put("dry.vorkath", "40");
		tick = 10;
		plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		tick = 20;
		killVorkath(BONES_ID);
		assertEquals("0", profile.get("dry.vorkath"));
	}

	@Test
	public void namedPetFromSwitchedOffContentDoesNotStayMissing()
	{
		bosses = false;
		setUp();
		tick = 10;
		plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		plugin.onChatMessage(game("New item added to your collection log: Vorki"));
		killVorkath(BONES_ID);
		// The saved log has Vorki; the plugin's own view must agree long after
		assertTrue(profile.get(CollectionLog.KEY).contains("vorki"));
		bosses = true;
		tick = 500;
		profile.put("dry.vorkath", "10");
		plugin.onChatMessage(game("You have a funny feeling like you would have been followed."));
		killVorkath(BONES_ID);
		// A duplicate Vorki: the streak goes on (if it were still "missing" this would be a relief, 0)
		assertEquals("11", profile.get("dry.vorkath"));
	}

	@Test
	public void logMessageTicksAfterTheCreditDoesNotCreditAgain()
	{
		profile.put("dry.vorkath", "40");
		tick = 10;
		plugin.onChatMessage(game("You have a funny feeling like you're being followed."));
		killVorkath(BONES_ID);
		assertEquals("0", profile.get("dry.vorkath"));
		tick = 12;
		plugin.onChatMessage(game("New item added to your collection log: Vorki"));
		tick = 60;
		killVorkath(BONES_ID);
		assertEquals("1", profile.get("dry.vorkath"));
	}

	private static LootReceived colosseum()
	{
		return new LootReceived("Fortis Colosseum", -1, LootRecordType.EVENT,
			Collections.singletonList(new ItemStack(BONES_ID, 1)), 1, null);
	}

	@Test
	public void wintertodtGamesWithoutAKnownKillCount()
	{
		assertEquals(1, DryBanterPlugin.wintertodtGames(0, 50));
		assertEquals(1, DryBanterPlugin.wintertodtGames(50, 0));
		assertEquals(1, DryBanterPlugin.wintertodtGames(50, 40));
		assertEquals(0, DryBanterPlugin.wintertodtGames(50, 50));
		assertEquals(3, DryBanterPlugin.wintertodtGames(50, 53));
	}

	@Test
	public void newCollectionLogItemMessageIsRemembered()
	{
		plugin.onChatMessage(game("New item added to your collection log: <col=ef1020>Ancient globe</col>"));
		assertTrue(profile.get(CollectionLog.KEY).contains("ancient globe"));
	}

	@Test
	public void switchedOffContentIsIgnored()
	{
		bosses = false;
		profile.put("dry.vorkath", "1071");
		killVorkath(BONES_ID);
		assertEquals("1071", profile.get("dry.vorkath"));
		verify(player, never()).setOverheadText(anyString());
	}

	@Test
	public void barrowsChestFromTheLootTracker()
	{
		plugin.onLootReceived(new LootReceived("Barrows", -1, LootRecordType.EVENT,
			Collections.singletonList(new ItemStack(ARMOUR_ID, 1)), 1, null));
		assertTrue(profile.get(CollectionLog.KEY).contains("ahrim's hood"));
		String line = saidOverhead();
		assertTrue(line, line.contains("Ahrim's hood") || line.contains("1"));
	}

	@Test
	public void raidChanceComesFromYourPoints()
	{
		when(client.getVarbitValue(net.runelite.api.gameval.VarbitID.RAIDS_CLIENT_INDUNGEON)).thenReturn(1);
		when(client.getVarpValue(net.runelite.api.gameval.VarPlayerID.RAIDS_PLAYERSCORE)).thenReturn(43_380);
		plugin.onGameTick(new GameTick());
		plugin.onLootReceived(new LootReceived("Chambers of Xeric", -1, LootRecordType.EVENT,
			Collections.singletonList(new ItemStack(BONES_ID, 1)), 1, null));
		assertEquals("1", profile.get("dry.cox"));
		// 43,380 points is a 5% chance of a unique
		assertEquals(0.05, Double.parseDouble(profile.get("exp.cox")), 1e-3);
	}

	@Test
	public void devCommandSetsDrynessForTheNextRealKill()
	{
		plugin.onCommandExecuted(new net.runelite.api.events.CommandExecuted("dry", new String[]{"vorkath", "5000"}));
		assertEquals("5000", profile.get("dry.vorkath"));
		verify(client, org.mockito.Mockito.atLeastOnce()).addChatMessage(eq(ChatMessageType.GAMEMESSAGE), eq(""),
			org.mockito.ArgumentMatchers.startsWith("Vorkath: 5000 kills dry"), eq(null));
		killVorkath(BONES_ID);
		assertEquals("5001", profile.get("dry.vorkath"));
	}

	@Test
	public void devCommandIsIgnoredOutsideDeveloperMode()
	{
		developerMode = false;
		setUp();
		plugin.onCommandExecuted(new net.runelite.api.events.CommandExecuted("dry", new String[]{"vorkath", "5000"}));
		assertEquals(null, profile.get("dry.vorkath"));
	}

	@Test
	public void npcLootFromTheLootTrackerIsNotCountedTwice()
	{
		plugin.onLootReceived(new LootReceived("Vorkath", 732, LootRecordType.NPC,
			Collections.singletonList(new ItemStack(BONES_ID, 1)), 1, null));
		assertEquals(null, profile.get("dry.vorkath"));
	}

	@Test
	public void crushingDepositsCountsAndTheHammerIsAlwaysSaid()
	{
		ItemContainer inv = mock(ItemContainer.class);
		when(client.getItemContainer(InventoryID.INV)).thenReturn(inv);
		int deposit = ItemID.CAMDOZAAL_BARRONITE_DEPOSIT;

		when(inv.getItems()).thenReturn(new Item[]{new Item(deposit, 1), new Item(deposit, 1), new Item(deposit, 1)});
		when(client.getSkillExperience(Skill.SMITHING)).thenReturn(1000);
		plugin.onGameTick(new GameTick());

		when(inv.getItems()).thenReturn(new Item[]{new Item(deposit, 1), new Item(deposit, 1), new Item(SHARDS_ID, 7)});
		when(client.getSkillExperience(Skill.SMITHING)).thenReturn(1030);
		plugin.onGameTick(new GameTick());
		assertEquals("1", profile.get("dry.barronite"));

		when(inv.getItems()).thenReturn(new Item[]{new Item(deposit, 1), new Item(SHARDS_ID, 7), new Item(HAMMER_ID, 1)});
		when(client.getSkillExperience(Skill.SMITHING)).thenReturn(1060);
		plugin.onGameTick(new GameTick());
		assertEquals("0", profile.get("dry.barronite"));
		assertTrue(profile.get(CollectionLog.KEY).contains("imcando hammer"));
		assertNotNull(saidOverhead());
	}
}
