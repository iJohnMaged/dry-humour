package com.drybanter;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class PetMessagesTest
{
	@Test
	public void recognisesAllThreePetMessages()
	{
		assertTrue(PetMessages.isPetDrop("You have a funny feeling like you're being followed."));
		assertTrue(PetMessages.isPetDrop("You feel something weird sneaking into your backpack."));
		assertTrue(PetMessages.isPetDrop("You have a funny feeling like you would have been followed..."));
		assertFalse(PetMessages.isPetDrop("Your Vorkath kill count is: 12."));
	}
}
