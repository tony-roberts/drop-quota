package com.dropquota;

import static org.junit.Assert.assertEquals;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class ItemMatcherTest
{
	private final Map<Integer, Integer> ranks = new HashMap<>();
	private final Map<Integer, Object> looks = new HashMap<>();

	private ItemNames.Entry item(int id, String name, int rank, String look)
	{
		ranks.put(id, rank);
		looks.put(id, look);
		return new ItemNames.Entry(id, name, true);
	}

	private List<Integer> ids(String search, int limit, ItemNames.Entry... items)
	{
		return ItemMatcher.choose(List.of(items), search, limit, item -> ranks.get(item.getItemId()), looks::get).stream()
			.map(ItemNames.Entry::getItemId)
			.collect(Collectors.toList());
	}

	@Test
	public void onlyTheRealCoinsAreShown()
	{
		assertEquals(List.of(995), ids("coin", 24,
			item(617, "Coins", 0, "a"), item(995, "Coins", 2, "b"),
			item(6964, "Coins", 0, "c"), item(8890, "Coins", 0, "d")));
	}

	@Test
	public void realCoinsRankAsHighAsExchangeItems()
	{
		assertEquals(2, ItemMatcher.rank(new ItemNames.Entry(ItemID.COINS, "Coins", false), false));
		assertEquals(2, ItemMatcher.rank(new ItemNames.Entry(385, "Shark", true), true));
		assertEquals(1, ItemMatcher.rank(new ItemNames.Entry(1, "Cloak", true), false));
		assertEquals(0, ItemMatcher.rank(new ItemNames.Entry(617, "Coins", false), false));
	}

	@Test
	public void itemsWithoutARealVersionStayUnlessTheyLookTheSame()
	{
		assertEquals(List.of(275, 293), ids("key", 24,
			item(275, "Key", 0, "iron"), item(293, "Key", 0, "gold"), item(298, "Key", 0, "iron")));
	}

	@Test
	public void differentItemsMaySharePictures()
	{
		assertEquals(List.of(1, 2), ids("herb", 24, item(1, "Herb a", 2, "same"), item(2, "Herb b", 2, "same")));
	}

	@Test
	public void closestNamesComeFirstAndSurviveTheLimit()
	{
		assertEquals(List.of(385, 300), ids("shark", 2,
			item(100, "Raw shark", 2, "a"), item(300, "Shark lure", 2, "b"), item(385, "Shark", 2, "c")));
	}

	@Test
	public void exchangeItemsBeatTradeableOnes()
	{
		assertEquals(List.of(2), ids("cloak", 24, item(1, "Cloak", 1, "a"), item(2, "Cloak", 2, "b"), item(3, "Cloak", 0, "c")));
		assertEquals(List.of(1), ids("cloak", 24, item(1, "Cloak", 1, "a"), item(3, "Cloak", 0, "c")));
	}
}
