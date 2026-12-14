package com.drybanter;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** All tracked sources, looked up by id, NPC name or loot event name. */
class SourceCatalog
{
	private final List<Source> sources;
	private final Map<String, Source> byId = new HashMap<>();
	private final Map<String, Source> byNpc = new HashMap<>();
	private final Map<Integer, Source> byNpcId = new HashMap<>();
	private final Map<String, Source> byPet = new HashMap<>();
	private final Map<String, Source> byEvent = new HashMap<>();

	SourceCatalog(List<Source> sources)
	{
		this.sources = sources;
		for (Source s : sources)
		{
			byId.put(s.getId(), s);
			Unique pet = s.pet();
			if (pet != null)
			{
				byPet.putIfAbsent(pet.logName().toLowerCase(Locale.ROOT), s);
				byPet.putIfAbsent(pet.getName().toLowerCase(Locale.ROOT), s);
			}
			for (int npcId : s.npcIdList())
			{
				byNpcId.putIfAbsent(npcId, s);
			}
			for (String npc : s.npcNames())
			{
				// Several wiki pages can share an NPC name; the page named after it wins
				String key = npc.toLowerCase(Locale.ROOT);
				Source taken = byNpc.get(key);
				if (taken == null || (!taken.getName().equalsIgnoreCase(npc) && s.getName().equalsIgnoreCase(npc)))
				{
					byNpc.put(key, s);
				}
			}
			if (s.getEvent() != null)
			{
				byEvent.put(s.getEvent().toLowerCase(Locale.ROOT), s);
			}
		}
	}

	/** Reads the bundled sources.json. */
	static SourceCatalog load(Gson gson)
	{
		try (Reader r = new InputStreamReader(SourceCatalog.class.getResourceAsStream("sources.json"), StandardCharsets.UTF_8))
		{
			List<Source> list = gson.fromJson(r, new TypeToken<List<Source>>()
			{
			}.getType());
			return new SourceCatalog(list);
		}
		catch (Exception e)
		{
			throw new IllegalStateException("Could not read sources.json", e);
		}
	}

	List<Source> all()
	{
		return sources;
	}

	Source byId(String id)
	{
		return byId.get(id);
	}

	Source byNpc(String npcName)
	{
		return npcName == null ? null : byNpc.get(npcName.toLowerCase(Locale.ROOT));
	}

	/** The source for a killed NPC: by its id, else by its name for NPCs the wiki has no id for. */
	Source byNpc(int npcId, String npcName)
	{
		Source s = byNpcId.get(npcId);
		if (s != null)
		{
			return s;
		}
		s = byNpc(npcName);
		// An unknown id (say, added after the data was built) still counts for the page named after the
		// NPC, but not for another page that shares the name: a Varrock guard is not a cave goblin guard
		return s != null && (s.npcIdList().isEmpty() || s.getName().equalsIgnoreCase(npcName)) ? s : null;
	}

	/** The source whose pet this is, or null. */
	Source byPet(String petName)
	{
		return petName == null ? null : byPet.get(petName.trim().toLowerCase(Locale.ROOT));
	}

	Source byEvent(String eventName)
	{
		return eventName == null ? null : byEvent.get(eventName.toLowerCase(Locale.ROOT));
	}
}
