package com.drybanter;

import static org.junit.Assert.assertEquals;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class DrynessTest
{
	@Test
	public void combinedRateIsChanceOfAtLeastOne()
	{
		Unique a = new Unique("A", 100, false);
		Unique b = new Unique("B", 100, false);
		assertEquals(0.01, Dryness.combinedRate(Collections.singletonList(a)), 1e-12);
		assertEquals(1 - 0.99 * 0.99, Dryness.combinedRate(Arrays.asList(a, b)), 1e-12);
		assertEquals(0, Dryness.combinedRate(Collections.emptyList()), 0);
	}

	@Test
	public void timesAndChance()
	{
		assertEquals(2.0, Dryness.times(200, 0.01), 1e-9);
		assertEquals(Math.pow(0.99, 200), Dryness.chanceThisDry(200, 0.01), 1e-12);
	}

	@Test
	public void tiersFollowTimesOverTheRate()
	{
		assertEquals(Tier.FRESH, Dryness.tier(99, 0.01));
		assertEquals(Tier.DRY, Dryness.tier(100, 0.01));
		assertEquals(Tier.VERY_DRY, Dryness.tier(200, 0.01));
		assertEquals(Tier.CURSED, Dryness.tier(300, 0.01));
	}

	@Test
	public void barrowsWithEverythingMissingIsAboutOneInFifteen()
	{
		SourceCatalog catalog = SourceCatalog.load(new com.google.gson.Gson());
		double rate = Dryness.combinedRate(catalog.byId("barrows").getUniques());
		assertEquals(1 / 15.01, rate, 0.002);
	}
}
