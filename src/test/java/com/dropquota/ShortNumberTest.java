package com.dropquota;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class ShortNumberTest
{
	@Test
	public void smallNumbersStayExact()
	{
		assertEquals("0", ShortNumber.format(0));
		assertEquals("9,999", ShortNumber.format(9_999));
	}

	@Test
	public void bigNumbersAreRoundedDown()
	{
		assertEquals("10K", ShortNumber.format(10_000));
		assertEquals("12.5K", ShortNumber.format(12_599));
		assertEquals("999K", ShortNumber.format(999_999));
		assertEquals("1.2M", ShortNumber.format(1_250_000));
		assertEquals("2.1B", ShortNumber.format(Integer.MAX_VALUE));
	}

	@Test
	public void compactStartsAtAThousand()
	{
		assertEquals("999", ShortNumber.compact(999));
		assertEquals("1.2K", ShortNumber.compact(1_234));
	}

	@Test
	public void wholeHasNoDecimal()
	{
		assertEquals("999", ShortNumber.whole(999));
		assertEquals("99K", ShortNumber.whole(99_900));
		assertEquals("1M", ShortNumber.whole(1_999_999));
	}
}
