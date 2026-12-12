package com.drybanter;

import lombok.RequiredArgsConstructor;

/** How often your character speaks up. Scales the chance per attempt and the cooldown. */
@RequiredArgsConstructor
public enum Chattiness
{
	QUIET("Quiet", 0.5, 180_000),
	NORMAL("Normal", 1, 90_000),
	CHATTY("Chatty", 2, 45_000);

	private final String label;
	final double chanceFactor;
	final long cooldownMillis;

	@Override
	public String toString()
	{
		return label;
	}
}
