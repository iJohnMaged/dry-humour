package com.drybanter;

import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;

/**
 * Says a line as the local player: overhead and/or in the chatbox. Client-side only. The chatbox
 * copy is a game message ("Name: line"), not public chat, so other plugins never take it for
 * something the player said.
 */
class Speaker
{
	/** How long overhead text stays, in client cycles (20 ms each). */
	static final int OVERHEAD_CYCLES = 200;

	private final Client client;
	private final ChatMessageManager chatMessageManager;

	Speaker(Client client, ChatMessageManager chatMessageManager)
	{
		this.client = client;
		this.chatMessageManager = chatMessageManager;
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
			chatMessageManager.queue(QueuedMessage.builder()
				.type(ChatMessageType.GAMEMESSAGE)
				.runeLiteFormattedMessage(chatLine(player.getName(), line))
				.build());
		}
	}

	static String chatLine(String playerName, String line)
	{
		return new ChatMessageBuilder()
			.append(ChatColorType.HIGHLIGHT).append(playerName == null ? "You" : playerName).append(": ")
			.append(ChatColorType.NORMAL).append(line)
			.build();
	}
}
