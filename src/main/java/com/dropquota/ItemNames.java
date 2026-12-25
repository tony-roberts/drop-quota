package com.dropquota;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntFunction;
import lombok.Value;

/**
 * The names of all items, kept so that a search does not have to ask the game
 * for every item again. Reading them takes a while, so it is done in slices.
 */
class ItemNames
{
	@Value
	static class Entry
	{
		int itemId;
		String name;
		String lowerCaseName;
		boolean tradeable;

		Entry(int itemId, String name, boolean tradeable)
		{
			this.itemId = itemId;
			this.name = name;
			this.lowerCaseName = name.toLowerCase();
			this.tradeable = tradeable;
		}
	}

	private final int itemCount;
	private final List<Entry> entries = new ArrayList<>();
	private int next;

	ItemNames(int itemCount)
	{
		this.itemCount = itemCount;
	}

	/**
	 * Reads more items, at least one, until the time is up.
	 *
	 * @param reader gives the entry for an item id, or null to leave it out
	 * @return whether every item has been read
	 */
	boolean readSlice(IntFunction<Entry> reader, BooleanSupplier timeUp)
	{
		while (!isReady())
		{
			Entry entry = reader.apply(next);
			next++;
			if (entry != null)
			{
				entries.add(entry);
			}
			if (timeUp.getAsBoolean())
			{
				break;
			}
		}
		return isReady();
	}

	boolean isReady()
	{
		return next >= itemCount;
	}

	/** @param search in lower case */
	List<Entry> containing(String search)
	{
		List<Entry> matches = new ArrayList<>();
		for (Entry entry : entries)
		{
			if (entry.getLowerCaseName().contains(search))
			{
				matches.add(entry);
			}
		}
		return matches;
	}
}
