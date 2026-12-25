package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.util.Set;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class HerbFormsTest
{
	@Test
	public void grimyAndCleanShareOneTarget()
	{
		assertEquals(ItemID.DWARF_WEED, HerbForms.primary(ItemID.UNIDENTIFIED_DWARF_WEED));
		assertTrue(HerbForms.allForms(ItemID.UNIDENTIFIED_DWARF_WEED).equals(HerbForms.allForms(ItemID.DWARF_WEED)));
		assertEquals(2, HerbForms.allForms(ItemID.DWARF_WEED).size());
	}

	@Test
	public void otherItemsStandAlone()
	{
		assertTrue(HerbForms.allForms(ItemID.COINS).equals(Set.of(ItemID.COINS)));
	}
}
