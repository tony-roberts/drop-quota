package com.dropquota;

import static org.junit.Assert.assertEquals;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class ShortNumberTest
{
	private static String label(int owned, int target)
	{
		StockTracker stock = new StockTracker();
		stock.setBank(Map.of(1, owned), 1000);
		return TargetEvaluator.evaluate(new StockTarget("Item", 1, Set.of(1), target, true), stock).label();
	}

	@Test
	public void smallNumbersStayExact()
	{
		assertEquals("0", ShortNumber.format(0));
		assertEquals("9,999", ShortNumber.format(9_999));
		assertEquals("312/500", label(312, 500));
	}

	@Test
	public void bigNumbersAreShortened()
	{
		assertEquals("10K", ShortNumber.format(10_000));
		assertEquals("12.5K", ShortNumber.format(12_500));
		assertEquals("1.2M", ShortNumber.format(1_250_000));
		assertEquals("2.1B", ShortNumber.format(Integer.MAX_VALUE));
		assertEquals("567K/1M", label(567_964, 1_000_000));
	}

	@Test
	public void almostThereNeverLooksFinished()
	{
		assertEquals("999K/1M", label(999_999, 1_000_000));
		assertEquals("12,560/12,590", label(12_560, 12_590));
	}
}
