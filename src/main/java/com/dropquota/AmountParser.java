package com.dropquota;

import java.math.BigDecimal;

/** Reads amounts the way players type them: 500, 1,500, 10k or 1.5m. */
final class AmountParser
{
	private static final BigDecimal MAX = BigDecimal.valueOf(Integer.MAX_VALUE);

	/** Shown while the player types an amount. */
	static final String HELP = String.format("From 1 to %,d. 10k and 1.5m work too.", Integer.MAX_VALUE);

	private AmountParser()
	{
	}

	static boolean isAllowed(int character)
	{
		return "0123456789.,kKmM".indexOf(character) >= 0;
	}

	/** The amount, or 0 if there is a problem with the text. */
	static int parse(String text)
	{
		return problem(text) == null ? read(text).intValueExact() : 0;
	}

	/** What is wrong with the text, in words for the player, or null if it can be used. */
	static String problem(String text)
	{
		if (text.trim().isEmpty())
		{
			return "Type a number";
		}

		BigDecimal amount = read(text);
		if (amount == null)
		{
			return "Use a number like 500 or 10k";
		}
		if (amount.compareTo(BigDecimal.ONE) < 0)
		{
			return "The minimum is 1";
		}
		if (amount.compareTo(MAX) > 0)
		{
			return String.format("The maximum is %,d", Integer.MAX_VALUE);
		}
		if (amount.stripTrailingZeros().scale() > 0)
		{
			return "Use a whole number";
		}
		return null;
	}

	/** The number in the text, however big or small, or null if it is not one. */
	private static BigDecimal read(String text)
	{
		String number = text.trim().toLowerCase().replace(",", "");
		BigDecimal unit = BigDecimal.ONE;
		if (number.endsWith("k"))
		{
			unit = BigDecimal.valueOf(1_000);
		}
		else if (number.endsWith("m"))
		{
			unit = BigDecimal.valueOf(1_000_000);
		}
		if (!unit.equals(BigDecimal.ONE))
		{
			number = number.substring(0, number.length() - 1);
		}
		// Refuses forms such as 1e9
		return number.matches("-?\\d+(\\.\\d+)?") ? new BigDecimal(number).multiply(unit) : null;
	}
}
