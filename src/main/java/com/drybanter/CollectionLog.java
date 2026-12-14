package com.drybanter;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The collection log items this account has, as far as we have seen. Learned when the player
 * opens log pages and from "New item added" messages. Items never seen count as missing.
 */
class CollectionLog
{
	static final String KEY = "clog";
	private static final Pattern NEW_ITEM = Pattern.compile("New item added to your collection log: (.+)");

	private final StreakStore store;
	/**
	 * Ticks an item stays "just added": the game sends the log message before the loot event, so
	 * the drop must still count as a missing unique when it arrives.
	 */
	static final int FRESH_TICKS = 5;

	private final Set<String> obtained = new TreeSet<>();
	/** Item from a "New item added" message to the last tick it still counts as missing. */
	private final Map<String, Integer> fresh = new HashMap<>();

	CollectionLog(StreakStore store)
	{
		this.store = store;
		reload();
	}

	/** Re-reads the saved items, e.g. after switching accounts. */
	void reload()
	{
		obtained.clear();
		fresh.clear();
		String saved = store.get(KEY);
		if (saved != null && !saved.isEmpty())
		{
			obtained.addAll(Arrays.asList(saved.split("\n")));
		}
	}

	boolean has(String itemName)
	{
		return obtained.contains(key(itemName));
	}

	/** Missing from the log, or added by a log message in the last few ticks (its loot event is still due). */
	boolean missing(String itemName, int tick)
	{
		Integer until = fresh.get(key(itemName));
		return !has(itemName) || (until != null && tick <= until);
	}

	void add(String itemName)
	{
		fresh.remove(key(itemName));
		if (obtained.add(key(itemName)))
		{
			save();
		}
	}

	/** From a "New item added" message: in the log now, but still counted as missing for a few ticks. */
	void addFromMessage(String itemName, int tick)
	{
		add(itemName);
		fresh.put(key(itemName), tick + FRESH_TICKS);
	}

	/** Keeps an item from a log message counted as missing until its loot is counted (a pet claimed later). */
	void keepMissing(String itemName)
	{
		if (fresh.containsKey(key(itemName)))
		{
			fresh.put(key(itemName), Integer.MAX_VALUE);
		}
	}

	/** Stops counting an item from a log message as missing (its pet was credited or is no longer awaited). */
	void settle(String itemName)
	{
		fresh.remove(key(itemName));
	}

	/** One opened log page: item name to whether it is obtained. */
	void readPage(Map<String, Boolean> items)
	{
		boolean changed = false;
		for (Map.Entry<String, Boolean> e : items.entrySet())
		{
			String k = key(e.getKey());
			changed |= e.getValue() ? obtained.add(k) : obtained.remove(k);
		}
		if (changed)
		{
			save();
		}
	}

	/** The item named in a "New item added to your collection log" message (tags removed), or null. */
	static String newItem(String message)
	{
		Matcher m = NEW_ITEM.matcher(message.trim());
		if (!m.matches())
		{
			return null;
		}
		String item = m.group(1).trim();
		return item.endsWith(".") ? item.substring(0, item.length() - 1) : item;
	}

	private void save()
	{
		store.set(KEY, String.join("\n", obtained));
	}

	private static String key(String itemName)
	{
		return itemName.trim().toLowerCase(Locale.ROOT);
	}
}
