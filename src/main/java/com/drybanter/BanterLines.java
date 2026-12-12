package com.drybanter;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

/** The bundled lines: generic, per source id and per item name, each split by tier key. */
@NoArgsConstructor
@AllArgsConstructor
class BanterLines
{
	private Map<String, List<String>> generic;
	private Map<String, Map<String, List<String>>> sources;
	private Map<String, Map<String, List<String>>> items;

	static BanterLines load(Gson gson)
	{
		try (Reader r = new InputStreamReader(BanterLines.class.getResourceAsStream("lines.json"), StandardCharsets.UTF_8))
		{
			return gson.fromJson(r, BanterLines.class);
		}
		catch (Exception e)
		{
			throw new IllegalStateException("Could not read lines.json", e);
		}
	}

	List<String> generic(Tier tier)
	{
		return of(generic, tier);
	}

	List<String> source(String sourceId, Tier tier)
	{
		return sources == null || sourceId == null ? Collections.emptyList() : of(sources.get(sourceId), tier);
	}

	List<String> item(String itemName, Tier tier)
	{
		return items == null || itemName == null
			? Collections.emptyList()
			: of(items.get(itemName.toLowerCase(Locale.ROOT)), tier);
	}

	Map<String, List<String>> allGeneric()
	{
		return generic;
	}

	Map<String, Map<String, List<String>>> allSources()
	{
		return sources;
	}

	Map<String, Map<String, List<String>>> allItems()
	{
		return items;
	}

	private static List<String> of(Map<String, List<String>> byTier, Tier tier)
	{
		if (byTier == null)
		{
			return Collections.emptyList();
		}
		List<String> lines = byTier.get(tier.key);
		return lines == null ? Collections.emptyList() : lines;
	}
}
