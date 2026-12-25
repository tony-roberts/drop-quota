package com.dropquota;

/** Shortens big numbers so they fit on the screen: 567,964 becomes 567K. */
final class ShortNumber
{
	private static final long THOUSAND = 1_000;
	private static final long MILLION = 1_000_000;
	private static final long BILLION = 1_000_000_000;

	private ShortNumber()
	{
	}

	/** Always rounds down, so a count never looks higher than it is. */
	static String format(long number)
	{
		if (number < 10 * THOUSAND)
		{
			return String.format("%,d", number);
		}
		if (number < MILLION)
		{
			return shorten(number, THOUSAND, "K");
		}
		if (number < BILLION)
		{
			return shorten(number, MILLION, "M");
		}
		return shorten(number, BILLION, "B");
	}

	/** Starts shortening at 1,000, for the narrow space under a bank item. */
	static String compact(long number)
	{
		return number >= THOUSAND && number < 10 * THOUSAND ? shorten(number, THOUSAND, "K") : format(number);
	}

	private static String shorten(long number, long unit, String suffix)
	{
		long whole = number / unit;
		long tenth = number % unit * 10 / unit;
		// One decimal is only useful while the number is small
		return whole < 100 && tenth > 0 ? whole + "." + tenth + suffix : whole + suffix;
	}
}
