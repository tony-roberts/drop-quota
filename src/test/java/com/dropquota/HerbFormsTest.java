package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class HerbFormsTest
{
	@Test
	public void sackHerbsAreFoundWithOrWithoutGrimy()
	{
		assertEquals(ItemID.UNIDENTIFIED_DWARF_WEED, (int) HerbForms.grimyByName("dwarf weed"));
		assertEquals(ItemID.UNIDENTIFIED_DWARF_WEED, (int) HerbForms.grimyByName("Grimy dwarf weed"));
	}

	@Test
	public void cleanHerbsAreNotGrimy()
	{
		assertTrue(HerbForms.isGrimy(ItemID.UNIDENTIFIED_DWARF_WEED));
		assertFalse(HerbForms.isGrimy(ItemID.DWARF_WEED));
	}
}
