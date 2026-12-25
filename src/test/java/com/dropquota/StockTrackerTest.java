package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class StockTrackerTest
{
	private static final int GRIMY = 207;
	private static final int GRIMY_NOTED = 208;
	private static final int GRIMY_PLACEHOLDER = 14_000;
	private static final int CLEAN = 257;

	private final StockTarget ranarr = new StockTarget("Grimy ranarr weed", GRIMY, Set.of(GRIMY), 500);
	private final StockTracker stock = new StockTracker();

	private static int canonical(int itemId)
	{
		return itemId == GRIMY_NOTED || itemId == GRIMY_PLACEHOLDER ? GRIMY : itemId;
	}

	private static Map<Integer, Integer> items(int... idsAndQuantities)
	{
		int[] ids = new int[idsAndQuantities.length / 2];
		int[] quantities = new int[ids.length];
		for (int i = 0; i < ids.length; i++)
		{
			ids[i] = idsAndQuantities[i * 2];
			quantities[i] = idsAndQuantities[i * 2 + 1];
		}
		return StockTracker.tally(ids, quantities, StockTrackerTest::canonical, itemId -> itemId == GRIMY_PLACEHOLDER);
	}

	@Test
	public void notedAndUnnotedAreCombined()
	{
		stock.setInventory(items(GRIMY_NOTED, 200, GRIMY, 100));
		assertEquals(300, stock.owned(ranarr));
	}

	@Test
	public void grimyAndCleanAreCountedSeparately()
	{
		stock.setBank(items(GRIMY, 250, CLEAN, 40), 1000);
		assertEquals(250, stock.owned(ranarr));
		assertEquals(40, stock.owned(new StockTarget("Ranarr weed", CLEAN, Set.of(CLEAN), 500)));
	}

	@Test
	public void depositingDoesNotChangeTheTotal()
	{
		stock.setBank(items(GRIMY, 100), 1000);
		stock.setInventory(items(GRIMY, 1, GRIMY, 1, GRIMY, 1));
		assertEquals(103, stock.owned(ranarr));

		stock.setInventory(items());
		stock.setBank(items(GRIMY, 103), 1000);
		assertEquals(103, stock.owned(ranarr));
	}

	@Test
	public void emptySlotsPlaceholdersAndOtherItemsAreIgnored()
	{
		stock.setBank(items(-1, 0, GRIMY, 0, 995, 5000, GRIMY, 7), 1000);
		assertEquals(7, stock.owned(ranarr));
	}

	@Test
	public void withdrawingEverythingDoesNotCountThePlaceholder()
	{
		stock.setBank(items(GRIMY, 5), 1000);
		stock.setBank(items(GRIMY_PLACEHOLDER, 1), 1000);
		stock.setInventory(items(GRIMY, 5));
		assertEquals(5, stock.owned(ranarr));
	}

	@Test
	public void unreadBankIsNotTheSameAsAnEmptyBank()
	{
		assertFalse(stock.isBankRead(ranarr));
		stock.setBank(items(), 1000);
		assertTrue(stock.isBankRead(ranarr));
		assertEquals(0, stock.owned(ranarr));
	}

	@Test
	public void clearingForgetsThePreviousCharacter()
	{
		stock.setBank(items(GRIMY, 400), 1000);
		stock.setInventory(items(GRIMY, 20));
		stock.clear();
		assertEquals(0, stock.owned(ranarr));
		assertFalse(stock.isBankRead(ranarr));
	}

	@Test
	public void hugeStacksDoNotOverflow()
	{
		stock.setBank(items(GRIMY, Integer.MAX_VALUE), 1000);
		stock.setInventory(items(GRIMY, Integer.MAX_VALUE));
		assertEquals(2L * Integer.MAX_VALUE, stock.owned(ranarr));
	}

	@Test
	public void savedCountsComeBackAfterARestart()
	{
		stock.setBank(items(GRIMY, 100, 995, 5000), 1234);
		StockSnapshot saved = stock.snapshot(List.of(ranarr));
		assertFalse(saved.getBank().containsKey(995));

		StockTracker afterRestart = new StockTracker();
		afterRestart.restore(saved);
		assertTrue(afterRestart.isBankRead(ranarr));
		assertEquals(100, afterRestart.owned(ranarr));
		assertEquals(1234, afterRestart.getBankReadAt());
	}

	@Test
	public void targetAddedAfterARestartIsUnknownUntilTheBankOpens()
	{
		stock.restore(new StockSnapshot(1234, Map.of(GRIMY, 5, CLEAN, 0), null, null));
		StockTarget coins = new StockTarget("Coins", 995, Set.of(995), 1000);
		assertFalse(stock.isBankRead(coins));
		assertFalse(stock.snapshot(List.of(coins)).getBank().containsKey(995));
		stock.setBank(items(995, 50), 2000);
		assertTrue(stock.isBankRead(coins));
	}

	@Test
	public void depositBoxKeepsTheTotalUntilTheBankIsRead()
	{
		stock.setBank(items(GRIMY, 100), 1000);
		stock.setInventory(items(GRIMY, 28));
		stock.onTick(true);
		stock.setInventory(items());
		assertTrue(stock.onTick(true));
		assertEquals(128, stock.owned(ranarr));

		stock.setBank(items(GRIMY, 128), 2000);
		assertEquals(128, stock.owned(ranarr));
	}

	@Test
	public void usingItemsWithoutADepositBoxLowersTheTotal()
	{
		stock.setInventory(items(GRIMY, 28));
		stock.onTick(false);
		stock.setInventory(items(GRIMY, 27));
		assertFalse(stock.onTick(false));
		assertEquals(27, stock.owned(ranarr));
	}

	@Test
	public void groupStorageCountsOnlyWhenAskedTo()
	{
		stock.setBank(items(GRIMY, 100), 1000);
		stock.setGroupStorage(items(GRIMY, 250));
		assertEquals(100, stock.owned(ranarr));
		stock.setCountGroupStorage(true);
		assertEquals(350, stock.owned(ranarr));
	}

	@Test
	public void groupStorageSurvivesARestartButNotAnotherCharacter()
	{
		stock.setCountGroupStorage(true);
		stock.setGroupStorage(items(GRIMY, 250));
		StockSnapshot saved = stock.snapshot(List.of(ranarr));

		stock.clear();
		assertEquals(0, stock.owned(ranarr));
		assertFalse(stock.isGroupStorageRead(ranarr));

		stock.restore(saved);
		assertEquals(250, stock.owned(ranarr));
		assertTrue(stock.isGroupStorageRead(ranarr));
	}
}
