package com.drybanter;

import net.runelite.client.config.ConfigManager;

/** Saves to the logged-in account's RuneLite profile. */
class ProfileStore implements StreakStore
{
	private final ConfigManager configManager;

	ProfileStore(ConfigManager configManager)
	{
		this.configManager = configManager;
	}

	@Override
	public String get(String key)
	{
		return configManager.getRSProfileConfiguration(DryBanterConfig.GROUP, key);
	}

	@Override
	public void set(String key, String value)
	{
		configManager.setRSProfileConfiguration(DryBanterConfig.GROUP, key, value);
	}
}
