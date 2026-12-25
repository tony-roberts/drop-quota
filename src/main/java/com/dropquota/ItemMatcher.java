package com.dropquota;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Pure logic: chooses which items the search shows. The game has several
 * hidden copies of many items, such as a fake "Coins" and a minigame "Shark",
 * and a target on one of those would never count anything.
 */
final class ItemMatcher
{
	static class Candidate
	{
		private final int itemId;
		private final String name;
		private final int rank;
		private final Supplier<Object> look;

		/**
		 * @param rank how likely this is to be the normal item and not a special copy, higher is better
		 * @param look equal for items with the same picture; only worked out when needed
		 */
		Candidate(int itemId, String name, int rank, Supplier<Object> look)
		{
			this.itemId = itemId;
			this.name = name;
			this.rank = rank;
			this.look = look;
		}

		int getItemId()
		{
			return itemId;
		}

		private String key()
		{
			return name.toLowerCase();
		}
	}

	private ItemMatcher()
	{
	}

	/** Matching items, best match first, without copies of the same item. */
	static List<Candidate> choose(Collection<Candidate> matches, String search, int limit)
	{
		String wanted = search.toLowerCase();
		Map<String, Integer> bestRank = new HashMap<>();
		for (Candidate candidate : matches)
		{
			bestRank.merge(candidate.key(), candidate.rank, Math::max);
		}

		List<Candidate> sorted = new ArrayList<>(matches);
		sorted.sort(Comparator
			.comparing((Candidate candidate) -> !candidate.key().equals(wanted))
			.thenComparing(candidate -> !candidate.key().startsWith(wanted))
			.thenComparingInt(Candidate::getItemId));

		List<Candidate> chosen = new ArrayList<>();
		Set<Object> seen = new HashSet<>();
		for (Candidate candidate : sorted)
		{
			if (chosen.size() >= limit)
			{
				break;
			}
			if (candidate.rank < bestRank.get(candidate.key()))
			{
				continue;
			}
			// Same name and same picture: nobody could tell these apart
			if (seen.add(List.of(candidate.key(), candidate.look.get())))
			{
				chosen.add(candidate);
			}
		}
		return chosen;
	}
}
