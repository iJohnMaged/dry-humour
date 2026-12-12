package com.drybanter;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(DryBanterConfig.GROUP)
public interface DryBanterConfig extends Config
{
	String GROUP = "drybanter";

	@ConfigSection(
		name = "Content",
		description = "Which kinds of content your character comments on.",
		position = 10
	)
	String contentSection = "content";

	@ConfigItem(
		keyName = "chattiness",
		name = "Chattiness",
		description = "How often your character speaks up while going dry. Drops and milestones always get a line.",
		position = 0
	)
	default Chattiness chattiness()
	{
		return Chattiness.NORMAL;
	}

	@ConfigItem(
		keyName = "overhead",
		name = "Overhead text",
		description = "Show the line above your character's head. Only you can see it.",
		position = 1
	)
	default boolean overhead()
	{
		return true;
	}

	@ConfigItem(
		keyName = "chatbox",
		name = "Chatbox",
		description = "Also show the line in your chatbox. Only you can see it.",
		position = 2
	)
	default boolean chatbox()
	{
		return true;
	}

	@ConfigItem(
		keyName = "bosses",
		name = "Bosses",
		description = "Bosses and boss-like content: GWD, DT2, Vorkath, Zulrah, Barrows, Tempoross, Wintertodt...",
		section = contentSection,
		position = 11
	)
	default boolean bosses()
	{
		return true;
	}

	@ConfigItem(
		keyName = "raids",
		name = "Raids",
		description = "Chambers of Xeric, Theatre of Blood and Tombs of Amascut. Your chance per raid comes from"
			+ " your points, party size and raid level. Needs RuneLite's Loot Tracker plugin to be on.",
		section = contentSection,
		position = 16
	)
	default boolean raids()
	{
		return true;
	}

	@ConfigItem(
		keyName = "clues",
		name = "Clue scrolls",
		description = "Clue scroll caskets of every tier. Needs RuneLite's Loot Tracker plugin to be on.",
		section = contentSection,
		position = 12
	)
	default boolean clues()
	{
		return true;
	}

	@ConfigItem(
		keyName = "minigames",
		name = "Minigames & chests",
		description = "Guardians of the Rift, Soul Wars, Shades of Mort'ton chests and more. Needs the Loot Tracker plugin.",
		section = contentSection,
		position = 13
	)
	default boolean minigames()
	{
		return true;
	}

	@ConfigItem(
		keyName = "monsters",
		name = "Other monsters",
		description = "Slayer and other monsters with rare collection log drops (champion scrolls, keys, revenant loot...).",
		section = contentSection,
		position = 14
	)
	default boolean monsters()
	{
		return true;
	}

	@ConfigItem(
		keyName = "skilling",
		name = "Skilling",
		description = "Barronite deposits in Camdozaal.",
		section = contentSection,
		position = 15
	)
	default boolean skilling()
	{
		return true;
	}
}
