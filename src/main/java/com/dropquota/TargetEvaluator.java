package com.dropquota;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Compares what is owned with what is wanted. */
final class TargetEvaluator
{
	/** By how much of the target is reached. Stocked items always come last. */
	private static final Comparator<StockStatus> MOST_NEEDED_FIRST = Comparator
		.comparing((StockStatus status) -> !status.isNeeded())
		.thenComparingDouble(StockStatus::progress)
		.thenComparing(status -> status.getTarget().getName());

	private TargetEvaluator()
	{
	}

	static StockStatus evaluate(StockTarget target, StockTracker stock)
	{
		long owned = stock.owned(target.getItemId());
		StockState state;
		if (owned >= target.getAmount())
		{
			// Enough is enough, even if the bank has not been read
			state = StockState.STOCKED;
		}
		else
		{
			state = stock.isBankRead(target.getItemId()) ? StockState.SHORT : StockState.UNKNOWN;
		}
		return new StockStatus(target, owned, state);
	}

	/** Every target, most needed first. */
	static List<StockStatus> evaluateAll(Collection<StockTarget> targets, StockTracker stock)
	{
		return targets.stream()
			.map(target -> evaluate(target, stock))
			.sorted(MOST_NEEDED_FIRST)
			.collect(Collectors.toUnmodifiableList());
	}

	/** The items among these that are still needed, most needed first. */
	static List<StockStatus> needed(Collection<Integer> itemIds, Map<Integer, StockStatus> statuses)
	{
		List<StockStatus> needed = new ArrayList<>();
		for (int itemId : itemIds)
		{
			StockStatus status = statuses.get(itemId);
			if (status != null && status.isNeeded())
			{
				needed.add(status);
			}
		}
		needed.sort(MOST_NEEDED_FIRST);
		return needed;
	}
}
