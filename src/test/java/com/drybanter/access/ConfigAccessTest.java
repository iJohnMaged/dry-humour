package com.drybanter.access;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.drybanter.Chattiness;
import com.drybanter.DryBanterConfig;
import org.junit.Test;

/**
 * RuneLite reads settings through a proxy outside this plugin's package, so every setting type
 * must be public. This test only compiles while they are.
 */
public class ConfigAccessTest
{
	private final DryBanterConfig config = new DryBanterConfig()
	{
	};

	@Test
	public void settingsAreReadableFromOutsideThePackage()
	{
		Chattiness chattiness = config.chattiness();
		assertEquals(Chattiness.NORMAL, chattiness);
		assertTrue(config.overhead());
		assertTrue(config.bosses());
	}
}
