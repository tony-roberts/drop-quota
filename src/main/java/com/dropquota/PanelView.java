package com.dropquota;

import java.util.List;
import java.util.Objects;

/** Everything the side panel shows. Never changes, so it is safe to pass between threads. */
class PanelView
{
	static final PanelView LOGGED_OUT = new PanelView(null, null, 0, List.of());

	private final String account;
	private final String characterName;
	private final long bankReadAt;
	private final List<StockStatus> statuses;

	PanelView(String account, String characterName, long bankReadAt, List<StockStatus> statuses)
	{
		this.account = account;
		this.characterName = characterName;
		this.bankReadAt = bankReadAt;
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

	/** Whether any target still needs the bank to be opened before it can be counted. */
	boolean hasUnknown()
	{
		return statuses.stream().anyMatch(status -> status.getState() == StockState.UNKNOWN);
	}

	/** Whether the panel would look the same with this view. */
	boolean sameAs(PanelView other)
	{
		if (!Objects.equals(account, other.account) || !Objects.equals(characterName, other.characterName)
			|| bankReadAt != other.bankReadAt || statuses.size() != other.statuses.size())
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
