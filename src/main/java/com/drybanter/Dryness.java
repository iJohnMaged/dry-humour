package com.drybanter;

import java.util.Collection;

/** Drop maths. Rates are chances per attempt. */
final class Dryness
{
	/** Below this share of players being as dry, you count as cursed even under 3x. */
	static final double CURSED_CHANCE = 0.05;
	/** A drop before this many times the rate counts as spooned. */
	static final double SPOONED_TIMES = 0.25;

	private Dryness()
	{
	}

	/** Chance per attempt of at least one of the given uniques. */
	static double combinedRate(Collection<Unique> uniques)
	{
		double none = 1d;
		for (Unique u : uniques)
		{
			none *= 1d - u.rate();
		}
		return 1d - none;
	}

	/** How many times over the rate n attempts are. */
	static double times(int attempts, double rate)
	{
		return attempts * rate;
	}

	/** Chance of going n attempts without a drop: the share of players this dry or drier. */
	static double chanceThisDry(int attempts, double rate)
	{
		return Math.pow(1d - rate, attempts);
	}

	static Tier tier(int attempts, double rate)
	{
		return tier(times(attempts, rate), chanceThisDry(attempts, rate));
	}

	/** Tier from the expected number of drops by now and the chance of having none. */
	static Tier tier(double x, double chanceThisDry)
	{
		if (x >= 3 || (x >= 1 && chanceThisDry < CURSED_CHANCE))
		{
			return Tier.CURSED;
		}
		if (x >= 2)
		{
			return Tier.VERY_DRY;
		}
		if (x >= 1)
		{
			return Tier.DRY;
		}
		return Tier.FRESH;
	}
}
