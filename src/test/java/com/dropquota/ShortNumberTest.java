package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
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

	/** Roughly the widths of RuneLite's small font. */
	private static String bankLabel(int owned, int target)
	{
		return status(owned, target).bankLabel(ShortNumberTest::width, 50);
	}

	private static int width(String text)
	{
		return text.chars().map(c -> c == '.' ? 3 : 6).sum();
	}

	@Test
	public void bankLabelsAreShortenedSooner()
	{
		assertEquals("312/500", bankLabel(312, 500));
		assertEquals("999/1K", bankLabel(999, 1_000));
		assertEquals("1.2K/5K", bankLabel(1_234, 5_000));
		assertEquals("4.9K/5K", bankLabel(4_999, 5_000));
	}

	@Test
	public void bankLabelsDropTheDecimalWhenThereIsNoRoom()
	{
		assertEquals("99K/100K", bankLabel(99_900, 100_000));
	}

	@Test
	public void bankLabelsSayWhatIsMissingWhenBothNumbersLookTheSame()
	{
		assertEquals("16 more", bankLabel(1_234, 1_250));
		assertEquals("20 more", bankLabel(12_540, 12_560));
		assertEquals("49 more", bankLabel(1_050, 1_099));
	}

	@Test
	public void bankLabelsAlwaysFit()
	{
		int[] targets = {1, 9, 999, 1_000, 1_099, 9_999, 12_560, 99_999, 100_000, 999_999, 1_999_999, 99_900_000, 999_999_999, Integer.MAX_VALUE};
		for (int target : targets)
		{
			for (int owned : new int[]{0, target / 100, target / 3, target / 2, (int) (target * 0.999), target - 1})
			{
				String label = bankLabel(owned, target);
				assertTrue(label, width(label) <= 54);
			}
		}
	}
}
