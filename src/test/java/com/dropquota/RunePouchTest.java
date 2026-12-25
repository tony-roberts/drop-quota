package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;

public class RunePouchTest
{
	private final Map<Integer, Integer> varbits = new HashMap<>();

	private Map<Integer, Integer> read()
	{
		return RunePouch.read(varbit -> varbits.getOrDefault(varbit, 0), type -> 550 + type);
	}

	@Test
	public void everyFilledSlotIsCounted()
	{
		varbits.put(VarbitID.RUNE_POUCH_TYPE_1, 1);
		varbits.put(VarbitID.RUNE_POUCH_QUANTITY_1, 16_000);
		varbits.put(VarbitID.RUNE_POUCH_TYPE_4, 7);
		varbits.put(VarbitID.RUNE_POUCH_QUANTITY_4, 25);
		assertEquals(Map.of(551, 16_000, 557, 25), read());
	}

	@Test
	public void emptySlotsAreLeftOut()
	{
		varbits.put(VarbitID.RUNE_POUCH_TYPE_1, 1);
		varbits.put(VarbitID.RUNE_POUCH_QUANTITY_2, 5);
		assertEquals(Map.of(), read());
	}

	@Test
	public void onlyPouchVarbitsMatter()
	{
		assertTrue(RunePouch.isPouchVarbit(VarbitID.RUNE_POUCH_TYPE_6));
		assertTrue(RunePouch.isPouchVarbit(VarbitID.RUNE_POUCH_QUANTITY_1));
		assertFalse(RunePouch.isPouchVarbit(VarbitID.IRONMAN));
		// What the game reports when a whole varp changes
		assertFalse(RunePouch.isPouchVarbit(-1));
	}
}
