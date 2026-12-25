package com.dropquota;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Pure logic: compares what is owned with what is wanted. */
final class TargetEvaluator
{
	private TargetEvaluator()
	{
	}

	static StockStatus evaluate(StockTarget target, StockTracker stock)
	{
		long owned = stock.owned(target);
		StockState state;
		if (owned >= target.getTarget())
		{
			// Enough is enough, even if the bank has not been read
			state = StockState.STOCKED;
		}
		else
		{
			state = stock.isBankRead(target) ? StockState.SHORT : StockState.UNKNOWN;
		}
		return new StockStatus(target, owned, state);
	}

	/** Shortest first, then stocked targets, then paused ones. */
	static final Comparator<StockStatus> SHORTEST_FIRST = Comparator
		.comparing((StockStatus status) -> !status.getTarget().isEnabled())
		.thenComparing(status -> status.getState() == StockState.STOCKED)
		.thenComparingDouble(StockStatus::progress)
		.thenComparing(status -> status.getTarget().getName());

	static List<StockStatus> evaluateSorted(Collection<StockTarget> targets, StockTracker stock)
	{
		return targets.stream()
			.map(target -> evaluate(target, stock))
			.sorted(SHORTEST_FIRST)
			.collect(Collectors.toUnmodifiableList());
	}

	/** Looks up every tracked item id, so a drop can be checked quickly. */
	static Map<Integer, StockStatus> byItemId(Collection<StockStatus> all)
	{
		Map<Integer, StockStatus> statuses = new HashMap<>();
		for (StockStatus status : all)
		{
			for (int itemId : status.getTarget().getItemIds())
			{
				statuses.put(itemId, status);
			}
		}
		return statuses;
	}

	/** The needed item furthest below its target, or null if nothing here is needed. */
	static StockStatus mostNeeded(Collection<Integer> itemIds, Map<Integer, StockStatus> statuses)
	{
		StockStatus result = null;
		for (int itemId : itemIds)
		{
			StockStatus status = statuses.get(itemId);
			if (status != null && status.isNeeded() && (result == null || status.progress() < result.progress()))
			{
				result = status;
			}
		}
		return result;
	}
}
