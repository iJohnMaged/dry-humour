package com.drybanter;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Something you grind for uniques: a boss, a reward chest or a skilling action. */
@Getter
@NoArgsConstructor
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
	/** Set for raids: the uniques' rates are shares of a unique roll, not chances per raid. */
	private Raid raid;
	/** NPC ids from the wiki, so NPCs sharing a name (Guard) count for the right source. */
	private List<Integer> npcIds;

	Source(String id, String name, String unit, Category category, List<String> npcs, String event, List<Unique> uniques,
		Raid raid)
	{
		this.id = id;
		this.name = name;
		this.unit = unit;
		this.category = category;
		this.npcs = npcs;
		this.event = event;
		this.uniques = uniques;
		this.raid = raid;
	}

	List<Integer> npcIdList()
	{
		return npcIds == null ? Collections.emptyList() : npcIds;
	}

	/** Source(...) without a raid, for ordinary sources. */
	Source(String id, String name, String unit, Category category, List<String> npcs, String event, List<Unique> uniques)
	{
		this(id, name, unit, category, npcs, event, uniques, null);
	}

	boolean isRaid()
	{
		return raid != null;
	}

	/** A typical chance of a unique for you per raid, used when the game gives nothing better. */
	double getRaidChance()
	{
		return raid == null ? 0 : raid.typicalChance;
	}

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
