package com.drybanter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.Test;

public class DevCommandsTest
{
	private final SourceCatalog catalog = SourceCatalog.load(new Gson());
	private final MapStore store = new MapStore();
	private final BanterEngine engine = new BanterEngine(new CollectionLog(store), store,
		new LinePicker(BanterLines.load(new Gson()), new Random(1)), new Random(1), () -> 0L);
	private final List<String> chat = new ArrayList<>();
	private final List<String> said = new ArrayList<>();
	private final DevCommands commands = new DevCommands(catalog, engine, chat::add, said::add);

	private String last()
	{
		return chat.get(chat.size() - 1);
	}

	@Test
	public void setsDrynessFromAttempts()
	{
		commands.run(new String[]{"hill-giant", "400"});
		Source giant = catalog.byId("hill-giant");
		assertEquals(400, engine.dryCount(giant));
		double rate = Dryness.combinedRate(giant.getUniques());
		assertEquals(400 * rate, engine.expected(giant), 1e-9);
		assertEquals(Math.pow(1 - rate, 400), engine.chanceThisDry(giant), 1e-9);
		assertTrue(last(), last().startsWith("Hill Giant: 400 kills dry"));
	}

	@Test
	public void fakesADropAndSaysTheLine()
	{
		commands.run(new String[]{"vorkath", "3000", "Skeletal", "visage"});
		assertEquals(1, said.size());
		assertEquals(0, engine.dryCount(catalog.byId("vorkath")));
	}

	@Test
	public void findsSourcesByNpcOrEventName()
	{
		commands.run(new String[]{"General-Graardor"});
		assertTrue(last(), last().startsWith("General Graardor:"));
		commands.run(new String[]{"Chambers-of-Xeric", "10"});
		assertTrue(last(), last().startsWith("Chambers of Xeric: 10 raids dry"));
	}

	@Test
	public void resetsEverything()
	{
		commands.run(new String[]{"vorkath", "3000"});
		commands.run(new String[]{"reset"});
		assertEquals(0, engine.dryCount(catalog.byId("vorkath")));
	}

	@Test
	public void explainsMistakes()
	{
		commands.run(new String[]{});
		assertTrue(last().startsWith("Usage"));
		commands.run(new String[]{"nowhere"});
		assertTrue(last().startsWith("No source called nowhere"));
		commands.run(new String[]{"vorkath", "lots"});
		assertTrue(last().startsWith("Attempts must be a number"));
		commands.run(new String[]{"vorkath", "5", "Twisted", "bow"});
		assertTrue(last().startsWith("Twisted bow is not a unique of Vorkath"));
	}
}
