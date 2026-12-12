package com.drybanter;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Remembers what decides your unique chance during a raid (points, party size, raid level,
 * mode), because some of it resets before the reward is looted. Fed by the plugin each tick.
 */
class RaidTracker
{
	private static final Pattern TOB_COUNT = Pattern.compile(
		"Your completed Theatre of Blood(?:: (Entry|Hard) Mode)? count is");

	private int coxPoints;
	private int toaPoints;
	private int toaLevel;
	private int tobParty;
	private Raid.TobMode tobMode;

	void cox(int personalPoints)
	{
		if (personalPoints > 0)
		{
			coxPoints = personalPoints;
		}
	}

	void toa(int raidLevel, int personalPoints)
	{
		if (personalPoints > 0)
		{
			toaPoints = personalPoints;
			toaLevel = raidLevel;
		}
	}

	void tobParty(int players)
	{
		if (players > 0)
		{
			tobParty = players;
		}
	}

	/** Reads the ToB mode from the completion count message. */
	void onGameMessage(String message)
	{
		Matcher m = TOB_COUNT.matcher(message);
		if (m.find())
		{
			tobMode = m.group(1) == null ? Raid.TobMode.NORMAL
				: m.group(1).equals("Hard") ? Raid.TobMode.HARD : Raid.TobMode.ENTRY;
		}
	}

	/** Your chance of a unique in the raid just finished; the typical chance if unknown. Then forgets it. */
	double takeChance(Raid raid)
	{
		double chance = raid.typicalChance;
		switch (raid)
		{
			case COX:
				if (coxPoints > 0)
				{
					chance = Raid.cox(coxPoints);
				}
				coxPoints = 0;
				break;
			case TOA:
				if (toaPoints > 0)
				{
					chance = Raid.toa(toaLevel, toaPoints);
				}
				toaPoints = 0;
				break;
			case TOB:
				if (tobParty > 0 || tobMode != null)
				{
					chance = Raid.tob(tobMode == null ? Raid.TobMode.NORMAL : tobMode, tobParty > 0 ? tobParty : 3);
				}
				tobParty = 0;
				tobMode = null;
				break;
		}
		return chance;
	}
}
