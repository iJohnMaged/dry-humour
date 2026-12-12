package com.drybanter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.Test;

public class LinePickerTest
{
	private static Map<String, List<String>> tier(String key, String... lines)
	{
		Map<String, List<String>> m = new HashMap<>();
		m.put(key, Arrays.asList(lines));
		return m;
	}

	@Test
	public void fillsPlaceholders()
	{
		Map<String, String> vars = new HashMap<>();
		vars.put("kc", "412");
		vars.put("boss", "Vorkath");
		assertEquals("412 Vorkath, 412!", LinePicker.fill("{kc} {boss}, {kc}!", vars));
	}

	@Test
	public void usesGenericWhenSourceAndItemHaveNothing()
	{
		BanterLines lines = new BanterLines(tier("dry", "generic"), Collections.emptyMap(), Collections.emptyMap());
		LinePicker picker = new LinePicker(lines, new Random(1));
		for (int i = 0; i < 20; i++)
		{
			assertEquals("generic", picker.pick(Tier.DRY, "vorkath", "Vorki", Collections.emptyMap()));
		}
	}

	@Test
	public void returnsNullWhenNoPoolHasTheTier()
	{
		BanterLines lines = new BanterLines(tier("dry", "generic"), null, null);
		assertNull(new LinePicker(lines, new Random(1)).pick(Tier.CURSED, "x", "y", Collections.emptyMap()));
	}

	@Test
	public void mixesAllThreePools()
	{
		Map<String, Map<String, List<String>>> sources = new HashMap<>();
		sources.put("vorkath", tier("dry", "source"));
		Map<String, Map<String, List<String>>> items = new HashMap<>();
		items.put("vorki", tier("dry", "item"));
		BanterLines lines = new BanterLines(tier("dry", "generic"), sources, items);
		LinePicker picker = new LinePicker(lines, new Random(7));
		Set<String> seen = new HashSet<>();
		for (int i = 0; i < 60; i++)
		{
			seen.add(picker.pick(Tier.DRY, "vorkath", "Vorki", Collections.emptyMap()));
		}
		assertEquals(new HashSet<>(Arrays.asList("generic", "source", "item")), seen);
	}

	@Test
	public void avoidsRecentLines()
	{
		BanterLines lines = new BanterLines(tier("dry", "a", "b"), null, null);
		LinePicker picker = new LinePicker(lines, new Random(3));
		String prev = picker.pick(Tier.DRY, null, null, Collections.emptyMap());
		for (int i = 0; i < 10; i++)
		{
			String next = picker.pick(Tier.DRY, null, null, Collections.emptyMap());
			assertNotEquals(prev, next);
			prev = next;
		}
	}

	@Test
	public void repeatsRatherThanStaysQuietWhenAllAreRecent()
	{
		BanterLines lines = new BanterLines(tier("dry", "only"), null, null);
		LinePicker picker = new LinePicker(lines, new Random(3));
		assertEquals("only", picker.pick(Tier.DRY, null, null, Collections.emptyMap()));
		assertEquals("only", picker.pick(Tier.DRY, null, null, Collections.emptyMap()));
		assertTrue(LinePicker.RECENT > 1);
	}
}
