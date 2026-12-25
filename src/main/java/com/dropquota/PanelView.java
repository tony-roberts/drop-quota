package com.dropquota;

import java.util.List;

/** Everything the side panel shows. Never changes, so it is safe to pass between threads. */
class PanelView
{
	static final PanelView LOGGED_OUT = new PanelView(null, null, 0, false, List.of());

	private final String account;
	private final String characterName;
	private final long bankReadAt;
	private final boolean sackUnchecked;
	private final List<StockStatus> statuses;

	PanelView(String account, String characterName, long bankReadAt, boolean sackUnchecked,
		List<StockStatus> statuses)
	{
		this.account = account;
		this.characterName = characterName;
		this.bankReadAt = bankReadAt;
		this.sackUnchecked = sackUnchecked;
		this.statuses = statuses;
	}

	/** Identifies the character, or null when nobody is logged in. */
	String getAccount()
	{
		return account;
	}

	String getCharacterName()
	{
		return characterName;
	}

	long getBankReadAt()
	{
		return bankReadAt;
	}

	/** Whether the player carries a herb sack whose contents were never seen. */
	boolean isSackUnchecked()
	{
		return sackUnchecked;
	}

	List<StockStatus> getStatuses()
	{
		return statuses;
	}
}
