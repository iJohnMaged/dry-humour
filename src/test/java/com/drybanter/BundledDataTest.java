package com.drybanter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/** Checks the bundled sources.json and lines.json against each other. */
public class BundledDataTest
{
	private static final Set<String> PLACEHOLDERS = new HashSet<>(Arrays.asList(
		"kc", "boss", "unit", "item", "target", "x", "pct"));
	private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^}]*)}");

	private final SourceCatalog catalog = SourceCatalog.load(new Gson());
	private final BanterLines lines = BanterLines.load(new Gson());

	@Test
	public void sourcesAreComplete()
	{
		Set<String> ids = new HashSet<>();
		for (Source s : catalog.all())
		{
			assertTrue("duplicate id " + s.getId(), ids.add(s.getId()));
			assertNotNull(s.getName());
			assertNotNull(s.getUnit());
			assertNotNull(s.getCategory());
			assertFalse(s.getUniques().isEmpty());
			int pets = 0;
			Set<String> names = new HashSet<>();
			for (Unique u : s.getUniques())
			{
				assertTrue(s.getId() + " " + u.getName(), u.getOneIn() > 1);
				assertTrue("duplicate unique " + u.getName(), names.add(u.getName().toLowerCase(Locale.ROOT)));
				pets += u.isPet() ? 1 : 0;
			}
			assertTrue(pets <= 1);
			boolean detectable = !s.npcNames().isEmpty() || s.getEvent() != null
				|| s.getId().equals(DryBanterPlugin.BARRONITE);
			assertTrue(s.getId() + " has no way to be detected", detectable);
		}
	}

	@Test
	public void lookups()
	{
		assertEquals("vorkath", catalog.byNpc("vorkath").getId());
		assertEquals("kreearra", catalog.byNpc("Kree'arra").getId());
		assertEquals("barrows", catalog.byEvent("Barrows").getId());
		assertNotNull(catalog.byId(DryBanterPlugin.BARRONITE));
		assertEquals(null, catalog.byNpc("Nobody in particular"));
		// Skilling pets mostly come from plain skilling, so no source claims them
		assertEquals(null, catalog.byPet("Heron"));
		assertEquals(null, catalog.byPet("Tangleroot"));

		// NPCs sharing a name are told apart by id
		assertEquals("guard-cave-goblin", catalog.byNpc(2316, "Guard").getId());
		assertEquals("guard-prifddinas", catalog.byNpc(9182, "Guard").getId());
		assertEquals(null, catalog.byNpc(-1, "Guard"));
		assertEquals("vorkath", catalog.byNpc(8061, "Vorkath").getId());
		assertEquals("vorkath", catalog.byNpc(-1, "Vorkath").getId());
		assertEquals("grotesque-guardians", catalog.byNpc(7888, "Dusk").getId());
		assertNotNull(catalog.byId("barronite").unique("imcando HAMMER (broken)"));
	}

	@Test
	public void generatedFromTheWikiWithTheWikisRates()
	{
		assertTrue(catalog.all().size() > 300);
		assertEquals(5000, catalog.byNpc("Vorkath").unique("Skeletal visage").getOneIn(), 0.01);
		assertEquals(300, catalog.byId("barronite").unique("Imcando hammer (broken)").getOneIn(), 0.01);
		assertEquals("Imcando hammer", catalog.byId("barronite").unique("Imcando hammer (broken)").logName());
		// Barrows rolls once per brother: about 1/350 per item, 1/15 for any
		assertEquals(350.14, catalog.byEvent("Barrows").unique("Ahrim's hood").getOneIn(), 0.5);
		assertNotNull(catalog.byEvent("Clue Scroll (Elite)"));
		assertNotNull(catalog.byNpc("Dusk"));
	}

	@Test
	public void raidUniquesAreSharesOfAUniqueRoll()
	{
		for (String event : new String[]{"Chambers of Xeric", "Theatre of Blood", "Tombs of Amascut"})
		{
			Source raid = catalog.byEvent(event);
			assertTrue(event, raid.isRaid());
			assertEquals(event, 1, BanterEngine.rate(raid, raid.getUniques(), 1), 0.01);
		}
		assertEquals(30, catalog.byEvent("Chambers of Xeric").unique("Twisted bow").getOneIn(), 0.01);
		assertEquals(24, catalog.byEvent("Tombs of Amascut").unique("Tumeken's shadow (uncharged)").getOneIn(), 0.01);
	}

	@Test
	public void sharedTablesAndCommonItemsAreNotUniques()
	{
		for (Source s : catalog.all())
		{
			assertEquals(s.getId(), null, s.unique("Dragon spear"));
			assertEquals(s.getId(), null, s.unique("Shield left half"));
			if (s.isRaid())
			{
				continue;
			}
			for (Unique u : s.getUniques())
			{
				assertTrue(s.getId() + " " + u.getName(), u.getOneIn() >= 100);
			}
		}
	}

	@Test
	public void everyGenericTierHasLines()
	{
		for (Tier t : Tier.values())
		{
			assertTrue("no generic lines for " + t, lines.generic(t).size() >= 3);
		}
	}

	@Test
	public void sourceAndItemLinesPointAtRealThings()
	{
		for (String id : lines.allSources().keySet())
		{
			assertNotNull("lines for unknown source " + id, catalog.byId(id));
		}
		for (String item : lines.allItems().keySet())
		{
			boolean found = false;
			for (Source s : catalog.all())
			{
				found |= s.unique(item) != null;
			}
			assertTrue("lines for unknown item " + item, found);
		}
	}

	@Test
	public void onlyKnownTiersAndPlaceholders()
	{
		Set<String> tierKeys = new HashSet<>();
		for (Tier t : Tier.values())
		{
			tierKeys.add(t.key);
		}
		check(lines.allGeneric(), tierKeys);
		for (Map<String, List<String>> m : lines.allSources().values())
		{
			check(m, tierKeys);
		}
		for (Map<String, List<String>> m : lines.allItems().values())
		{
			check(m, tierKeys);
		}
	}

	private static void check(Map<String, List<String>> byTier, Set<String> tierKeys)
	{
		for (Map.Entry<String, List<String>> e : byTier.entrySet())
		{
			assertTrue("unknown tier " + e.getKey(), tierKeys.contains(e.getKey()));
			for (String line : e.getValue())
			{
				assertTrue("too long for overhead: " + line, line.length() <= 80);
				Matcher m = PLACEHOLDER.matcher(line);
				while (m.find())
				{
					assertTrue("unknown placeholder in: " + line, PLACEHOLDERS.contains(m.group(1)));
				}
				if (e.getKey().equals("duplicate"))
				{
					continue;
				}
				assertFalse("{target} only works in duplicate lines: " + line, line.contains("{target}"));
			}
		}
	}
}
