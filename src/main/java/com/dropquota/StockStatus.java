package com.dropquota;

import java.util.List;
import java.util.function.ToIntFunction;

/** How one target is doing right now. */
class StockStatus
{
	private final StockTarget target;
	private final long owned;
	private final StockState state;
	// Worked out when first drawn, because overlays ask for them on every frame
	private String label;
	private String bankLabel;

	StockStatus(StockTarget target, long owned, StockState state)
	{
		this.target = target;
		this.owned = owned;
		this.state = state;
	}

	StockTarget getTarget()
	{
		return target;
	}

	long getOwned()
	{
		return owned;
	}

	StockState getState()
	{
		return state;
	}

	boolean isNeeded()
	{
		return target.isEnabled() && state != StockState.STOCKED;
	}

	/** 0 means none owned, 1 means the target is reached. */
	double progress()
	{
		return (double) owned / target.getTarget();
	}

	boolean sameAs(StockStatus other)
	{
		// Targets never change; editing one makes a new object
		return target == other.target && owned == other.owned && state == other.state;
	}

	/** The text for the loot, such as 312/500 or 567K/1M. Only for the client thread. */
	String label()
	{
		if (label == null)
		{
			label = makeLabel();
		}
		return label;
	}

	private String makeLabel()
	{
		String want = ShortNumber.format(target.getTarget());
		if (state == StockState.UNKNOWN)
		{
			return "?/" + want;
		}

		String have = ShortNumber.format(owned);
		if (have.equals(want) && owned != target.getTarget())
		{
			// Avoid a confusing 12.5K/12.5K when the two are only just different
			return String.format("%,d/%,d", owned, target.getTarget());
		}
		return have + "/" + want;
	}

	/**
	 * A label narrow enough for a bank slot, such as 1.2K/5K. When both numbers
	 * would not fit or would look the same, it says how many are missing: 16 more.
	 * Only for the client thread, and always with the same width.
	 */
	String bankLabel(ToIntFunction<String> widthOf, int maxWidth)
	{
		if (bankLabel == null)
		{
			bankLabel = makeBankLabel(widthOf, maxWidth);
		}
		return bankLabel;
	}

	private String makeBankLabel(ToIntFunction<String> widthOf, int maxWidth)
	{
		String want = ShortNumber.compact(target.getTarget());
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

		long missing = target.getTarget() - owned;
		String more = ShortNumber.compact(missing) + " more";
		return widthOf.applyAsInt(more) <= maxWidth ? more : ShortNumber.whole(missing) + " more";
	}
}
