package com.drybanter;

import java.util.HashMap;
import java.util.Map;

/** In-memory StreakStore for tests. */
class MapStore implements StreakStore
{
	final Map<String, String> values = new HashMap<>();

	@Override
	public String get(String key)
	{
		return values.get(key);
	}

	@Override
	public void set(String key, String value)
	{
		values.put(key, value);
	}
}
