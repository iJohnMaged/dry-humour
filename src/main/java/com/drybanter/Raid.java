package com.drybanter;

/**
 * The three raids, with how your personal chance of a unique is worked out (OSRS Wiki, Ancient
 * chest, Monumental chest and Chest (Tombs of Amascut)). Uniques go to one player, weighted by
 * points or contribution, so your personal chance is roughly your own share of the team's.
 */
enum Raid
{
	/** 1% per 8,676 points; a solo raid of about 30,000 points. */
	COX(30_000 / 867_600d),
	/** 1/9.1 per team (1/7.7 in Hard Mode, none in Entry Mode); a trio. */
	TOB(1 / 9.1 / 3),
	/** Raid level 300 with 25,000 points. */
	TOA(toa(300, 25_000));

	static final double COX_CAP = 0.657;
	static final double TOA_CAP = 0.55;
	static final int TOA_START_POINTS = 5000;

	final double typicalChance;

	Raid(double typicalChance)
	{
		this.typicalChance = typicalChance;
	}

	/** CoX: 1% for every 8,676 of your points, capped at 65.7%. */
	static double cox(int personalPoints)
	{
		return Math.min(COX_CAP, Math.max(0, personalPoints) / 867_600d);
	}

	/** ToB: the team's chance split evenly between the players. */
	static double tob(TobMode mode, int partySize)
	{
		return mode.teamChance / Math.max(1, partySize);
	}

	/** ToA: 1% for every 10,500 - 20 x scaled raid level points (start points excluded), capped at 55%. */
	static double toa(int raidLevel, int personalPoints)
	{
		double perPercent = 10_500 - 20 * scaledRaidLevel(raidLevel);
		return Math.min(TOA_CAP, Math.max(0, personalPoints - TOA_START_POINTS) / (100 * perPercent));
	}

	/** Raid levels above 310 count for a third, above 430 for a sixth. */
	static double scaledRaidLevel(int raidLevel)
	{
		if (raidLevel <= 310)
		{
			return raidLevel;
		}
		if (raidLevel <= 430)
		{
			return 310 + (raidLevel - 310) / 3d;
		}
		return 350 + (raidLevel - 430) / 6d;
	}

	enum TobMode
	{
		ENTRY(0),
		NORMAL(1 / 9.1),
		HARD(1 / 7.7);

		final double teamChance;

		TobMode(double teamChance)
		{
			this.teamChance = teamChance;
		}
	}
}
