package com.dropquota;

import java.util.List;
import java.util.Objects;

/** Everything the side panel shows. Never changes, so it is safe to pass between threads. */
class PanelView
{
	static final PanelView LOGGED_OUT = new PanelView(null, null, 0, false, List.of());

	private final String account;
	private final String characterName;
	private final long bankReadAt;
	private final boolean groupStorageUnread;
	private final List<StockStatus> statuses;

	PanelView(String account, String characterName, long bankReadAt, boolean groupStorageUnread,
		List<StockStatus> statuses)
	{
		this.account = account;
		this.characterName = characterName;
		this.bankReadAt = bankReadAt;
		this.groupStorageUnread = groupStorageUnread;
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

	/** Whether group storage has to be opened before every target counts it. */
	boolean isGroupStorageUnread()
	{
		return groupStorageUnread;
	}

	/** Whether any target still needs the bank to be opened before it can be counted. */
	boolean hasUnknown()
	{
		return statuses.stream().anyMatch(status -> status.getState() == StockState.UNKNOWN);
	}

	/** Whether the panel would look the same with this view. */
	boolean sameAs(PanelView other)
	{
		if (!Objects.equals(account, other.account) || !Objects.equals(characterName, other.characterName)
			|| bankReadAt != other.bankReadAt || groupStorageUnread != other.groupStorageUnread
			|| statuses.size() != other.statuses.size())
		{
			return false;
		}
		for (int i = 0; i < statuses.size(); i++)
		{
			if (!statuses.get(i).sameAs(other.statuses.get(i)))
			{
				return false;
			}
		}
		return true;
	}

	List<StockStatus> getStatuses()
	{
		return statuses;
	}
}
