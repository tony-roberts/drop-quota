package com.dropquota;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;
import net.runelite.api.gameval.ItemID;

/**
 * Chooses which items the search shows. The game has several hidden copies of
 * many items, such as a fake "Coins" and a minigame "Shark", and a target on
 * one of those would never count anything.
 */
final class ItemMatcher
{
	private ItemMatcher()
	{
	}

	/** How likely this is to be the normal item and not a special copy, higher is better. */
	static int rank(ItemNames.Entry item, boolean onExchange)
	{
		// Coins cannot be sold on the Grand Exchange, so name the real ones here
		if (onExchange || item.getItemId() == ItemID.COINS)
		{
			return 2;
		}
		return item.isTradeable() ? 1 : 0;
	}

	/**
	 * Closest names first, without copies of the same item.
	 *
	 * @param search in lower case
	 * @param look gives something that is equal for items with the same picture
	 */
	static List<ItemNames.Entry> choose(Collection<ItemNames.Entry> matches, String search, int limit,
		ToIntFunction<ItemNames.Entry> rank, IntFunction<Object> look)
	{
		Map<String, Integer> bestRank = new HashMap<>();
		for (ItemNames.Entry item : matches)
		{
			bestRank.merge(item.getLowerCaseName(), rank.applyAsInt(item), Math::max);
		}

		List<ItemNames.Entry> sorted = new ArrayList<>(matches);
		sorted.sort(Comparator
			.comparing((ItemNames.Entry item) -> !item.getLowerCaseName().equals(search))
			.thenComparing(item -> !item.getLowerCaseName().startsWith(search))
			.thenComparingInt(ItemNames.Entry::getItemId));

		List<ItemNames.Entry> chosen = new ArrayList<>();
		Set<Object> seen = new HashSet<>();
		for (ItemNames.Entry item : sorted)
		{
			if (chosen.size() >= limit)
			{
				break;
			}
			// Same name and same picture: nobody could tell these apart
			if (rank.applyAsInt(item) == bestRank.get(item.getLowerCaseName())
				&& seen.add(List.of(item.getLowerCaseName(), look.apply(item.getItemId()))))
			{
				chosen.add(item);
			}
		}
		return chosen;
	}
}
