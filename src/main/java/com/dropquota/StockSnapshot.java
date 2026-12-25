package com.dropquota;

import java.util.Map;

/** The last known counts, saved so they survive a restart. */
class StockSnapshot
{
	static final int CURRENT_VERSION = 1;

	private final int schemaVersion;
	private final long bankReadAt;
	// Tracked items only. 0 means none owned, missing means not read yet.
	private final Map<Integer, Integer> bank;
	// The same, for group storage
	private final Map<Integer, Integer> groupStorage;
	private final Map<Integer, Integer> pendingDeposits;

	StockSnapshot(long bankReadAt, Map<Integer, Integer> bank, Map<Integer, Integer> groupStorage,
		Map<Integer, Integer> pendingDeposits)
	{
		this.schemaVersion = CURRENT_VERSION;
		this.bankReadAt = bankReadAt;
		this.bank = bank;
		this.groupStorage = groupStorage;
		this.pendingDeposits = pendingDeposits;
	}

	int getSchemaVersion()
	{
		return schemaVersion;
	}

	long getBankReadAt()
	{
		return bankReadAt;
	}

	Map<Integer, Integer> getBank()
	{
		return bank;
	}

	Map<Integer, Integer> getGroupStorage()
	{
		return groupStorage;
	}

	Map<Integer, Integer> getPendingDeposits()
	{
		return pendingDeposits;
	}
}
