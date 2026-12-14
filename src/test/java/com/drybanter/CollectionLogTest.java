package com.drybanter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

public class CollectionLogTest
{
	@Test
	public void parsesNewItemMessages()
	{
		assertEquals("Imcando hammer (broken)",
			CollectionLog.newItem("New item added to your collection log: Imcando hammer (broken)"));
		assertEquals("Vorki", CollectionLog.newItem("New item added to your collection log: Vorki."));
		assertNull(CollectionLog.newItem("Your Vorkath kill count is: 5."));
	}

	@Test
	public void readsPagesAndForgetsItemsShownAsMissing()
	{
		MapStore store = new MapStore();
		CollectionLog log = new CollectionLog(store);
		Map<String, Boolean> page = new LinkedHashMap<>();
		page.put("Vorki", true);
		page.put("Skeletal visage", false);
		log.readPage(page);
		assertTrue(log.has("vorki"));
		assertFalse(log.has("Skeletal visage"));

		page.put("Vorki", false);
		log.readPage(page);
		assertFalse(log.has("Vorki"));
	}

	@Test
	public void savesPerProfileAndReloads()
	{
		MapStore store = new MapStore();
		new CollectionLog(store).add("Ancient globe");
		assertTrue(new CollectionLog(store).has("ancient GLOBE"));

		CollectionLog log = new CollectionLog(store);
		store.values.clear();
		log.reload();
		assertFalse(log.has("Ancient globe"));
	}

	@Test
	public void itemsFromALogMessageStayMissingForAFewTicks()
	{
		CollectionLog log = new CollectionLog(new MapStore());
		log.addFromMessage("Skeletal visage", 100);
		assertTrue(log.has("skeletal visage"));
		assertTrue(log.missing("Skeletal visage", 100 + CollectionLog.FRESH_TICKS));
		assertFalse(log.missing("Skeletal visage", 101 + CollectionLog.FRESH_TICKS));

		log.addFromMessage("Jar of decay", 200);
		log.add("Jar of decay");
		assertFalse("the drop was counted, so it is owned now", log.missing("Jar of decay", 200));
		assertTrue(log.missing("Vorki", 200));
	}
}
