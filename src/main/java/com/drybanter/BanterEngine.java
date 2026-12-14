package com.drybanter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.IntSupplier;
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
	private IntSupplier ticks = () -> 0;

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

	/** The game tick, for telling items just added to the log apart from ones owned before. */
	void setTicks(IntSupplier ticks)
	{
		this.ticks = ticks;
	}

	void setChattiness(Chattiness chattiness)
	{
		this.chattiness = chattiness;
	}

	/** Attempts since the last missing unique, for this account. */
	int dryCount(Source source)
	{
		return store.getInt("dry." + source.getId());
	}

	/** Expected number of missing uniques by now: how many times over the rate you are. */
	double expected(Source source)
	{
		return getDouble("exp." + source.getId());
	}

	/** Chance of having had no missing unique in all these attempts. */
	double chanceThisDry(Source source)
	{
		return Math.exp(getDouble("lnp." + source.getId()));
	}

	/** The uniques of a source that are not in the collection log yet. */
	List<Unique> targets(Source source)
	{
		List<Unique> out = new ArrayList<>();
		for (Unique u : source.getUniques())
		{
			// The in-game log may use either name
			int tick = ticks.getAsInt();
			if (log.missing(u.logName(), tick) && log.missing(u.getName(), tick))
			{
				out.add(u);
			}
		}
		return out;
	}

	/**
	 * Chance per attempt of one of these uniques. For raids the uniques' rates are shares of a
	 * unique roll, scaled by this raid's chance of a unique for you.
	 */
	static double rate(Source source, List<Unique> targets, double raidChance)
	{
		if (!source.isRaid())
		{
			return Dryness.combinedRate(targets);
		}
		double share = 0;
		for (Unique u : targets)
		{
			share += u.rate();
		}
		return Math.min(1, raidChance * Math.min(1, share));
	}

	/** Sets a source's dryness as if this many attempts went by without a missing unique (testing). */
	void setDry(Source source, int attempts)
	{
		double rate = rate(source, targets(source), source.getRaidChance());
		save(source, attempts, attempts * rate, attempts * Math.log1p(-Math.min(rate, 0.999999)));
	}

	String onAttempts(Source source, int attempts, Collection<String> items)
	{
		return onAttempts(source, attempts, items, source.getRaidChance());
	}

	/**
	 * Some attempts happened at a source, with these item names received (any items; only the
	 * source's uniques matter). Returns the line to say, or null to stay quiet.
	 */
	String onAttempts(Source source, int attempts, Collection<String> items, double raidChance)
	{
		List<Unique> targets = targets(source);
		double rate = rate(source, targets, raidChance);
		int count = dryCount(source) + attempts;
		double before = expected(source);
		double expected = before + attempts * rate;
		double lnp = getDouble("lnp." + source.getId()) + attempts * Math.log1p(-Math.min(rate, 0.999999));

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
			Tier tier = expected < Dryness.SPOONED_TIMES ? Tier.SPOONED : Tier.RELIEF;
			save(source, 0, 0, 0);
			for (String item : items)
			{
				Unique u = source.unique(item);
				if (u != null)
				{
					log.add(u.logName());
				}
			}
			return say(tier, source, gotTarget, count, expected, Math.exp(lnp), null);
		}

		if (attempts == 0 && gotDuplicate == null)
		{
			// Nothing happened (e.g. a second loot from the same Wintertodt cart)
			return null;
		}
		save(source, count, expected, lnp);
		if (targets.isEmpty())
		{
			return chance(DONE_CHANCE) ? say(Tier.DONE, source, null, count, 0, 1, null) : null;
		}

		Unique wanted = targets.get(random.nextInt(targets.size()));
		if (gotDuplicate != null)
		{
			return say(Tier.DUPLICATE, source, gotDuplicate, count, expected, Math.exp(lnp), wanted);
		}

		Tier tier = Dryness.tier(expected, Math.exp(lnp));
		if (passedMilestone(before, expected) || (chance(speakChance(tier)) && cooledDown()))
		{
			return say(tier, source, wanted, count, expected, Math.exp(lnp), null);
		}
		return null;
	}

	static boolean passedMilestone(double before, double after)
	{
		for (double m : MILESTONES)
		{
			if (before < m && after >= m)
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

	private String say(Tier tier, Source source, Unique item, int count, double expected, double chanceThisDry,
		Unique wanted)
	{
		Map<String, String> vars = new HashMap<>();
		vars.put("kc", Integer.toString(count));
		vars.put("boss", source.getName());
		vars.put("unit", source.getUnit());
		vars.put("item", item == null ? "" : item.getName());
		vars.put("target", wanted == null ? "" : wanted.getName());
		vars.put("x", formatTimes(expected));
		vars.put("pct", formatPercent(chanceThisDry));
		String line = picker.pick(tier, source.getId(), item == null ? null : item.getName(), vars);
		if (line != null)
		{
			lastSpoke = clock.getAsLong();
		}
		return line;
	}

	private void save(Source source, int count, double expected, double lnp)
	{
		store.setInt("dry." + source.getId(), count);
		store.set("exp." + source.getId(), Double.toString(expected));
		store.set("lnp." + source.getId(), Double.toString(lnp));
	}

	private double getDouble(String key)
	{
		String v = store.get(key);
		try
		{
			return v == null ? 0 : Double.parseDouble(v);
		}
		catch (NumberFormatException e)
		{
			return 0;
		}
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
}
