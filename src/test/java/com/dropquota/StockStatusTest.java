package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class StockStatusTest
{
	private static final int MAX_WIDTH = 50;

	private static StockStatus status(long owned, int amount)
	{
		return new StockStatus(new StockTarget("Item", 1, amount), owned, StockState.SHORT);
	}

	private static String bankLabel(long owned, int amount)
	{
		return status(owned, amount).bankLabel(StockStatusTest::width, MAX_WIDTH);
	}

	/** Roughly the widths of RuneLite's small font. */
	private static int width(String text)
	{
		return text.chars().map(c -> c == '.' ? 3 : 6).sum();
	}

	@Test
	public void labelShowsOwnedAndWanted()
	{
		assertEquals("312/500", status(312, 500).label());
		assertEquals("567K/1M", status(567_964, 1_000_000).label());
	}

	@Test
	public void labelNeverLooksFinishedTooEarly()
	{
		assertEquals("999K/1M", status(999_999, 1_000_000).label());
		assertEquals("12,560/12,590", status(12_560, 12_590).label());
	}

	@Test
	public void unreadBankShowsAQuestionMark()
	{
		StockStatus unknown = new StockStatus(new StockTarget("Item", 1, 5_000), 3, StockState.UNKNOWN);
		assertEquals("?/5,000", unknown.label());
		assertEquals("?/5K", unknown.bankLabel(StockStatusTest::width, MAX_WIDTH));
	}

	@Test
	public void bankLabelIsShorter()
	{
		assertEquals("312/500", bankLabel(312, 500));
		assertEquals("999/1K", bankLabel(999, 1_000));
		assertEquals("1.2K/5K", bankLabel(1_234, 5_000));
		assertEquals("99K/100K", bankLabel(99_900, 100_000));
	}

	@Test
	public void bankLabelSaysWhatIsMissingWhenBothNumbersLookTheSame()
	{
		assertEquals("16 more", bankLabel(1_234, 1_250));
		assertEquals("20 more", bankLabel(12_540, 12_560));
	}

	@Test
	public void bankLabelHardlySticksOut()
	{
		int[] amounts = {1, 999, 1_000, 1_099, 9_999, 12_560, 100_000, 200_000, 999_999, 1_999_999, 99_900_000, 999_999_999, Integer.MAX_VALUE};
		for (int amount : amounts)
		{
			for (long owned : new long[]{0, amount / 100, amount / 3, amount / 2, amount * 999L / 1000, amount - 1})
			{
				String label = bankLabel(owned, amount);
				// The widest is a label such as 100K more
				assertTrue(label, width(label) <= MAX_WIDTH + 4);
			}
		}
	}
}
