package com.dropquota;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import org.junit.Test;

public class AmountParserTest
{
	@Test
	public void readsTheWaysPlayersTypeNumbers()
	{
		assertEquals(500, AmountParser.parse("500"));
		assertEquals(1500, AmountParser.parse(" 1,500 "));
		assertEquals(10_000, AmountParser.parse("10k"));
		assertEquals(1_500_000, AmountParser.parse("1.5M"));
		assertEquals(Integer.MAX_VALUE, AmountParser.parse("2147483647"));
	}

	@Test
	public void refusesAnythingElse()
	{
		for (String text : new String[]{"", "0", "k", "1.5", "0.0001k", "2147483648", "3000m", "1e9", "-5", "5kk", "1.2.3", "."})
		{
			assertEquals(0, AmountParser.parse(text));
		}
	}

	@Test
	public void saysWhatIsWrong()
	{
		assertNull(AmountParser.problem("500"));
		assertEquals("Type a number", AmountParser.problem(" "));
		assertEquals("The minimum is 1", AmountParser.problem("0"));
		assertEquals("The minimum is 1", AmountParser.problem("-5"));
		assertEquals("The maximum is 2,147,483,647", AmountParser.problem("2147483648"));
		assertEquals("The maximum is 2,147,483,647", AmountParser.problem("99999999999999999999m"));
		assertEquals("Use a whole number", AmountParser.problem("1.5"));
		assertEquals("Use a number like 500 or 10k", AmountParser.problem("5kk"));
	}
}
