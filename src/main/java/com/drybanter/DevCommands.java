package com.drybanter;

import java.util.Arrays;
import java.util.Collections;
import java.util.function.Consumer;

/**
 * The ::dry command, only available when the client runs in developer mode. For testing lines
 * without grinding:
 * <pre>
 * ::dry hill-giant            how dry you are at a source
 * ::dry hill-giant 400        set the dryness; the next real attempt uses it
 * ::dry hill-giant 400 Giant key   set it to 399 and fake one more attempt with that drop
 * ::dry reset                 clear dryness everywhere
 * </pre>
 * Sources are given by id (see sources.json) or NPC / loot event name with dashes for spaces.
 */
class DevCommands
{
	static final String COMMAND = "dry";

	private final SourceCatalog catalog;
	private final BanterEngine engine;
	private final Consumer<String> chat;
	private final Consumer<String> say;

	DevCommands(SourceCatalog catalog, BanterEngine engine, Consumer<String> chat, Consumer<String> say)
	{
		this.catalog = catalog;
		this.engine = engine;
		this.chat = chat;
		this.say = say;
	}

	void run(String[] args)
	{
		if (args.length == 0)
		{
			chat.accept("Usage: ::dry <source> [attempts] [item] | ::dry reset");
			return;
		}
		if (args[0].equalsIgnoreCase("reset"))
		{
			for (Source s : catalog.all())
			{
				engine.setDry(s, 0);
			}
			chat.accept("Dryness cleared for every source.");
			return;
		}

		Source source = find(args[0]);
		if (source == null)
		{
			chat.accept("No source called " + args[0] + ". Use an id from sources.json, e.g. vorkath or hill-giant.");
			return;
		}
		if (args.length == 1)
		{
			status(source);
			return;
		}

		int attempts;
		try
		{
			attempts = Math.max(0, Integer.parseInt(args[1]));
		}
		catch (NumberFormatException e)
		{
			chat.accept("Attempts must be a number: ::dry " + source.getId() + " 400");
			return;
		}

		if (args.length == 2)
		{
			engine.setDry(source, attempts);
			status(source);
			return;
		}

		String item = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
		if (source.unique(item) == null)
		{
			chat.accept(item + " is not a unique of " + source.getName() + ".");
			return;
		}
		engine.setDry(source, Math.max(0, attempts - 1));
		String line = engine.onAttempts(source, attempts > 0 ? 1 : 0, Collections.singletonList(item));
		if (line != null)
		{
			say.accept(line);
		}
		status(source);
	}

	private Source find(String arg)
	{
		Source s = catalog.byId(arg.toLowerCase());
		if (s == null)
		{
			String name = arg.replace('-', ' ');
			s = catalog.byNpc(name);
			if (s == null)
			{
				s = catalog.byEvent(name);
			}
		}
		return s;
	}

	private void status(Source s)
	{
		chat.accept(String.format("%s: %d %s dry, %sx the rate, %s chance to be this dry, %d of %d uniques missing.",
			s.getName(), engine.dryCount(s), s.getUnit(), BanterEngine.formatTimes(engine.expected(s)),
			BanterEngine.formatPercent(engine.chanceThisDry(s)), engine.targets(s).size(), s.getUniques().size()));
	}
}
