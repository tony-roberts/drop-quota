package com.dropquota;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.util.List;
import java.util.Set;
import org.junit.Test;

public class PanelViewTest
{
	private final StockTarget coins = new StockTarget("Coins", 995, Set.of(995), 1000);

	private static PanelView view(StockTarget target, long owned, StockState state)
	{
		return new PanelView("account", "Name", 5, false, List.of(new StockStatus(target, owned, state)));
	}

	@Test
	public void onlyVisibleChangesCount()
	{
		PanelView view = view(coins, 10, StockState.SHORT);
		assertTrue(view.sameAs(view(coins, 10, StockState.SHORT)));
		assertFalse(view.sameAs(view(coins, 11, StockState.SHORT)));
		assertFalse(view.sameAs(view(coins.withTarget(50), 10, StockState.SHORT)));
		assertFalse(view.sameAs(PanelView.LOGGED_OUT));
	}

	@Test
	public void unknownCountsAreExplained()
	{
		assertTrue(view(coins, 0, StockState.UNKNOWN).hasUnknown());
		assertFalse(view(coins, 0, StockState.SHORT).hasUnknown());
	}
}
