package com.dropquota;

/**
 * What the side panel can ask the plugin to do. Every call names the account
 * it was meant for, so a late click never changes a different character.
 */
interface TargetActions
{
	void addItem(String account);

	void changeTarget(String account, int primaryItemId, int amount);

	void setEnabled(String account, int primaryItemId, boolean enabled);

	void clearTarget(String account, int primaryItemId);

	void restoreTarget(String account, StockTarget target);

	void clearAll(String account);
}
