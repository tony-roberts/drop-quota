package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class ItemNamesTest
{
	private static final String[] ITEMS = {"Shark", null, "Raw shark", "Coins"};

	private static ItemNames.Entry read(int itemId)
	{
		return ITEMS[itemId] == null ? null : new ItemNames.Entry(itemId, ITEMS[itemId], true);
	}

	@Test
	public void readsEveryItemOnceAcrossSlices()
	{
		ItemNames names = new ItemNames(ITEMS.length);
		int slices = 1;
		while (!names.readSlice(ItemNamesTest::read, () -> true))
		{
			assertFalse(names.isReady());
			slices++;
		}
		assertTrue(names.isReady());
		assertEquals(ITEMS.length, slices);
		assertEquals(3, names.containing("").size());
	}

	@Test
	public void findsNamesWhateverTheirCapitals()
	{
		ItemNames names = new ItemNames(ITEMS.length);
		assertTrue(names.readSlice(ItemNamesTest::read, () -> false));
		assertEquals(2, names.containing("shark").size());
		assertEquals("Raw shark", names.containing("raw").get(0).getName());
		assertEquals(0, names.containing("lobster").size());
	}
}
