package com.drybanter;

/** What kind of moment a line is for. The first four are dryness levels. */
enum Tier
{
	FRESH("fresh"),
	DRY("dry"),
	VERY_DRY("veryDry"),
	CURSED("cursed"),
	/** A missing unique finally dropped. */
	RELIEF("relief"),
	/** A missing unique dropped well before the rate. */
	SPOONED("spooned"),
	/** A unique you already have dropped while others are still missing. */
	DUPLICATE("duplicate"),
	/** Every unique of the source is in the collection log. */
	DONE("done");

	final String key;

	Tier(String key)
	{
		this.key = key;
	}
}
