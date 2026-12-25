package com.dropquota;

import java.util.Set;

/**
 * One stock goal. itemIds holds every form that counts towards it, for
 * example both grimy and clean dwarf weed. Saved as JSON, so renaming a
 * field would lose saved targets.
 */
class StockTarget
{
	private final String name;
	private final int primaryItemId;
	private final Set<Integer> itemIds;
	private final int target;
	private final boolean enabled;

	StockTarget(String name, int primaryItemId, Set<Integer> itemIds, int target, boolean enabled)
	{
		this.name = name;
		this.primaryItemId = primaryItemId;
		this.itemIds = itemIds;
		this.target = target;
		this.enabled = enabled;
	}

	String getName()
	{
		return name;
	}

	int getPrimaryItemId()
	{
		return primaryItemId;
	}

	Set<Integer> getItemIds()
	{
		return itemIds;
	}

	int getTarget()
	{
		return target;
	}

	boolean isEnabled()
	{
		return enabled;
	}

	StockTarget withTarget(int newTarget)
	{
		return new StockTarget(name, primaryItemId, itemIds, newTarget, enabled);
	}

	StockTarget withEnabled(boolean newEnabled)
	{
		return new StockTarget(name, primaryItemId, itemIds, target, newEnabled);
	}

	/** Saved data can be damaged or edited by hand, so check it before use. */
	boolean isValid()
	{
		return name != null && itemIds != null && !itemIds.isEmpty() && !itemIds.contains(null) && target > 0;
	}
}
