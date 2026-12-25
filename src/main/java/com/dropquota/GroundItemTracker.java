package com.dropquota;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Remembers which items are lying on which tiles.
 *
 * @param <K> identifies a tile
 * @param <L> what the overlay needs to draw on that tile
 */
class GroundItemTracker<K, L>
{
	static class Pile<L>
	{
		private L layer;
		// Item id to number of separate stacks. The size of a stack does not matter here.
		private final Map<Integer, Integer> stacks = new HashMap<>();

		L getLayer()
		{
			return layer;
		}

		Collection<Integer> getItemIds()
		{
			return stacks.keySet();
		}
	}

	private final Map<K, Pile<L>> piles = new HashMap<>();

	void add(K tile, L layer, int itemId)
	{
		Pile<L> pile = piles.computeIfAbsent(tile, k -> new Pile<>());
		pile.layer = layer;
		pile.stacks.merge(itemId, 1, Integer::sum);
	}

	void remove(K tile, int itemId)
	{
		Pile<L> pile = piles.get(tile);
		if (pile == null)
		{
			return;
		}

		pile.stacks.computeIfPresent(itemId, (id, count) -> count > 1 ? count - 1 : null);
		if (pile.stacks.isEmpty())
		{
			piles.remove(tile);
		}
	}

	boolean contains(K tile, int itemId)
	{
		Pile<L> pile = piles.get(tile);
		return pile != null && pile.stacks.containsKey(itemId);
	}

	void removeLayers(Predicate<L> filter)
	{
		piles.values().removeIf(pile -> filter.test(pile.layer));
	}

	void clear()
	{
		piles.clear();
	}

	Collection<Pile<L>> getPiles()
	{
		return piles.values();
	}
}
