package com.dropquota;

import java.util.List;
import java.util.function.ToIntFunction;
import lombok.Value;

/** How one target is doing right now. */
@Value
class StockStatus
{
	StockTarget target;
	long owned;
	StockState state;

	boolean isNeeded()
	{
		return state != StockState.STOCKED;
	}

	/** 0 means none owned, 1 means the target is reached. */
	double progress()
	{
		return (double) owned / target.getAmount();
	}

	/** The text for the loot, such as 312/500 or 567K/1M. */
	String label()
	{
		String want = ShortNumber.format(target.getAmount());
		if (state == StockState.UNKNOWN)
		{
			return "?/" + want;
		}

		String have = ShortNumber.format(owned);
		if (have.equals(want) && owned != target.getAmount())
		{
			// Avoid a confusing 12.5K/12.5K when the two are only just different
			return String.format("%,d/%,d", owned, target.getAmount());
		}
		return have + "/" + want;
	}

	/**
	 * A label narrow enough for a bank slot, such as 1.2K/5K. When both numbers
	 * would not fit or would look the same, it says how many are missing: 16 more.
	 */
	String bankLabel(ToIntFunction<String> widthOf, int maxWidth)
	{
		String want = ShortNumber.compact(target.getAmount());
		if (state == StockState.UNKNOWN)
		{
			return "?/" + want;
		}

		String have = ShortNumber.compact(owned);
		if (!have.equals(want))
		{
			for (String number : List.of(have, ShortNumber.whole(owned)))
			{
				String both = number + "/" + want;
				if (widthOf.applyAsInt(both) <= maxWidth)
				{
					return both;
				}
			}
		}

		long missing = target.getAmount() - owned;
		String more = ShortNumber.compact(missing) + " more";
		return widthOf.applyAsInt(more) <= maxWidth ? more : ShortNumber.whole(missing) + " more";
	}
}
