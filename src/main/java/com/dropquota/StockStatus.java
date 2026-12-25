package com.dropquota;

/** How one target is doing right now. */
class StockStatus
{
	private final StockTarget target;
	private final long owned;
	private final StockState state;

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

	/** The text for the loot, such as 312/500 or 567K/1M. */
	String label()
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

	/** A shorter label for the bank, such as 1.2K/5K instead of 1,234/5,000. */
	String compactLabel()
	{
		String have = ShortNumber.compact(owned);
		String want = ShortNumber.compact(target.getTarget());
		if (state == StockState.UNKNOWN || have.equals(want))
		{
			return label();
		}
		return have + "/" + want;
	}
}
