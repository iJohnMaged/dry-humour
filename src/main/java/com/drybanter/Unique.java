package com.drybanter;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** One unique drop of a source, with its rate as "1 in N" per attempt. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
class Unique
{
	private String name;
	private double oneIn;
	/** Pets never show up as loot; they are detected from the pet chat message. */
	private boolean pet;
	/** The collection log's name for the item, when it differs from the dropped item's name. */
	private String logName;

	Unique(String name, double oneIn, boolean pet)
	{
		this(name, oneIn, pet, null);
	}

	String logName()
	{
		return logName == null ? name : logName;
	}

	double rate()
	{
		return 1d / oneIn;
	}
}
