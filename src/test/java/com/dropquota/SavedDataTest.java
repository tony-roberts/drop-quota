package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class SavedDataTest
{
	private final Gson gson = new Gson();

	@Test
	public void targetSurvivesSavingAndLoading()
	{
		StockTarget before = new StockTarget("Dwarf weed", 267, Set.of(217, 267), 500, false);
		StockTarget after = gson.fromJson(gson.toJson(before), StockTarget.class);
		assertTrue(after.isValid());
		assertTrue(after.getName().equals("Dwarf weed"));
		assertTrue(after.getItemIds().equals(Set.of(217, 267)));
		assertEquals(500, after.getTarget());
		assertFalse(after.isEnabled());
	}

	@Test
	public void oldCombinedHerbTargetKeepsOnlyItsNamedItem()
	{
		StockTarget old = new StockTarget("Dwarf weed", 267, Set.of(217, 267), 500, false).withPrimaryOnly();
		assertTrue(old.getItemIds().equals(Set.of(267)));
		assertEquals(500, old.getTarget());
		assertFalse(old.isEnabled());
	}

	@Test
	public void snapshotSurvivesSavingAndLoading()
	{
		StockSnapshot after = gson.fromJson(gson.toJson(new StockSnapshot(1234, Map.of(217, 3), Map.of(217, 4), Map.of(217, 5))), StockSnapshot.class);
		StockTracker stock = new StockTracker();
		stock.restore(after);
		assertEquals(StockSnapshot.CURRENT_VERSION, after.getSchemaVersion());
		assertEquals(12, stock.owned(new StockTarget("Herb", 217, Set.of(217), 5, true)));
	}

	@Test
	public void snapshotFromBeforeTheHerbSackStillLoads()
	{
		StockSnapshot old = gson.fromJson("{\"schemaVersion\":1,\"bankReadAt\":5,\"bank\":{\"217\":6}}", StockSnapshot.class);
		StockTracker stock = new StockTracker();
		stock.restore(old);
		assertEquals(6, stock.owned(new StockTarget("Herb", 217, Set.of(217), 5, true)));
		assertFalse(stock.getHerbSack().isKnown());
	}

	@Test
	public void damagedTargetsAreRefused()
	{
		assertFalse(gson.fromJson("{}", StockTarget.class).isValid());
		assertFalse(gson.fromJson("{\"name\":\"X\",\"itemIds\":[null],\"target\":5}", StockTarget.class).isValid());
		assertEquals(0, gson.fromJson("{\"bankReadAt\":5}", StockSnapshot.class).getSchemaVersion());
	}
}
