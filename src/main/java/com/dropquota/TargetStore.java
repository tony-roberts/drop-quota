package com.dropquota;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The targets of the character that is logged in. */
class TargetStore
{
	private final Map<Integer, StockTarget> targets = new LinkedHashMap<>();

	void replaceAll(Collection<StockTarget> newTargets)
	{
		targets.clear();
		newTargets.forEach(this::put);
	}

	void put(StockTarget target)
	{
		targets.put(target.getPrimaryItemId(), target);
	}

	StockTarget get(int primaryItemId)
	{
		return targets.get(primaryItemId);
	}

	StockTarget remove(int primaryItemId)
	{
		return targets.remove(primaryItemId);
	}

	List<StockTarget> getAll()
	{
		return new ArrayList<>(targets.values());
	}
}
