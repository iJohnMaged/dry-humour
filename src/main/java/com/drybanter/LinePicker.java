package com.drybanter;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Picks a line for a moment: mixes the generic, source and item pools and avoids repeats. */
class LinePicker
{
	static final int GENERIC_WEIGHT = 40;
	static final int SOURCE_WEIGHT = 30;
	static final int ITEM_WEIGHT = 30;
	static final int RECENT = 20;

	private final BanterLines lines;
	private final Random random;
	private final Deque<String> recent = new ArrayDeque<>();

	LinePicker(BanterLines lines, Random random)
	{
		this.lines = lines;
		this.random = random;
	}

	/** A filled-in line, or null if no pool has a line for this tier. */
	String pick(Tier tier, String sourceId, String itemName, Map<String, String> vars)
	{
		List<String> pool = choosePool(
			lines.generic(tier),
			lines.source(sourceId, tier),
			lines.item(itemName, tier));
		if (pool == null)
		{
			return null;
		}
		String line = chooseLine(pool);
		remember(line);
		return fill(line, vars);
	}

	private List<String> choosePool(List<String> generic, List<String> source, List<String> item)
	{
		int g = generic.isEmpty() ? 0 : GENERIC_WEIGHT;
		int s = source.isEmpty() ? 0 : SOURCE_WEIGHT;
		int i = item.isEmpty() ? 0 : ITEM_WEIGHT;
		int total = g + s + i;
		if (total == 0)
		{
			return null;
		}
		int r = random.nextInt(total);
		if (r < g)
		{
			return generic;
		}
		return r < g + s ? source : item;
	}

	private String chooseLine(List<String> pool)
	{
		List<String> fresh = new ArrayList<>();
		for (String l : pool)
		{
			if (!recent.contains(l))
			{
				fresh.add(l);
			}
		}
		if (!fresh.isEmpty())
		{
			return fresh.get(random.nextInt(fresh.size()));
		}
		// Every line was said lately: repeat the one said longest ago
		for (String l : recent)
		{
			if (pool.contains(l))
			{
				return l;
			}
		}
		return pool.get(0);
	}

	private void remember(String line)
	{
		recent.remove(line);
		recent.addLast(line);
		while (recent.size() > RECENT)
		{
			recent.removeFirst();
		}
	}

	static String fill(String line, Map<String, String> vars)
	{
		String out = line;
		for (Map.Entry<String, String> e : vars.entrySet())
		{
			out = out.replace("{" + e.getKey() + "}", e.getValue());
		}
		return out;
	}
}
