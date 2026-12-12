package com.drybanter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.Before;
import org.junit.Test;

public class BanterEngineTest
{
	/** Random whose rolls are set by the test; nextInt always picks the first option. */
	private static class FixedRandom extends Random
	{
		double roll = 0.99;

		@Override
		public double nextDouble()
		{
			return roll;
		}

		@Override
		public int nextInt(int bound)
		{
			return 0;
		}
	}

	private final FixedRandom random = new FixedRandom();
	private final MapStore store = new MapStore();
	private long now = 1_000_000;
	private CollectionLog log;
	private BanterEngine engine;
	private Source source;

	@Before
	public void setUp()
	{
		Map<String, List<String>> generic = new HashMap<>();
		for (Tier t : Tier.values())
		{
			generic.put(t.key, Collections.singletonList(t.name() + " {kc} {item} {target} {x}"));
		}
		BanterLines lines = new BanterLines(generic, null, null);
		log = new CollectionLog(store);
		engine = new BanterEngine(log, store, new LinePicker(lines, random), random, () -> now);
		source = new Source("rock", "Rocks", "rocks", Category.SKILLING, null, null, Arrays.asList(
			new Unique("Hammer", 100, false),
			new Unique("Globe", 100, false),
			new Unique("Pet rock", 1000, true)));
	}

	private String attempt(int n, String... items)
	{
		return engine.onAttempts(source, n, Arrays.asList(items));
	}

	@Test
	public void countsAttemptsPerAccount()
	{
		attempt(3);
		attempt(2, "Shards");
		assertEquals(5, engine.dryCount(source));
		assertEquals("5", store.get("dry.rock"));
	}

	@Test
	public void staysQuietWhenTheRollFails()
	{
		random.roll = 0.99;
		assertNull(attempt(1));
	}

	@Test
	public void freshAttemptsCanStillSpeakRarely()
	{
		random.roll = 0;
		assertEquals("FRESH 1 Hammer  0.0", attempt(1));
	}

	@Test
	public void targetDropResetsAndIsAlwaysSaid()
	{
		random.roll = 0.99;
		attempt(60);
		String line = attempt(1, "Shards", "Hammer");
		assertTrue(line, line.startsWith("RELIEF 61 Hammer"));
		assertEquals(0, engine.dryCount(source));
		assertTrue(log.has("Hammer"));
		assertEquals(2, engine.targets(source).size());
	}

	@Test
	public void earlyDropIsSpooned()
	{
		String line = attempt(1, "Globe");
		assertTrue(line, line.startsWith("SPOONED 1 Globe"));
	}

	@Test
	public void duplicateWhileOthersAreMissing()
	{
		log.add("Globe");
		attempt(10);
		String line = attempt(1, "Globe");
		assertEquals("DUPLICATE 11 Globe Hammer 0.1", line);
		assertEquals(11, engine.dryCount(source));
	}

	@Test
	public void milestonesAlwaysSpeakEvenOnCooldown()
	{
		random.roll = 0;
		assertNotNull(attempt(1));
		random.roll = 0.99;
		// Combined rate of the missing uniques; 2x the rate is passed in one go
		double rate = Dryness.combinedRate(engine.targets(source));
		int toTwice = (int) Math.ceil(2 / rate) - 1;
		String line = attempt(toTwice);
		assertNotNull(line);
		assertTrue(line, line.startsWith("VERY_DRY"));
	}

	@Test
	public void cooldownLimitsRandomLines()
	{
		random.roll = 0;
		attempt(150);
		assertNull(attempt(1));
		now += Chattiness.NORMAL.cooldownMillis;
		assertNotNull(attempt(1));
	}

	@Test
	public void chattinessScalesTheChance()
	{
		attempt(150);
		now += 1_000_000;
		assertEquals(Tier.CURSED, Dryness.tier(151, Dryness.combinedRate(engine.targets(source))));
		random.roll = BanterEngine.CURSED_CHANCE * 1.5;
		engine.setChattiness(Chattiness.NORMAL);
		assertNull(attempt(1));
		engine.setChattiness(Chattiness.CHATTY);
		assertNotNull(attempt(1));
	}

	@Test
	public void everythingObtainedGivesDoneLines()
	{
		log.add("Hammer");
		log.add("Globe");
		log.add("Pet rock");
		random.roll = 0;
		assertTrue(attempt(1).startsWith("DONE"));
	}

	@Test
	public void petWithNoAttemptCountsAsADrop()
	{
		attempt(60);
		String line = engine.onAttempts(source, 0, Collections.singletonList("Pet rock"));
		assertTrue(line, line.startsWith("RELIEF 60 Pet rock"));
	}

	@Test
	public void dropsAreCheckedAgainstTheCollectionLogName()
	{
		Source s = new Source("deposit", "Deposits", "deposits", Category.SKILLING, null, null, Collections.singletonList(
			new Unique("Hammer (broken)", 100, false, "Hammer")));
		log.add("Hammer");
		assertTrue(engine.targets(s).isEmpty());
		log.readPage(Collections.singletonMap("Hammer", false));
		engine.onAttempts(s, 1, Collections.singletonList("Hammer (broken)"));
		assertTrue(log.has("Hammer"));
	}

	@Test
	public void milestoneDetection()
	{
		assertTrue(BanterEngine.passedMilestone(199, 200, 0.01));
		assertTrue(BanterEngine.passedMilestone(100, 600, 0.01));
		assertEquals(false, BanterEngine.passedMilestone(200, 250, 0.01));
	}

	@Test
	public void speakChanceRisesWithDryness()
	{
		Map<Tier, Double> chances = new EnumMap<>(Tier.class);
		for (Tier t : new Tier[]{Tier.FRESH, Tier.DRY, Tier.VERY_DRY, Tier.CURSED})
		{
			chances.put(t, BanterEngine.speakChance(t));
		}
		assertTrue(chances.get(Tier.FRESH) < chances.get(Tier.DRY));
		assertTrue(chances.get(Tier.DRY) < chances.get(Tier.VERY_DRY));
		assertTrue(chances.get(Tier.VERY_DRY) < chances.get(Tier.CURSED));
	}

	@Test
	public void formatsNumbers()
	{
		assertEquals("2.3", BanterEngine.formatTimes(2.345));
		assertEquals("13%", BanterEngine.formatPercent(0.1346));
		assertEquals("4.2%", BanterEngine.formatPercent(0.0423));
		assertEquals("0.05%", BanterEngine.formatPercent(0.0005));
	}
}
