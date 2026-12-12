package com.drybanter;

/** Per-account saved state. Backed by RuneLite profile config in the plugin, a map in tests. */
interface StreakStore
{
	String get(String key);

	void set(String key, String value);

	default int getInt(String key)
	{
		String v = get(key);
		try
		{
			return v == null ? 0 : Integer.parseInt(v);
		}
		catch (NumberFormatException e)
		{
			return 0;
		}
	}

	default void setInt(String key, int value)
	{
		set(key, Integer.toString(value));
	}
}
