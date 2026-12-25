package com.dropquota;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;
import net.runelite.api.Item;

/**
 * Knows how many of each item the player owns. It never asks the game client
 * for anything, so it can be tested without logging in.
 */
class StockTracker
{
	private Map<Integer, Integer> inventory = Map.of();
	// The whole bank once it has been opened, and only the tracked items before that
	private Map<Integer, Integer> bank = Map.of();
	private boolean wholeBank;
	private long bankReadAt;
	// The same, for group storage
	private Map<Integer, Integer> groupStorage = Map.of();
	private boolean wholeGroupStorage;
	private boolean countGroupStorage;
	// Put into a deposit box since the bank was last read
	private final Map<Integer, Integer> pendingDeposits = new HashMap<>();
	private boolean depositBoxWasOpen;
	// An item was used straight on a deposit box, but has not left the inventory yet
	private boolean usedOnDepositBox;
	// The inventory at the end of the last tick, or null when there was none
	private Map<Integer, Integer> lastInventory;

	/**
	 * Adds up item stacks. The canonical function turns noted ids into the
	 * normal item id, so noted and unnoted stacks are combined. Placeholders are
	 * left out, because the game can list one with a quantity of 1.
	 */
	static Map<Integer, Integer> tally(Item[] items, IntUnaryOperator canonical, IntPredicate isPlaceholder)
	{
		Map<Integer, Integer> counts = new HashMap<>();
		for (Item item : items)
		{
			// Empty slots have id -1
			if (item.getId() >= 0 && item.getQuantity() > 0 && !isPlaceholder.test(item.getId()))
			{
				counts.merge(canonical.applyAsInt(item.getId()), item.getQuantity(), Integer::sum);
			}
		}
		return counts;
	}

	void setInventory(Map<Integer, Integer> counts)
	{
		inventory = counts;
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

	/** Whether the last thing the player did was to use an item on a deposit box, which does not open it. */
	void setUsedOnDepositBox(boolean used)
	{
		usedOnDepositBox = used;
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
		// Items can still leave the inventory in the tick that the box closes
		if (lastInventory != null && (depositBoxOpen || depositBoxWasOpen || usedOnDepositBox))
		{
			for (Map.Entry<Integer, Integer> before : lastInventory.entrySet())
			{
				int gone = before.getValue() - inventory.getOrDefault(before.getKey(), 0);
				if (gone > 0)
				{
					pendingDeposits.merge(before.getKey(), gone, Integer::sum);
					changed = true;
				}
			}
		}
		if (changed)
		{
			usedOnDepositBox = false;
		}
		depositBoxWasOpen = depositBoxOpen;
		lastInventory = inventory;
		return changed;
	}

	/** Call when the player leaves a world, so that nothing lost in between counts as deposited. */
	void leaveWorld()
	{
		depositBoxWasOpen = false;
		usedOnDepositBox = false;
	}

	/** Counts from an earlier session, which only cover the items that were tracked then. */
	void restore(StockSnapshot snapshot)
	{
		clear();
		bank = copy(snapshot.getBank());
		bankReadAt = snapshot.getBankReadAt();
		groupStorage = copy(snapshot.getGroupStorage());
		pendingDeposits.putAll(copy(snapshot.getPendingDeposits()));
	}

	/** Saved data can be damaged or edited by hand, so leave out what cannot be used. */
	private static Map<Integer, Integer> copy(Map<Integer, Integer> saved)
	{
		Map<Integer, Integer> counts = new HashMap<>();
		if (saved != null)
		{
			counts.putAll(saved);
			counts.values().removeIf(Objects::isNull);
		}
		return counts;
	}

	StockSnapshot snapshot(Collection<StockTarget> targets)
	{
		// Sorted, so that unchanged counts always produce the same saved text
		Map<Integer, Integer> savedBank = new TreeMap<>();
		Map<Integer, Integer> savedGroupStorage = new TreeMap<>();
		Map<Integer, Integer> savedDeposits = new TreeMap<>();
		for (StockTarget target : targets)
		{
			int itemId = target.getItemId();
			if (isBankRead(itemId))
			{
				savedBank.put(itemId, bank.getOrDefault(itemId, 0));
			}
			if (isGroupStorageRead(itemId))
			{
				savedGroupStorage.put(itemId, groupStorage.getOrDefault(itemId, 0));
			}
			if (pendingDeposits.containsKey(itemId))
			{
				savedDeposits.put(itemId, pendingDeposits.get(itemId));
			}
		}
		return new StockSnapshot(bankReadAt, savedBank, savedGroupStorage, savedDeposits);
	}

	/** Forget everything, so one character's items never count for another. */
	void clear()
	{
		inventory = Map.of();
		bank = Map.of();
		wholeBank = false;
		bankReadAt = 0;
		groupStorage = Map.of();
		wholeGroupStorage = false;
		pendingDeposits.clear();
		depositBoxWasOpen = false;
		usedOnDepositBox = false;
		lastInventory = null;
	}

	/** Whether the bank count for this item is known, now or from an earlier session. */
	boolean isBankRead(int itemId)
	{
		return wholeBank || bank.containsKey(itemId);
	}

	/** Whether the group storage count for this item is known, now or from an earlier session. */
	boolean isGroupStorageRead(int itemId)
	{
		return wholeGroupStorage || groupStorage.containsKey(itemId);
	}

	/** When the bank was last seen, in epoch milliseconds, or 0 if never. */
	long getBankReadAt()
	{
		return bankReadAt;
	}

	long owned(int itemId)
	{
		long own = (long) inventory.getOrDefault(itemId, 0) + bank.getOrDefault(itemId, 0) + pendingDeposits.getOrDefault(itemId, 0);
		return countGroupStorage ? own + groupStorage.getOrDefault(itemId, 0) : own;
	}
}
