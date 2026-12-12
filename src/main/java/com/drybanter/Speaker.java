package com.drybanter;

import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.Player;

/** Says a line as the local player: overhead and/or in the chatbox. Client-side only. */
class Speaker
{
	/** How long overhead text stays, in client cycles (20 ms each). */
	static final int OVERHEAD_CYCLES = 200;

	private final Client client;

	Speaker(Client client)
	{
		this.client = client;
	}

	/** Must run on the client thread. */
	void say(String line, boolean overhead, boolean chatbox)
	{
		Player player = client.getLocalPlayer();
		if (player == null)
		{
			return;
		}
		if (overhead)
		{
			player.setOverheadText(line);
			player.setOverheadCycle(OVERHEAD_CYCLES);
		}
		if (chatbox)
		{
			client.addChatMessage(ChatMessageType.PUBLICCHAT, player.getName(), line, null);
		}
	}
}
