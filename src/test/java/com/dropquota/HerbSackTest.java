package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.ItemID;
import org.junit.Before;
import org.junit.Test;

public class HerbSackTest
{
	private static final int GRIMY = ItemID.UNIDENTIFIED_DWARF_WEED;
	private static final int RANARR = ItemID.UNIDENTIFIED_RANARR;

	private final StockTracker stock = new StockTracker();
	private final HerbSack sack = stock.getHerbSack();

	/** 100 in the bank, 10 carried and 5 in the sack. */
	@Before
	public void setUp()
	{
		stock.setCountHerbSack(true);
		stock.setBank(Map.of(GRIMY, 100), 1000);
		stock.setInventory(Map.of(GRIMY, 10));
		check("5 x Grimy dwarf weed");
		assertTotals(5, 115);
	}

	private void check(String... lines)
	{
		sack.onMessage("You look in your herb sack and see:");
		for (String line : lines)
		{
			sack.onMessage(line);
		}
		stock.onTick(false);
	}

	private void assertTotals(int inSack, int owned)
	{
		assertEquals(inSack, (int) sack.getCounts().getOrDefault(GRIMY, 0));
		assertEquals(owned, stock.owned(GRIMY));
	}

	@Test
	public void countsOnlyWhenAskedTo()
	{
		stock.setCountHerbSack(false);
		assertEquals(110, stock.owned(GRIMY));
	}

	@Test
	public void pickingUpWithTheSackOpenAddsOne()
	{
		assertTrue(sack.onMessage("You put the Grimy dwarf weed herb into your herb sack."));
		stock.onTick(false);
		assertTotals(6, 116);
	}

	@Test
	public void fillingTheSackKeepsTheTotal()
	{
		sack.expectFill();
		stock.onTick(false);
		stock.setInventory(Map.of());
		assertTrue(stock.onTick(false));
		assertTotals(15, 115);
	}

	@Test
	public void usingHerbsOnTheSackKeepsTheTotal()
	{
		sack.onMessage("You add the Grimy dwarf weed to your sack.");
		stock.setInventory(Map.of(GRIMY, 9));
		stock.onTick(false);
		assertTotals(6, 115);
	}

	@Test
	public void emptyingIntoTheInventoryKeepsTheTotal()
	{
		sack.expectEmpty();
		stock.setInventory(Map.of(GRIMY, 13));
		stock.onTick(false);
		assertTotals(2, 115);
	}

	@Test
	public void emptyingIntoTheBankWhileDepositingKeepsTheTotal()
	{
		sack.expectEmpty();
		stock.setBank(Map.of(GRIMY, 115), 2000);
		stock.setInventory(Map.of());
		stock.onTick(false);
		assertTotals(0, 115);
	}

	@Test
	public void ordinaryBankingLeavesTheSackAlone()
	{
		stock.setBank(Map.of(GRIMY, 110), 2000);
		stock.setInventory(Map.of());
		stock.onTick(false);
		assertTotals(5, 115);
	}

	@Test
	public void bankSeenForTheFirstTimeIsNotFromTheSack()
	{
		StockTracker fresh = new StockTracker();
		fresh.restore(stock.snapshot(List.of()));
		fresh.onTick(false);
		fresh.getHerbSack().expectEmpty();
		fresh.setBank(Map.of(GRIMY, 100), 2000);
		fresh.onTick(false);
		assertEquals(Map.of(GRIMY, 5), fresh.getHerbSack().getCounts());
	}

	@Test
	public void earlierDepositsShowingUpInTheBankAreNotFromTheSack()
	{
		stock.setInventory(Map.of());
		stock.onTick(true);
		sack.expectEmpty();
		stock.setBank(Map.of(GRIMY, 110), 2000);
		stock.onTick(false);
		assertTotals(5, 115);
	}

	@Test
	public void changesInTheOtherDirectionAreIgnored()
	{
		sack.expectFill();
		stock.setInventory(Map.of(GRIMY, 11));
		stock.onTick(false);
		assertTotals(5, 116);

		sack.expectEmpty();
		stock.setInventory(Map.of(GRIMY, 9));
		stock.onTick(false);
		assertTotals(5, 114);
	}

	@Test
	public void cleaningOrDroppingAHerbAfterFillingAFullSackIsNotAFill()
	{
		sack.expectFill();
		sack.onOtherClick(GRIMY);
		stock.setInventory(Map.of(GRIMY, 9));
		stock.onTick(false);
		assertTotals(5, 114);
	}

	@Test
	public void takingAHerbAfterEmptyingNothingIsNotFromTheSack()
	{
		sack.expectEmpty();
		sack.onOtherClick(GRIMY);
		stock.setInventory(Map.of(GRIMY, 11));
		stock.onTick(false);
		assertTotals(5, 116);
	}

	@Test
	public void clickingAHerbBeforeTheFillArrivesDoesNotHideTheFill()
	{
		sack.expectFill();
		sack.onOtherClick(GRIMY);
		stock.setInventory(Map.of());
		stock.onTick(false);
		assertTotals(15, 115);
	}

	@Test
	public void clicksBeforeAFillAreForgotten()
	{
		sack.onOtherClick(GRIMY);
		sack.expectFill();
		stock.setInventory(Map.of(GRIMY, 9));
		stock.onTick(false);
		assertTotals(6, 115);
	}

	@Test
	public void anUnfinishedFillDoesNotCatchLaterChanges()
	{
		sack.expectFill();
		for (int i = 0; i < 3; i++)
		{
			stock.onTick(false);
		}
		stock.setInventory(Map.of());
		stock.onTick(false);
		assertTotals(5, 105);
	}

	@Test
	public void fillingTheSackAtADepositBoxIsNotADeposit()
	{
		stock.onTick(true);
		sack.expectFill();
		stock.setInventory(Map.of());
		stock.onTick(true);
		assertTotals(15, 115);
	}

	@Test
	public void emptyingTheSackIntoADepositBoxKeepsTheTotal()
	{
		stock.emptyHerbSack(true);
		stock.onTick(true);
		assertTotals(0, 115);

		stock.setBank(Map.of(GRIMY, 105), 2000);
		stock.onTick(false);
		assertTotals(0, 115);
	}

	@Test
	public void checkingAtADepositBoxIsNotADeposit()
	{
		stock.onTick(true);
		sack.onMessage("You look in your herb sack and see:");
		sack.onMessage("2 x Grimy dwarf weed");
		stock.onTick(true);
		assertTotals(2, 112);
	}

	@Test
	public void checkingCorrectsTheCount()
	{
		check("12 x Grimy ranarr weed", "30 x Grimy dwarf weed");
		assertEquals(Map.of(RANARR, 12, GRIMY, 30), sack.getCounts());
		assertTrue(sack.onMessage("The herb sack is empty."));
		assertTotals(0, 110);
	}

	@Test
	public void silklinedSackIsUnderstoodToo()
	{
		sack.onMessage("You look in your silklined herb sack and see:");
		sack.onMessage("100 x Grimy dwarf weed");
		stock.onTick(false);
		assertTotals(100, 210);
		sack.onMessage("The silklined herb sack is empty.");
		assertTotals(0, 110);
	}

	@Test
	public void aCheckThatIsNotUnderstoodChangesNothing()
	{
		check("Something else");
		assertTotals(5, 115);
	}

	@Test
	public void otherMessagesAreIgnored()
	{
		assertFalse(sack.onMessage("You put the Mystery herb into your herb sack."));
		assertFalse(sack.onMessage("3 x Grimy dwarf weed"));
		stock.onTick(false);
		assertTotals(5, 115);
	}

	@Test
	public void sackSurvivesARestartButNotAnotherCharacter()
	{
		StockSnapshot saved = stock.snapshot(List.of());
		stock.clear();
		assertFalse(sack.isKnown());
		assertTotals(0, 0);

		stock.restore(saved);
		assertTrue(sack.isKnown());
		assertTotals(5, 5);
	}

	@Test
	public void anUncheckedSackIsSavedAsUnknown()
	{
		stock.clear();
		sack.onMessage("You put the Grimy dwarf weed herb into your herb sack.");
		assertEquals(1, stock.owned(GRIMY));
		assertFalse(sack.isKnown());
		assertEquals(null, stock.snapshot(List.of()).getHerbSack());
	}

	@Test
	public void onlyGrimyHerbsFit()
	{
		assertTrue(HerbSack.holds(GRIMY));
		assertFalse(HerbSack.holds(ItemID.DWARF_WEED));
	}
}
