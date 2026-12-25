package com.dropquota;

import static org.junit.Assert.assertEquals;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class ItemMatcherTest
{
	private static ItemMatcher.Candidate item(int id, String name, int rank, String look)
	{
		return new ItemMatcher.Candidate(id, name, rank, () -> look);
	}

	private static String ids(String search, int limit, ItemMatcher.Candidate... items)
	{
		List<Integer> ids = new ArrayList<>();
		for (ItemMatcher.Candidate chosen : ItemMatcher.choose(List.of(items), search, limit))
		{
			ids.add(chosen.getItemId());
		}
		return ids.toString();
	}

	@Test
	public void onlyTheRealCoinsAreShown()
	{
		assertEquals("[995]", ids("coin", 24,
			item(617, "Coins", 0, "a"), item(995, "Coins", 2, "b"),
			item(6964, "Coins", 0, "c"), item(8890, "Coins", 0, "d")));
	}

	@Test
	public void itemsWithoutARealVersionStayUnlessTheyLookTheSame()
	{
		assertEquals("[275, 293]", ids("key", 24,
			item(275, "Key", 0, "iron"), item(293, "Key", 0, "gold"), item(298, "Key", 0, "iron")));
	}

	@Test
	public void differentItemsMaySharePictures()
	{
		assertEquals("[1, 2]", ids("herb", 24, item(1, "Herb a", 2, "same"), item(2, "Herb b", 2, "same")));
	}

	@Test
	public void closestNamesComeFirstAndSurviveTheLimit()
	{
		assertEquals("[385, 300]", ids("Shark", 2,
			item(100, "Raw shark", 2, "a"), item(300, "Shark lure", 2, "b"), item(385, "Shark", 2, "c")));
	}

	@Test
	public void exchangeItemsBeatTradeableOnes()
	{
		assertEquals("[2]", ids("cloak", 24, item(1, "Cloak", 1, "a"), item(2, "Cloak", 2, "b"), item(3, "Cloak", 0, "c")));
		assertEquals("[1]", ids("cloak", 24, item(1, "Cloak", 1, "a"), item(3, "Cloak", 0, "c")));
	}
}
