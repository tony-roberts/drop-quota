package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class GroundItemTrackerTest
{
	private final GroundItemTracker<String, String> ground = new GroundItemTracker<>();

	@Test
	public void pickingUpOneOfTwoLeavesTheTileMarked()
	{
		ground.add("tile", "area", 257);
		ground.add("tile", "area", 257);
		ground.remove("tile", 257);
		assertEquals(1, ground.getPiles().size());
		ground.remove("tile", 257);
		assertTrue(ground.getPiles().isEmpty());
	}

	@Test
	public void removingSomethingUnknownIsHarmless()
	{
		ground.remove("tile", 257);
		ground.add("tile", "area", 257);
		ground.remove("tile", 995);
		assertEquals(1, ground.getPiles().size());
	}

	@Test
	public void unloadingAnAreaOnlyForgetsThatArea()
	{
		ground.add("a", "old", 257);
		ground.add("b", "new", 257);
		ground.removeLayers("old"::equals);
		assertEquals(1, ground.getPiles().size());
	}
}
