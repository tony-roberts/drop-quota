package com.dropquota;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;

/** Saves and loads each character's targets and last known counts. */
@Slf4j
class AccountStorage
{
	static final String GROUP = "dropquota";
	private static final String TARGETS = "targets";
	private static final String SNAPSHOT = "snapshot";

	private final ConfigManager configManager;
	private final Gson gson;

	@Inject
	AccountStorage(ConfigManager configManager, Gson gson)
	{
		this.configManager = configManager;
		this.gson = gson;
	}

	List<StockTarget> loadTargets(String account)
	{
		List<StockTarget> valid = new ArrayList<>();
		StockTarget[] saved = read(account, TARGETS, StockTarget[].class);
		if (saved != null)
		{
			for (StockTarget target : saved)
			{
				if (target != null && target.isValid())
				{
					valid.add(target.withPrimaryOnly());
				}
			}
		}
		return valid;
	}

	void saveTargets(String account, List<StockTarget> targets)
	{
		write(account, TARGETS, targets);
	}

	/** The saved counts, or null if there are none that can be used. */
	StockSnapshot loadSnapshot(String account)
	{
		StockSnapshot saved = read(account, SNAPSHOT, StockSnapshot.class);
		boolean usable = saved != null && saved.getBank() != null
			&& saved.getSchemaVersion() == StockSnapshot.CURRENT_VERSION;
		return usable ? saved : null;
	}

	void saveSnapshot(String account, StockSnapshot snapshot)
	{
		write(account, SNAPSHOT, snapshot);
	}

	private <T> T read(String account, String key, Class<T> type)
	{
		String json = configManager.getConfiguration(GROUP, account, key);
		if (json == null)
		{
			return null;
		}

		try
		{
			return gson.fromJson(json, type);
		}
		catch (JsonParseException e)
		{
			log.warn("Could not read the saved {}", key, e);
			return null;
		}
	}

	private void write(String account, String key, Object value)
	{
		String json = gson.toJson(value);
		if (!json.equals(configManager.getConfiguration(GROUP, account, key)))
		{
			configManager.setConfiguration(GROUP, account, key, json);
		}
	}
}
