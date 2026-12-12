package com.drybanter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Value;

/**
 * Spots barronite deposits being crushed. Fed one inventory snapshot and the Smithing XP each
 * game tick: deposits that left the inventory in a tick where Smithing XP went up were crushed,
 * and items that appeared in that tick came out of them. Banking or dropping deposits gives no
 * XP, so it is ignored.
 */
class DepositWatcher
{
	@Value
	static class Crush
	{
		static final Crush NONE = new Crush(0, Collections.emptyList());

		int deposits;
		List<Integer> gainedItemIds;
	}

	private final int depositItemId;
	private Map<Integer, Integer> lastInventory;
	private int lastXp = -1;

	DepositWatcher(int depositItemId)
	{
		this.depositItemId = depositItemId;
	}

	Crush tick(Map<Integer, Integer> inventory, int smithingXp)
	{
		Map<Integer, Integer> prev = lastInventory;
		int prevXp = lastXp;
		lastInventory = new HashMap<>(inventory);
		lastXp = smithingXp;
		if (prev == null || prevXp < 0 || smithingXp <= prevXp)
		{
			return Crush.NONE;
		}

		int crushed = prev.getOrDefault(depositItemId, 0) - inventory.getOrDefault(depositItemId, 0);
		if (crushed <= 0)
		{
			return Crush.NONE;
		}

		List<Integer> gained = new ArrayList<>();
		for (Map.Entry<Integer, Integer> e : inventory.entrySet())
		{
			if (e.getKey() != depositItemId && e.getValue() > prev.getOrDefault(e.getKey(), 0))
			{
				gained.add(e.getKey());
			}
		}
		return new Crush(crushed, gained);
	}

	/** Forget the last snapshot, e.g. on logout or hopping. */
	void reset()
	{
		lastInventory = null;
		lastXp = -1;
	}
}
