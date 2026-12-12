package com.drybanter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class DepositWatcherTest
{
	private static final int DEPOSIT = 1;
	private static final int SHARDS = 2;
	private static final int HAMMER = 3;

	private static Map<Integer, Integer> inv(int... pairs)
	{
		Map<Integer, Integer> m = new HashMap<>();
		for (int i = 0; i < pairs.length; i += 2)
		{
			m.put(pairs[i], pairs[i + 1]);
		}
		return m;
	}

	@Test
	public void crushingCountsDepositsAndGainedItems()
	{
		DepositWatcher w = new DepositWatcher(DEPOSIT);
		assertEquals(0, w.tick(inv(DEPOSIT, 10), 1000).getDeposits());
		DepositWatcher.Crush c = w.tick(inv(DEPOSIT, 9, SHARDS, 7), 1030);
		assertEquals(1, c.getDeposits());
		assertEquals(Collections.singletonList(SHARDS), c.getGainedItemIds());

		c = w.tick(inv(DEPOSIT, 8, SHARDS, 7, HAMMER, 1), 1060);
		assertEquals(1, c.getDeposits());
		assertEquals(Collections.singletonList(HAMMER), c.getGainedItemIds());
	}

	@Test
	public void bankingOrDroppingDepositsIsIgnored()
	{
		DepositWatcher w = new DepositWatcher(DEPOSIT);
		w.tick(inv(DEPOSIT, 10), 1000);
		assertEquals(0, w.tick(inv(), 1000).getDeposits());
	}

	@Test
	public void smithingSomethingElseIsIgnored()
	{
		DepositWatcher w = new DepositWatcher(DEPOSIT);
		w.tick(inv(DEPOSIT, 5, 99, 2), 1000);
		assertEquals(0, w.tick(inv(DEPOSIT, 5, 99, 1, 100, 1), 1050).getDeposits());
	}

	@Test
	public void resetForgetsTheLastSnapshot()
	{
		DepositWatcher w = new DepositWatcher(DEPOSIT);
		w.tick(inv(DEPOSIT, 10), 1000);
		w.reset();
		assertTrue(w.tick(inv(DEPOSIT, 9), 1030).getGainedItemIds().isEmpty());
		assertEquals(0, w.tick(inv(DEPOSIT, 9), 1030).getDeposits());
	}
}
