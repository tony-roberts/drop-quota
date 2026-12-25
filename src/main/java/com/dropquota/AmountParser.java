package com.dropquota;

import java.math.BigDecimal;

/** Reads amounts the way players type them: 500, 1,500, 10k or 1.5m. */
final class AmountParser
{
	private static final BigDecimal MAX = BigDecimal.valueOf(Integer.MAX_VALUE);

	private AmountParser()
	{
	}

	static boolean isAllowed(int character)
	{
		return "0123456789.,kKmM".indexOf(character) >= 0;
	}

	/** The amount, or 0 if the text is not a whole number from 1 to 2,147,483,647. */
	static int parse(String text)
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

		// Limits the length and refuses forms such as 1e9
		if (!number.matches("\\d{1,10}(\\.\\d{1,6})?"))
		{
			return 0;
		}

		BigDecimal amount = new BigDecimal(number).multiply(unit);
		if (amount.signum() <= 0 || amount.compareTo(MAX) > 0 || amount.stripTrailingZeros().scale() > 0)
		{
			return 0;
		}
		return amount.intValueExact();
	}
}
