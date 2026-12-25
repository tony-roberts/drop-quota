package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.util.Map;
import java.util.Set;
import net.runelite.http.api.RuneLiteAPI;
import org.junit.Test;

public class SavedDataTest
{
	private final Gson gson = RuneLiteAPI.GSON;

	@Test
	public void targetSurvivesSavingAndLoading()
	{
		StockTarget before = new StockTarget("Dwarf weed", 267, Set.of(217, 267), 500);
		StockTarget after = gson.fromJson(gson.toJson(before), StockTarget.class);
		assertTrue(after.isValid());
		assertTrue(after.getName().equals("Dwarf weed"));
		assertTrue(after.getItemIds().equals(Set.of(217, 267)));
		assertEquals(500, after.getTarget());
	}

	@Test
	public void snapshotSurvivesSavingAndLoading()
	{
		StockSnapshot after = gson.fromJson(gson.toJson(new StockSnapshot(1234, Map.of(217, 3), Map.of(217, 10), Map.of(217, 5))), StockSnapshot.class);
		StockTracker stock = new StockTracker();
		stock.restore(after);
		assertEquals(StockSnapshot.CURRENT_VERSION, after.getSchemaVersion());
		StockTarget herb = new StockTarget("Herb", 217, Set.of(217), 5);
		assertEquals(8, stock.owned(herb));
		stock.setCountGroupStorage(true);
		assertEquals(18, stock.owned(herb));
	}

	@Test
	public void countsFromBeforeGroupStorageStillLoad()
	{
		StockTracker stock = new StockTracker();
		stock.setCountGroupStorage(true);
		stock.restore(gson.fromJson("{\"schemaVersion\":1,\"bankReadAt\":5,\"bank\":{\"217\":6}}", StockSnapshot.class));
		StockTarget herb = new StockTarget("Herb", 217, Set.of(217), 5);
		assertEquals(6, stock.owned(herb));
		assertFalse(stock.isGroupStorageRead(herb));
	}

	@Test
	public void damagedTargetsAreRefused()
	{
		assertFalse(gson.fromJson("{}", StockTarget.class).isValid());
		assertFalse(gson.fromJson("{\"name\":\"X\",\"itemIds\":[null],\"target\":5}", StockTarget.class).isValid());
		assertEquals(0, gson.fromJson("{\"bankReadAt\":5}", StockSnapshot.class).getSchemaVersion());
	}
}
