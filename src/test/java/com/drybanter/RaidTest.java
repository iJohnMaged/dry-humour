package com.drybanter;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class RaidTest
{
	@Test
	public void coxIsOnePercentPer8676PersonalPoints()
	{
		assertEquals(0.01, Raid.cox(8_676), 1e-9);
		assertEquals(0.0346, Raid.cox(30_000), 1e-4);
		assertEquals(Raid.COX_CAP, Raid.cox(2_000_000), 0);
		assertEquals(0, Raid.cox(-5), 0);
	}

	@Test
	public void tobSplitsTheTeamChance()
	{
		assertEquals(1 / 9.1, Raid.tob(Raid.TobMode.NORMAL, 1), 1e-9);
		assertEquals(1 / 7.7 / 4, Raid.tob(Raid.TobMode.HARD, 4), 1e-9);
		assertEquals(0, Raid.tob(Raid.TobMode.ENTRY, 2), 0);
	}

	@Test
	public void toaFollowsTheWikiFormula()
	{
		// Wiki example: raid level 400 is 1% per 3,700 points
		assertEquals(340, Raid.scaledRaidLevel(400), 1e-9);
		assertEquals(0.01, Raid.toa(400, 5_000 + 3_700), 1e-9);
		assertEquals(150, Raid.scaledRaidLevel(150), 0);
		assertEquals(355, Raid.scaledRaidLevel(460), 1e-9);
		assertEquals(0, Raid.toa(300, 4_000), 0);
		assertEquals(0.2011, Raid.toa(600, 64_000), 1e-4);
		assertEquals(Raid.TOA_CAP, Raid.toa(600, 1_000_000), 0);
	}

	@Test
	public void trackerRemembersAndForgets()
	{
		RaidTracker t = new RaidTracker();
		assertEquals(Raid.COX.typicalChance, t.takeChance(Raid.COX), 0);
		t.cox(17_352);
		t.cox(0);
		assertEquals(0.02, t.takeChance(Raid.COX), 1e-9);
		assertEquals(Raid.COX.typicalChance, t.takeChance(Raid.COX), 0);

		t.tobParty(2);
		t.onGameMessage("Your completed Theatre of Blood: Hard Mode count is: 12.");
		assertEquals(1 / 7.7 / 2, t.takeChance(Raid.TOB), 1e-9);
		t.onGameMessage("Your completed Theatre of Blood: Entry Mode count is: 3.");
		assertEquals(0, t.takeChance(Raid.TOB), 0);
		t.onGameMessage("Your completed Theatre of Blood count is: 40.");
		assertEquals(1 / 9.1 / 3, t.takeChance(Raid.TOB), 1e-9);

		t.toa(400, 8_700);
		assertEquals(0.01, t.takeChance(Raid.TOA), 1e-9);
	}
}
