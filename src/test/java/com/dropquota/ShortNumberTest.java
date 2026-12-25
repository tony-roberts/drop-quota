package com.dropquota;

import static org.junit.Assert.assertEquals;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class ShortNumberTest
{
	private static String label(int owned, int target)
	{
		return status(owned, target).label();
	}

	private static StockStatus status(int owned, int target)
	{
		StockTracker stock = new StockTracker();
		stock.setBank(Map.of(1, owned), 1000);
		return TargetEvaluator.evaluate(new StockTarget("Item", 1, Set.of(1), target, true), stock);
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

	@Test
	public void bankLabelsAreShortenedSooner()
	{
		assertEquals("312/500", status(312, 500).compactLabel());
		assertEquals("999/1K", status(999, 1_000).compactLabel());
		assertEquals("1.2K/5K", status(1_234, 5_000).compactLabel());
		assertEquals("4.9K/5K", status(4_999, 5_000).compactLabel());
		assertEquals("12.5K/25K", status(12_500, 25_000).compactLabel());
	}

	@Test
	public void bankLabelsNeverLookFinishedEarly()
	{
		assertEquals("1,250/1,290", status(1_250, 1_290).compactLabel());
	}
}
