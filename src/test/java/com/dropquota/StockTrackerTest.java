package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.util.List;
import java.util.Map;
import net.runelite.api.Item;
import org.junit.Test;

public class StockTrackerTest
{
	private static final int GRIMY = 207;
	private static final int GRIMY_NOTED = 208;
	private static final int GRIMY_PLACEHOLDER = 14_000;
	private static final int CLEAN = 257;
	private static final int RUNE = 560;

	private final StockTracker stock = new StockTracker();

	private static int canonical(int itemId)
	{
		return itemId == GRIMY_NOTED || itemId == GRIMY_PLACEHOLDER ? GRIMY : itemId;
	}

	private static Map<Integer, Integer> items(int... idsAndQuantities)
	{
		Item[] items = new Item[idsAndQuantities.length / 2];
		for (int i = 0; i < items.length; i++)
		{
			items[i] = new Item(idsAndQuantities[i * 2], idsAndQuantities[i * 2 + 1]);
		}
		return StockTracker.tally(items, StockTrackerTest::canonical, itemId -> itemId == GRIMY_PLACEHOLDER);
	}

	private static List<StockTarget> targetFor(int itemId)
	{
		return List.of(new StockTarget("Item", itemId, 500));
	}

	@Test
	public void notedAndUnnotedAreCombined()
	{
		stock.setInventory(items(GRIMY_NOTED, 200, GRIMY, 100));
		assertEquals(300, stock.owned(GRIMY));
	}

	@Test
	public void grimyAndCleanAreCountedSeparately()
	{
		stock.setBank(items(GRIMY, 250, CLEAN, 40), 1000);
		assertEquals(250, stock.owned(GRIMY));
		assertEquals(40, stock.owned(CLEAN));
	}

	@Test
	public void depositingDoesNotChangeTheTotal()
	{
		stock.setBank(items(GRIMY, 100), 1000);
		stock.setInventory(items(GRIMY, 1, GRIMY, 1, GRIMY, 1));
		assertEquals(103, stock.owned(GRIMY));

		stock.setInventory(items());
		stock.setBank(items(GRIMY, 103), 1000);
		assertEquals(103, stock.owned(GRIMY));
	}

	@Test
	public void emptySlotsPlaceholdersAndOtherItemsAreIgnored()
	{
		stock.setBank(items(-1, 0, GRIMY, 0, 995, 5000, GRIMY, 7), 1000);
		assertEquals(7, stock.owned(GRIMY));
	}

	@Test
	public void withdrawingEverythingDoesNotCountThePlaceholder()
	{
		stock.setBank(items(GRIMY, 5), 1000);
		stock.setBank(items(GRIMY_PLACEHOLDER, 1), 1000);
		stock.setInventory(items(GRIMY, 5));
		assertEquals(5, stock.owned(GRIMY));
	}

	@Test
	public void unreadBankIsNotTheSameAsAnEmptyBank()
	{
		assertFalse(stock.isBankRead(GRIMY));
		stock.setBank(items(), 1000);
		assertTrue(stock.isBankRead(GRIMY));
		assertEquals(0, stock.owned(GRIMY));
	}

	@Test
	public void clearingForgetsThePreviousCharacter()
	{
		stock.setBank(items(GRIMY, 400), 1000);
		stock.setInventory(items(GRIMY, 20));
		stock.clear();
		assertEquals(0, stock.owned(GRIMY));
		assertFalse(stock.isBankRead(GRIMY));
	}

	@Test
	public void hugeStacksDoNotOverflow()
	{
		stock.setBank(items(GRIMY, Integer.MAX_VALUE), 1000);
		stock.setInventory(items(GRIMY, Integer.MAX_VALUE));
		assertEquals(2L * Integer.MAX_VALUE, stock.owned(GRIMY));
	}

	@Test
	public void savedCountsComeBackAfterARestart()
	{
		stock.setBank(items(GRIMY, 100, 995, 5000), 1234);
		StockSnapshot saved = stock.snapshot(targetFor(GRIMY));
		assertFalse(saved.getBank().containsKey(995));

		StockTracker afterRestart = new StockTracker();
		afterRestart.restore(saved);
		assertTrue(afterRestart.isBankRead(GRIMY));
		assertEquals(100, afterRestart.owned(GRIMY));
		assertEquals(1234, afterRestart.getBankReadAt());
	}

	@Test
	public void targetAddedAfterARestartIsUnknownUntilTheBankOpens()
	{
		stock.restore(new StockSnapshot(1234, Map.of(GRIMY, 5, CLEAN, 0), Map.of(), Map.of(), null));
		assertFalse(stock.isBankRead(995));
		assertFalse(stock.snapshot(targetFor(995)).getBank().containsKey(995));
		stock.setBank(items(995, 50), 2000);
		assertTrue(stock.isBankRead(995));
	}

	@Test
	public void depositBoxKeepsTheTotalUntilTheBankIsRead()
	{
		stock.setBank(items(GRIMY, 100), 1000);
		stock.setInventory(items(GRIMY, 28));
		stock.onTick(true);
		stock.setInventory(items());
		assertTrue(stock.onTick(true));
		assertEquals(128, stock.owned(GRIMY));

		stock.setBank(items(GRIMY, 128), 2000);
		assertEquals(128, stock.owned(GRIMY));
	}

	@Test
	public void depositsInTheTickThatTheBoxClosesStillCount()
	{
		stock.setInventory(items(GRIMY, 28));
		stock.onTick(true);
		stock.setInventory(items(GRIMY, 1));
		stock.onTick(false);
		assertEquals(28, stock.owned(GRIMY));

		// Used after the box closed, so really gone
		stock.setInventory(items());
		stock.onTick(false);
		assertEquals(27, stock.owned(GRIMY));
	}

	@Test
	public void itemUsedOnADepositBoxKeepsTheTotal()
	{
		stock.setInventory(items(GRIMY, 28));
		stock.onTick(false);
		stock.setUsedOnDepositBox(true);
		// Still walking to it, or choosing how many
		assertFalse(stock.onTick(false));
		stock.setInventory(items(GRIMY, 27));
		assertTrue(stock.onTick(false));
		assertEquals(28, stock.owned(GRIMY));

		// Dropped afterwards, so really gone
		stock.setInventory(items(GRIMY, 26));
		stock.onTick(false);
		assertEquals(27, stock.owned(GRIMY));
	}

	@Test
	public void doingSomethingElseOnTheWayToADepositBoxIsNotADeposit()
	{
		stock.setInventory(items(GRIMY, 28));
		stock.onTick(false);
		stock.setUsedOnDepositBox(true);
		stock.onTick(false);
		stock.setUsedOnDepositBox(false);
		stock.setInventory(items(GRIMY, 27));
		stock.onTick(false);
		assertEquals(27, stock.owned(GRIMY));
	}

	@Test
	public void itemsLostBetweenWorldsAreNotDeposits()
	{
		stock.setInventory(items(GRIMY, 28));
		stock.onTick(true);
		stock.leaveWorld();
		stock.setInventory(items());
		stock.onTick(false);
		assertEquals(0, stock.owned(GRIMY));
	}

	@Test
	public void depositsSurviveARestart()
	{
		stock.setBank(items(GRIMY, 100), 1000);
		stock.setInventory(items(GRIMY, 28));
		stock.onTick(true);
		stock.setInventory(items());
		stock.onTick(true);

		StockTracker afterRestart = new StockTracker();
		afterRestart.restore(stock.snapshot(targetFor(GRIMY)));
		assertEquals(128, afterRestart.owned(GRIMY));
	}

	@Test
	public void usingItemsWithoutADepositBoxLowersTheTotal()
	{
		stock.setInventory(items(GRIMY, 28));
		stock.onTick(false);
		stock.setInventory(items(GRIMY, 27));
		assertFalse(stock.onTick(false));
		assertEquals(27, stock.owned(GRIMY));
	}

	@Test
	public void groupStorageCountsOnlyWhenAskedTo()
	{
		stock.setBank(items(GRIMY, 100), 1000);
		stock.setGroupStorage(items(GRIMY, 250));
		assertEquals(100, stock.owned(GRIMY));
		stock.setCountGroupStorage(true);
		assertEquals(350, stock.owned(GRIMY));
	}

	@Test
	public void groupStorageSurvivesARestartButNotAnotherCharacter()
	{
		stock.setCountGroupStorage(true);
		stock.setGroupStorage(items(GRIMY, 250));
		StockSnapshot saved = stock.snapshot(targetFor(GRIMY));

		stock.clear();
		assertEquals(0, stock.owned(GRIMY));
		assertFalse(stock.isGroupStorageRead(GRIMY));

		stock.restore(saved);
		assertEquals(250, stock.owned(GRIMY));
		assertTrue(stock.isGroupStorageRead(GRIMY));
	}

	@Test
	public void runePouchCountsOnlyWhenAskedTo()
	{
		stock.setInventory(items(RUNE, 100));
		stock.setRunePouch(Map.of(RUNE, 16_000));
		assertEquals(100, stock.owned(RUNE));
		stock.setCountRunePouch(true);
		assertEquals(16_100, stock.owned(RUNE));

		stock.clear();
		assertEquals(0, stock.owned(RUNE));
	}

	@Test
	public void movingRunesIntoThePouchAtADepositBoxIsNotADeposit()
	{
		stock.setCountRunePouch(true);
		stock.setInventory(items(RUNE, 500));
		stock.onTick(true);
		stock.setInventory(items(RUNE, 100));
		stock.setRunePouch(Map.of(RUNE, 400));
		assertFalse(stock.onTick(true));
		assertEquals(500, stock.owned(RUNE));
	}

	@Test
	public void emptyingThePouchIntoADepositBoxKeepsTheTotal()
	{
		stock.setCountRunePouch(true);
		stock.setRunePouch(Map.of(RUNE, 400));
		stock.onTick(true);
		stock.setRunePouch(Map.of());
		assertTrue(stock.onTick(true));
		assertEquals(400, stock.owned(RUNE));
	}

	@Test
	public void castingFromThePouchLowersTheTotal()
	{
		stock.setCountRunePouch(true);
		stock.setRunePouch(Map.of(RUNE, 400));
		stock.onTick(false);
		stock.setRunePouch(Map.of(RUNE, 399));
		assertFalse(stock.onTick(false));
		assertEquals(399, stock.owned(RUNE));
	}
}
