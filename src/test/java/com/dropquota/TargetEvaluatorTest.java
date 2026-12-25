package com.dropquota;

import static org.junit.Assert.assertEquals;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.Test;

public class TargetEvaluatorTest
{
	private static final int RANARR = 257;
	private static final int COINS = 995;
	private static final int BONES = 526;

	private final StockTracker stock = new StockTracker();
	private final StockTarget ranarr = new StockTarget("Ranarr weed", RANARR, 500);
	private final StockTarget coins = new StockTarget("Coins", COINS, 1000);

	private StockState ranarrState()
	{
		return TargetEvaluator.evaluate(ranarr, stock).getState();
	}

	private static List<String> names(List<StockStatus> statuses)
	{
		return statuses.stream().map(status -> status.getTarget().getName()).collect(Collectors.toList());
	}

	@Test
	public void targetIsReachedAtExactlyTheAmount()
	{
		stock.setBank(Map.of(RANARR, 499), 1000);
		assertEquals(StockState.SHORT, ranarrState());
		stock.setBank(Map.of(RANARR, 500), 1000);
		assertEquals(StockState.STOCKED, ranarrState());
	}

	@Test
	public void usingItemsMakesThemNeededAgain()
	{
		stock.setBank(Map.of(RANARR, 500), 1000);
		stock.setBank(Map.of(RANARR, 180), 1000);
		assertEquals(StockState.SHORT, ranarrState());
	}

	@Test
	public void unreadBankOnlyMattersBelowTheTarget()
	{
		stock.setInventory(Map.of(RANARR, 3));
		assertEquals(StockState.UNKNOWN, ranarrState());
		stock.setInventory(Map.of(RANARR, 500));
		assertEquals(StockState.STOCKED, ranarrState());
	}

	@Test
	public void mostNeededComesFirstAndStockedLast()
	{
		stock.setBank(Map.of(RANARR, 400, COINS, 100, BONES, 9), 1000);
		StockTarget bones = new StockTarget("Bones", BONES, 5);
		assertEquals(List.of("Coins", "Ranarr weed", "Bones"),
			names(TargetEvaluator.evaluateAll(List.of(bones, ranarr, coins), stock)));
	}

	@Test
	public void onlyNeededItemsOnATileAreMarkedMostNeededFirst()
	{
		stock.setBank(Map.of(RANARR, 400, COINS, 100, BONES, 9), 1000);
		StockTarget bones = new StockTarget("Bones", BONES, 5);
		Map<Integer, StockStatus> statuses = TargetEvaluator.evaluateAll(List.of(ranarr, coins, bones), stock).stream()
			.collect(Collectors.toMap(status -> status.getTarget().getItemId(), Function.identity()));
		int untracked = 385;
		assertEquals(List.of("Coins", "Ranarr weed"),
			names(TargetEvaluator.needed(List.of(RANARR, BONES, untracked, COINS), statuses)));
	}
}
