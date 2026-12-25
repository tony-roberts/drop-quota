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
	private Map<Integer, Integer> runePouch = Map.of();
	private boolean countRunePouch;
	private final HerbSack herbSack = new HerbSack();
	private boolean countHerbSack;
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
	// The inventory and rune pouch at the end of the last tick, or null when there was none
	private Map<Integer, Integer> lastInventory;
	private Map<Integer, Integer> lastRunePouch;
	// The same for the bank, or null when it cannot be compared with what is in there now
	private Map<Integer, Integer> lastBank;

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

	/** The game always knows what is in the pouch, so this is never saved. */
	void setRunePouch(Map<Integer, Integer> counts)
	{
		runePouch = counts;
	}

	HerbSack getHerbSack()
	{
		return herbSack;
	}

	/** Everything in the herb sack went into the bank, or into a deposit box. */
	void emptyHerbSack(boolean intoDepositBox)
	{
		if (intoDepositBox)
		{
			herbSack.getCounts().forEach((herb, count) -> pendingDeposits.merge(herb, count, Integer::sum));
		}
		herbSack.clear();
	}

	/** The whole bank, as seen while it is open. */
	void setBank(Map<Integer, Integer> counts, long readAt)
	{
		if (!wholeBank || !pendingDeposits.isEmpty())
		{
			// The difference would include more than what moved just now
			lastBank = null;
		}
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

	/** Whether the rune pouch is part of the total. */
	void setCountRunePouch(boolean count)
	{
		countRunePouch = count;
	}

	/** Whether the herb sack is part of the total. */
	void setCountHerbSack(boolean count)
	{
		countHerbSack = count;
	}

	/** Whether the last thing the player did was to use an item on a deposit box, which does not open it. */
	void setUsedOnDepositBox(boolean used)
	{
		usedOnDepositBox = used;
	}

	/**
	 * Call once per game tick, after all of that tick's changes. Notices herbs
	 * moving in or out of the herb sack and items going into a deposit box.
	 *
	 * @return whether any count changed
	 */
	boolean onTick(boolean depositBoxOpen)
	{
		boolean sackChanged = herbSack.finishCheck();
		boolean deposited = false;
		if (lastInventory != null)
		{
			Map<Integer, Integer> intoSack = Map.of();
			if (herbSack.isMoving())
			{
				intoSack = herbSack.move(gainedThisTick());
				sackChanged |= !intoSack.isEmpty();
			}
			// Items can still leave the inventory in the tick that the box closes
			if (depositBoxOpen || depositBoxWasOpen || usedOnDepositBox)
			{
				deposited = addDeposits(intoSack);
			}
		}
		if (deposited)
		{
			usedOnDepositBox = false;
		}
		depositBoxWasOpen = depositBoxOpen;
		lastInventory = inventory;
		lastRunePouch = runePouch;
		lastBank = wholeBank ? bank : null;
		return sackChanged || deposited;
	}

	/** How many of each item the inventory and the bank gained together since the last tick. */
	private Map<Integer, Integer> gainedThisTick()
	{
		Map<Integer, Integer> gained = new HashMap<>();
		addDifference(gained, lastInventory, inventory);
		if (lastBank != null)
		{
			addDifference(gained, lastBank, bank);
		}
		return gained;
	}

	private static void addDifference(Map<Integer, Integer> total, Map<Integer, Integer> before, Map<Integer, Integer> after)
	{
		after.forEach((itemId, count) -> total.merge(itemId, count, Integer::sum));
		before.forEach((itemId, count) -> total.merge(itemId, -count, Integer::sum));
	}

	/**
	 * Whatever the player no longer carries went into the deposit box. Items that
	 * only moved into the rune pouch or herb sack are still carried.
	 */
	private boolean addDeposits(Map<Integer, Integer> intoSack)
	{
		Map<Integer, Integer> gained = new HashMap<>(intoSack);
		addDifference(gained, lastInventory, inventory);
		addDifference(gained, lastRunePouch, runePouch);
		gained.values().removeIf(count -> count >= 0);
		gained.forEach((itemId, count) -> pendingDeposits.merge(itemId, -count, Integer::sum));
		return !gained.isEmpty();
	}

	/** Call when the player leaves a world, so that nothing lost in between counts as deposited. */
	void leaveWorld()
	{
		depositBoxWasOpen = false;
		usedOnDepositBox = false;
		herbSack.stopMove();
	}

	/** Counts from an earlier session, which only cover the items that were tracked then. */
	void restore(StockSnapshot snapshot)
	{
		clear();
		bank = copy(snapshot.getBank());
		bankReadAt = snapshot.getBankReadAt();
		groupStorage = copy(snapshot.getGroupStorage());
		pendingDeposits.putAll(copy(snapshot.getPendingDeposits()));
		herbSack.restore(snapshot.getHerbSack() == null ? null : copy(snapshot.getHerbSack()));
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
		return new StockSnapshot(bankReadAt, savedBank, savedGroupStorage, savedDeposits,
			herbSack.isKnown() ? new TreeMap<>(herbSack.getCounts()) : null);
	}

	/** Forget everything, so one character's items never count for another. */
	void clear()
	{
		inventory = Map.of();
		runePouch = Map.of();
		herbSack.restore(null);
		bank = Map.of();
		wholeBank = false;
		bankReadAt = 0;
		groupStorage = Map.of();
		wholeGroupStorage = false;
		pendingDeposits.clear();
		depositBoxWasOpen = false;
		usedOnDepositBox = false;
		lastInventory = null;
		lastRunePouch = null;
		lastBank = null;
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
		own += countRunePouch ? runePouch.getOrDefault(itemId, 0) : 0;
		own += countHerbSack ? herbSack.getCounts().getOrDefault(itemId, 0) : 0;
		return countGroupStorage ? own + groupStorage.getOrDefault(itemId, 0) : own;
	}
}
