package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Before;
import org.junit.Test;

public class HerbSackTest
{
	private static final int GRIMY = 217;
	private static final int CLEAN = 267;

	private final StockTarget dwarfWeed = new StockTarget("Dwarf weed", CLEAN, Set.of(GRIMY, CLEAN), 500, true);
	private final StockTracker stock = new StockTracker();
	private HerbSack sack;

	/** 100 in the bank, 10 carried and 5 in the sack. */
	@Before
	public void setUp()
	{
		sack = stock.getHerbSack();
		stock.setBank(Map.of(GRIMY, 100), 1000);
		stock.setInventory(Map.of(GRIMY, 10));
		sack.onMessage("You look in your herb sack and see:");
		sack.onMessage("5 x Grimy dwarf weed");
		stock.onTick(false);
		assertEquals(115, stock.owned(dwarfWeed));
	}

	@Test
	public void pickingUpWithTheSackOpenAddsOne()
	{
		assertTrue(sack.onMessage("You put the Grimy dwarf weed herb into your herb sack."));
		stock.onTick(false);
		assertEquals(116, stock.owned(dwarfWeed));
	}

	@Test
	public void fillingTheSackKeepsTheTotal()
	{
		sack.expectMove();
		sack.onMessage("You add the herbs to your sack.");
		stock.setInventory(Map.of());
		stock.onTick(false);
		assertEquals(15, sack.count(GRIMY));
		assertEquals(115, stock.owned(dwarfWeed));
	}

	@Test
	public void emptyingIntoTheInventoryKeepsTheTotal()
	{
		sack.expectMove();
		stock.onTick(false);
		stock.setInventory(Map.of(GRIMY, 13));
		stock.onTick(false);
		assertEquals(2, sack.count(GRIMY));
		assertEquals(115, stock.owned(dwarfWeed));
	}

	@Test
	public void emptyingIntoTheBankWhileDepositingKeepsTheTotal()
	{
		sack.expectMove();
		stock.setBank(Map.of(GRIMY, 115), 2000);
		stock.setInventory(Map.of());
		stock.onTick(false);
		assertEquals(0, sack.count(GRIMY));
		assertEquals(115, stock.owned(dwarfWeed));
	}

	@Test
	public void ordinaryBankingLeavesTheSackAlone()
	{
		stock.setBank(Map.of(GRIMY, 110), 2000);
		stock.setInventory(Map.of());
		stock.onTick(false);
		assertEquals(5, sack.count(GRIMY));
		assertEquals(115, stock.owned(dwarfWeed));
	}

	@Test
	public void depositBoxKeepsTheTotalUntilTheBankIsRead()
	{
		stock.setInventory(Map.of());
		stock.onTick(true);
		assertEquals(115, stock.owned(dwarfWeed));

		stock.setBank(Map.of(GRIMY, 110), 2000);
		stock.onTick(false);
		assertEquals(115, stock.owned(dwarfWeed));
	}

	@Test
	public void emptyingTheSackIntoADepositBoxKeepsTheTotal()
	{
		stock.depositHerbSack();
		stock.onTick(true);
		assertEquals(0, sack.count(GRIMY));
		assertEquals(115, stock.owned(dwarfWeed));
	}

	@Test
	public void fillingTheSackAtADepositBoxIsNotADeposit()
	{
		sack.expectMove();
		stock.setInventory(Map.of());
		stock.onTick(true);
		assertEquals(115, stock.owned(dwarfWeed));
	}

	@Test
	public void usingHerbsAwayFromABoxLowersTheTotal()
	{
		stock.setInventory(Map.of(GRIMY, 4));
		stock.onTick(false);
		assertEquals(109, stock.owned(dwarfWeed));
	}

	@Test
	public void anUnfinishedFillDoesNotCatchLaterChanges()
	{
		sack.expectMove();
		for (int i = 0; i < 3; i++)
		{
			stock.onTick(false);
		}
		stock.setInventory(Map.of());
		stock.onTick(false);
		assertEquals(5, sack.count(GRIMY));
	}

	@Test
	public void checkingCorrectsTheCount()
	{
		sack.onMessage("You look in your herb sack and see:");
		sack.onMessage("12 x Grimy ranarr weed");
		sack.onMessage("30 x Grimy dwarf weed");
		assertTrue(stock.onTick(false));
		assertEquals(30, sack.count(GRIMY));
		assertEquals(12, sack.count(207));
		sack.onMessage("The herb sack is empty.");
		assertEquals(110, stock.owned(dwarfWeed));
	}

	@Test
	public void sackAndDepositsSurviveARestart()
	{
		stock.setInventory(Map.of());
		stock.onTick(true);
		StockTracker afterRestart = new StockTracker();
		afterRestart.restore(stock.snapshot(List.of(dwarfWeed)));
		assertEquals(115, afterRestart.owned(dwarfWeed));
		assertTrue(afterRestart.getHerbSack().isKnown());
	}

	@Test
	public void switchingCharacterForgetsTheSack()
	{
		stock.clear();
		assertFalse(sack.isKnown());
		stock.setInventory(Map.of(GRIMY, 1));
		stock.onTick(true);
		assertEquals(1, stock.owned(dwarfWeed));
	}

	@Test
	public void otherMessagesAreIgnored()
	{
		assertFalse(sack.onMessage("You put the Mystery herb into your herb sack."));
		assertFalse(sack.onMessage("3 x Grimy dwarf weed"));
		assertEquals(5, sack.count(GRIMY));
	}
}
