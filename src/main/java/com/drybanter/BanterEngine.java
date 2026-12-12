package com.drybanter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.LongSupplier;

/**
 * Counts attempts per source, works out how dry you are against the uniques you are missing,
 * and decides when your character says what.
 */
class BanterEngine
{
	/** Chance per attempt to speak, by tier, before the chattiness factor. */
	static final double FRESH_CHANCE = 0.02;
	static final double DRY_CHANCE = 0.15;
	static final double VERY_DRY_CHANCE = 0.25;
	static final double CURSED_CHANCE = 0.4;
	static final double DONE_CHANCE = 0.05;
	/** Times over the rate that always get a line the first time they are passed. */
	static final double[] MILESTONES = {2, 3, 5};

	private final CollectionLog log;
	private final StreakStore store;
	private final LinePicker picker;
	private final Random random;
	private final LongSupplier clock;

	private Chattiness chattiness = Chattiness.NORMAL;
	private long lastSpoke = Long.MIN_VALUE / 2;

	BanterEngine(CollectionLog log, StreakStore store, LinePicker picker, Random random, LongSupplier clock)
	{
		this.log = log;
		this.store = store;
		this.picker = picker;
		this.random = random;
		this.clock = clock;
	}

	void setChattiness(Chattiness chattiness)
	{
		this.chattiness = chattiness;
	}

	/** Attempts since the last missing unique, for this account. */
	int dryCount(Source source)
	{
		return store.getInt(key(source));
	}

	/** The uniques of a source that are not in the collection log yet. */
	List<Unique> targets(Source source)
	{
		List<Unique> out = new ArrayList<>();
		for (Unique u : source.getUniques())
		{
			// The in-game log may use either name
			if (!log.has(u.logName()) && !log.has(u.getName()))
			{
				out.add(u);
			}
		}
		return out;
	}

	/**
	 * Some attempts happened at a source, with these item names received (any items; only the
	 * source's uniques matter). Returns the line to say, or null to stay quiet.
	 */
	String onAttempts(Source source, int attempts, Collection<String> items)
	{
		List<Unique> targets = targets(source);
		int before = dryCount(source);
		int count = before + attempts;

		Unique gotTarget = null;
		Unique gotDuplicate = null;
		for (String item : items)
		{
			Unique u = source.unique(item);
			if (u == null)
			{
				continue;
			}
			if (targets.contains(u))
			{
				gotTarget = gotTarget == null ? u : gotTarget;
			}
			else
			{
				gotDuplicate = gotDuplicate == null ? u : gotDuplicate;
			}
		}

		if (gotTarget != null)
		{
			double rate = Dryness.combinedRate(targets);
			Tier tier = Dryness.times(count, rate) < Dryness.SPOONED_TIMES ? Tier.SPOONED : Tier.RELIEF;
			store.setInt(key(source), 0);
			for (String item : items)
			{
				Unique u = source.unique(item);
				if (u != null)
				{
					log.add(u.logName());
				}
			}
			return say(tier, source, gotTarget, count, rate, null);
		}

		store.setInt(key(source), count);
		if (targets.isEmpty())
		{
			return chance(DONE_CHANCE) ? say(Tier.DONE, source, null, count, 0, null) : null;
		}

		double rate = Dryness.combinedRate(targets);
		Unique wanted = targets.get(random.nextInt(targets.size()));
		if (gotDuplicate != null)
		{
			return say(Tier.DUPLICATE, source, gotDuplicate, count, rate, wanted);
		}

		Tier tier = Dryness.tier(count, rate);
		boolean milestone = passedMilestone(before, count, rate);
		if (milestone || (chance(speakChance(tier)) && cooledDown()))
		{
			return say(tier, source, wanted, count, rate, null);
		}
		return null;
	}

	static boolean passedMilestone(int before, int after, double rate)
	{
		for (double m : MILESTONES)
		{
			if (Dryness.times(before, rate) < m && Dryness.times(after, rate) >= m)
			{
				return true;
			}
		}
		return false;
	}

	static double speakChance(Tier tier)
	{
		switch (tier)
		{
			case FRESH:
				return FRESH_CHANCE;
			case DRY:
				return DRY_CHANCE;
			case VERY_DRY:
				return VERY_DRY_CHANCE;
			case CURSED:
				return CURSED_CHANCE;
			default:
				return 0;
		}
	}

	private boolean chance(double base)
	{
		return random.nextDouble() < base * chattiness.chanceFactor;
	}

	private boolean cooledDown()
	{
		return clock.getAsLong() - lastSpoke >= chattiness.cooldownMillis;
	}

	private String say(Tier tier, Source source, Unique item, int count, double rate, Unique wanted)
	{
		Map<String, String> vars = new HashMap<>();
		vars.put("kc", Integer.toString(count));
		vars.put("boss", source.getName());
		vars.put("unit", source.getUnit());
		vars.put("item", item == null ? "" : item.getName());
		vars.put("target", wanted == null ? "" : wanted.getName());
		vars.put("x", formatTimes(Dryness.times(count, rate)));
		vars.put("pct", formatPercent(Dryness.chanceThisDry(count, rate)));
		String line = picker.pick(tier, source.getId(), item == null ? null : item.getName(), vars);
		if (line != null)
		{
			lastSpoke = clock.getAsLong();
		}
		return line;
	}

	static String formatTimes(double x)
	{
		return String.format(Locale.ROOT, "%.1f", x);
	}

	static String formatPercent(double chance)
	{
		double pct = chance * 100;
		if (pct >= 10)
		{
			return Math.round(pct) + "%";
		}
		return String.format(Locale.ROOT, pct >= 1 ? "%.1f%%" : "%.2f%%", pct);
	}

	private static String key(Source source)
	{
		return "dry." + source.getId();
	}
}
