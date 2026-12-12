package com.drybanter;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Something you grind for uniques: a boss, a reward chest or a skilling action. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
class Source
{
	private String id;
	private String name;
	/** What one attempt is called in lines: kills, chests, deposits. */
	private String unit;
	private Category category;
	/** NPC names whose loot counts as one attempt (bosses). */
	private List<String> npcs;
	/** Loot tracker event name that counts as one attempt (reward chests). */
	private String event;
	private List<Unique> uniques;

	List<String> npcNames()
	{
		return npcs == null ? Collections.emptyList() : npcs;
	}

	/** The unique with this item name, ignoring case, or null. */
	Unique unique(String itemName)
	{
		String key = itemName.toLowerCase(Locale.ROOT);
		for (Unique u : uniques)
		{
			if (u.getName().toLowerCase(Locale.ROOT).equals(key))
			{
				return u;
			}
		}
		return null;
	}

	Unique pet()
	{
		for (Unique u : uniques)
		{
			if (u.isPet())
			{
				return u;
			}
		}
		return null;
	}
}
