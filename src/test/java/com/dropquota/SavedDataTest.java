package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.util.List;
import net.runelite.http.api.RuneLiteAPI;
import org.junit.Test;

/** Players lose their targets or counts if these texts can no longer be read. */
public class SavedDataTest
{
	private static final String TARGET = "{\"name\":\"Coins\",\"primaryItemId\":995,\"target\":500}";
	private static final String COUNTS = "{\"bankReadAt\":1234,\"bank\":{\"995\":3},\"groupStorage\":{\"995\":10},\"pendingDeposits\":{\"995\":5}}";

	private final Gson gson = RuneLiteAPI.GSON;

	@Test
	public void targetFormatStaysTheSame()
	{
		StockTarget target = new StockTarget("Coins", 995, 500);
		assertEquals(TARGET, gson.toJson(target));
		assertEquals(target, gson.fromJson(TARGET, StockTarget.class));
	}

	@Test
	public void countsFormatStaysTheSame()
	{
		StockTracker stock = new StockTracker();
		stock.setCountGroupStorage(true);
		stock.restore(gson.fromJson(COUNTS, StockSnapshot.class));
		assertEquals(18, stock.owned(995));
		assertEquals(1234, stock.getBankReadAt());
		assertEquals(COUNTS, gson.toJson(stock.snapshot(List.of(new StockTarget("Coins", 995, 500)))));
	}

	@Test
	public void herbSackFormatStaysTheSame()
	{
		String saved = "{\"bankReadAt\":0,\"bank\":{},\"groupStorage\":{},\"pendingDeposits\":{},\"herbSack\":{\"207\":12}}";
		StockTracker stock = new StockTracker();
		stock.setCountHerbSack(true);
		stock.restore(gson.fromJson(saved, StockSnapshot.class));
		assertEquals(12, stock.owned(207));
		assertTrue(stock.getHerbSack().isKnown());
		assertEquals(saved, gson.toJson(stock.snapshot(List.of())));
	}

	@Test
	public void damagedTargetsAreRefused()
	{
		assertTrue(gson.fromJson(TARGET, StockTarget.class).isValid());
		assertFalse(gson.fromJson("{}", StockTarget.class).isValid());
		assertFalse(gson.fromJson("{\"name\":\"Coins\",\"target\":500}", StockTarget.class).isValid());
		assertFalse(gson.fromJson("{\"name\":\"Coins\",\"primaryItemId\":995,\"target\":0}", StockTarget.class).isValid());
	}

	@Test
	public void damagedCountsAreLeftOut()
	{
		StockTracker stock = new StockTracker();
		stock.restore(gson.fromJson("{\"bank\":{\"995\":null,\"526\":7}}", StockSnapshot.class));
		assertEquals(0, stock.owned(995));
		assertFalse(stock.isBankRead(995));
		assertEquals(7, stock.owned(526));
	}
}
