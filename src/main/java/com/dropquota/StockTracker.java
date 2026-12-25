package com.dropquota;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;

/**
 * Knows how many of each item the player owns. It never touches the game
 * client, so it can be tested without logging in.
 */
class StockTracker
{
	private Map<Integer, Integer> bank = Map.of();
	private Map<Integer, Integer> inventory = Map.of();
	private boolean wholeBank;
	private long bankReadAt;
	private Map<Integer, Integer> groupStorage = Map.of();
	private boolean wholeGroupStorage;
	private boolean countGroupStorage;
	// Put into a deposit box since the bank was last read
	private final Map<Integer, Integer> pendingDeposits = new HashMap<>();
	// The inventory at the end of the last tick, or null when there was none
	private Map<Integer, Integer> lastInventory;

	/**
	 * Adds up item stacks. The canonical function turns noted ids into the
	 * normal item id, so noted and unnoted stacks are combined. Placeholders are
	 * left out, because the game can list one with a quantity of 1.
	 */
	static Map<Integer, Integer> tally(int[] itemIds, int[] quantities, IntUnaryOperator canonical, IntPredicate isPlaceholder)
	{
		Map<Integer, Integer> counts = new HashMap<>();
		for (int i = 0; i < itemIds.length; i++)
		{
			// Empty slots have id -1
			if (itemIds[i] < 0 || quantities[i] <= 0 || isPlaceholder.test(itemIds[i]))
			{
				continue;
			}
			counts.merge(canonical.applyAsInt(itemIds[i]), quantities[i], Integer::sum);
		}
		return counts;
	}

	/** The whole bank, as seen while it is open. */
	void setBank(Map<Integer, Integer> counts, long readAt)
	{
		bank = counts;
		wholeBank = true;
		bankReadAt = readAt;
		// Deposits are part of the bank now, so stop counting them separately
		pendingDeposits.clear();
	}

	/** Everything in group storage, as it was last saved. */
	void setGroupStorage(Map<Integer, Integer> counts)
	{
		groupStorage = counts;
		wholeGroupStorage = true;
	}

	/** Whether group storage is part of the total. */
	void setCountGroupStorage(boolean count)
	{
		countGroupStorage = count;
	}

	/** Saved counts from an earlier session. The bank and group storage only cover tracked items. */
	void restore(StockSnapshot snapshot)
	{
		bank = new HashMap<>(snapshot.getBank());
		wholeBank = false;
		bankReadAt = snapshot.getBankReadAt();
		// Missing in data saved before group storage was counted
		groupStorage = snapshot.getGroupStorage() == null ? Map.of() : new HashMap<>(snapshot.getGroupStorage());
		wholeGroupStorage = false;
		pendingDeposits.clear();
		if (snapshot.getPendingDeposits() != null)
		{
			pendingDeposits.putAll(snapshot.getPendingDeposits());
		}
	}

	StockSnapshot snapshot(Collection<StockTarget> targets)
	{
		// Sorted, so that unchanged counts always produce the same saved text
		Map<Integer, Integer> counts = new TreeMap<>();
		Map<Integer, Integer> group = new TreeMap<>();
		Map<Integer, Integer> deposits = new TreeMap<>();
		for (StockTarget target : targets)
		{
			if (isBankRead(target))
			{
				for (int itemId : target.getItemIds())
				{
					counts.put(itemId, bank.getOrDefault(itemId, 0));
				}
			}
			if (isGroupStorageRead(target))
			{
				for (int itemId : target.getItemIds())
				{
					group.put(itemId, groupStorage.getOrDefault(itemId, 0));
				}
			}
			for (int itemId : target.getItemIds())
			{
				if (pendingDeposits.containsKey(itemId))
				{
					deposits.put(itemId, pendingDeposits.get(itemId));
				}
			}
		}
		return new StockSnapshot(bankReadAt, counts, group, deposits);
	}

	void setInventory(Map<Integer, Integer> counts)
	{
		inventory = counts;
	}

	/** Forget everything, so one character's items never count for another. */
	void clear()
	{
		bank = Map.of();
		inventory = Map.of();
		wholeBank = false;
		bankReadAt = 0;
		groupStorage = Map.of();
		wholeGroupStorage = false;
		pendingDeposits.clear();
		lastInventory = null;
	}

	/**
	 * Call once per game tick, after all of that tick's changes. Notices items
	 * going into a deposit box.
	 *
	 * @return whether any count changed
	 */
	boolean onTick(boolean depositBoxOpen)
	{
		boolean changed = false;
		if (lastInventory != null && depositBoxOpen)
		{
			for (Map.Entry<Integer, Integer> before : lastInventory.entrySet())
			{
				int itemId = before.getKey();
				int gone = before.getValue() - inventory.getOrDefault(itemId, 0);
				if (gone > 0)
				{
					pendingDeposits.merge(itemId, gone, Integer::sum);
					changed = true;
				}
			}
		}
		lastInventory = inventory;
		return changed;
	}

	/** Whether the bank count for this target is known, now or from an earlier session. */
	boolean isBankRead(StockTarget target)
	{
		return wholeBank || bank.keySet().containsAll(target.getItemIds());
	}

	/** Whether the group storage count for this target is known, now or from an earlier session. */
	boolean isGroupStorageRead(StockTarget target)
	{
		return wholeGroupStorage || groupStorage.keySet().containsAll(target.getItemIds());
	}

	/** When the bank was last seen, in epoch milliseconds, or 0 if never. */
	long getBankReadAt()
	{
		return bankReadAt;
	}

	long owned(StockTarget target)
	{
		long own = count(bank, target) + count(inventory, target) + count(pendingDeposits, target);
		return countGroupStorage ? own + count(groupStorage, target) : own;
	}

	private static long count(Map<Integer, Integer> source, StockTarget target)
	{
		long total = 0;
		for (int itemId : target.getItemIds())
		{
			total += source.getOrDefault(itemId, 0);
		}
		return total;
	}
}
