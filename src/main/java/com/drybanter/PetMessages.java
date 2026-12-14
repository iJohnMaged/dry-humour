package com.drybanter;

/** The game messages that mean a pet dropped (followed, sent to the inventory, or already owned). */
final class PetMessages
{
	private PetMessages()
	{
	}

	static boolean isPetDrop(String message)
	{
		return message.startsWith("You have a funny feeling like you're being followed")
			|| message.startsWith("You feel something weird sneaking into your backpack")
			|| message.startsWith("You have a funny feeling like you would have been followed");
	}
}
