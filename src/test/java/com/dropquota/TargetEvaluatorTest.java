package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class TargetEvaluatorTest
{
	private static final int RANARR = 257;
	private static final int COINS = 995;

	private final StockTracker stock = new StockTracker();
	private final StockTarget ranarr = new StockTarget("Ranarr weed", RANARR, Set.of(RANARR), 500, true);
	private final StockTarget coins = new StockTarget("Coins", COINS, Set.of(COINS), 1000, true);

	private StockStatus ranarrStatus()
	{
		return TargetEvaluator.evaluate(ranarr, stock);
	}

	@Test
	public void oneBelowTheTargetIsShort()
	{
		stock.setBank(Map.of(RANARR, 499), 1000);
		assertTrue(ranarrStatus().getState() == StockState.SHORT);
		assertTrue("499/500".equals(ranarrStatus().label()));
	}

	@Test
	public void exactlyTheTargetIsStocked()
	{
		stock.setBank(Map.of(RANARR, 500), 1000);
		assertTrue(ranarrStatus().getState() == StockState.STOCKED);
	}

	@Test
	public void usingHerbsBringsTheMarkerBack()
	{
		stock.setBank(Map.of(RANARR, 500), 1000);
		stock.setBank(Map.of(RANARR, 180), 1000);
		assertTrue(ranarrStatus().isNeeded());
	}

	@Test
	public void unreadBankIsMarkedWithAQuestionMark()
	{
		stock.setInventory(Map.of(RANARR, 3));
		assertTrue(ranarrStatus().getState() == StockState.UNKNOWN);
		assertTrue(ranarrStatus().isNeeded());
		assertTrue("?/500".equals(ranarrStatus().label()));
	}

	@Test
	public void sharedTileListsEveryNeededItemShortestFirst()
	{
		stock.setBank(Map.of(RANARR, 400, COINS, 100), 1000);
		Map<Integer, StockStatus> statuses = TargetEvaluator.byItemId(TargetEvaluator.evaluateSorted(List.of(ranarr, coins), stock));
		List<StockStatus> needed = TargetEvaluator.needed(List.of(RANARR, 526, COINS), statuses);
		assertEquals(2, needed.size());
		assertEquals("Coins", needed.get(0).getTarget().getName());
		assertEquals("Ranarr weed", needed.get(1).getTarget().getName());
	}

	@Test
	public void stockedAndUntrackedItemsAreNotMarked()
	{
		stock.setBank(Map.of(RANARR, 500), 1000);
		Map<Integer, StockStatus> statuses = TargetEvaluator.byItemId(TargetEvaluator.evaluateSorted(List.of(ranarr), stock));
		assertTrue(TargetEvaluator.needed(List.of(RANARR, 526), statuses).isEmpty());
	}

	@Test
	public void pausedTargetsAreNotMarked()
	{
		stock.setBank(Map.of(RANARR, 1), 1000);
		assertTrue(!TargetEvaluator.evaluate(ranarr.withEnabled(false), stock).isNeeded());
	}

	@Test
	public void panelListsShortestFirstThenStockedThenPaused()
	{
		stock.setBank(Map.of(RANARR, 400, COINS, 100, 1, 9), 1000);
		StockTarget stocked = new StockTarget("Stocked", 1, Set.of(1), 5, true);
		StockTarget paused = new StockTarget("Paused", 2, Set.of(2), 5, false);
		StringBuilder order = new StringBuilder();
		for (StockStatus status : TargetEvaluator.evaluateSorted(List.of(paused, stocked, ranarr, coins), stock))
		{
			order.append(status.getTarget().getName()).append(' ');
		}
		assertTrue("Coins Ranarr weed Stocked Paused ".equals(order.toString()));
	}
}
