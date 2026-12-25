package com.dropquota;

import com.google.inject.Provides;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.ItemLayer;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Player;
import net.runelite.api.ScriptID;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ItemDespawned;
import net.runelite.api.events.ItemSpawned;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.events.WorldViewUnloaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.chatbox.ChatboxInput;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.game.chatbox.ChatboxTextInput;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.Text;

@PluginDescriptor(
	name = "Drop Quota",
	description = "Set stock targets and mark the drops you still need, with a count like 312/500",
	tags = {"ironman", "loot", "stock", "bank", "supplies", "herbs", "ground items", "target"}
)
public class DropQuotaPlugin extends Plugin implements TargetActions
{
	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ItemManager itemManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private ChatboxPanelManager chatboxPanelManager;

	@Inject
	private ItemSearch itemSearch;

	@Inject
	private ConfigManager configManager;

	@Inject
	private AccountStorage storage;

	@Inject
	private LootOverlay lootOverlay;

	@Inject
	private BankOverlay bankOverlay;

	@Inject
	private DropQuotaConfig config;

	// Everything below is only used on the client thread, except the panel and its button
	private final StockTracker stock = new StockTracker();
	private final GroupStorageSession groupSession = new GroupStorageSession();
	private final TargetStore targets = new TargetStore();
	private final GroundItemTracker<WorldPoint, ItemLayer> groundItems = new GroundItemTracker<>();
	private Map<Integer, StockStatus> statuses = Map.of();
	private String account;
	// What the panel was last given, or null for a new panel
	private PanelView lastView;
	private boolean snapshotChanged;
	private boolean depositBoxOpen;
	private boolean depositBoxClosed;
	private boolean groupStorageSaved;
	private ChatboxTextInput amountInput;

	private TargetPanel panel;
	private NavigationButton navigationButton;

	GroundItemTracker<WorldPoint, ItemLayer> getGroundItems()
	{
		return groundItems;
	}

	Map<Integer, StockStatus> getStatuses()
	{
		return statuses;
	}

	@Override
	protected void startUp()
	{
		panel = new TargetPanel(this, itemManager);
		panel.start();
		navigationButton = NavigationButton.builder()
			.tooltip("Drop Quota")
			.icon(ImageUtil.loadImageResource(DropQuotaPlugin.class, "panel_icon.png"))
			.priority(7)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navigationButton);
		overlayManager.add(lootOverlay);
		overlayManager.add(bankOverlay);
		clientThread.invokeLater(() ->
		{
			lastView = null;
			switchAccount(configManager.getRSProfileKey());
		});
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(lootOverlay);
		overlayManager.remove(bankOverlay);
		clientToolbar.removeNavigation(navigationButton);
		panel.stop();
		clientThread.invokeLater(() ->
		{
			switchAccount(null);
			groundItems.clear();
			itemSearch.forgetNames();
			// The box can be closed while the plugin is off, and it would never hear about it
			depositBoxOpen = false;
			depositBoxClosed = false;
			// Queued separately, so that a box which is already waiting to open is closed too
			clientThread.invokeLater(this::closeInput);
		});
	}

	/** Closes the search or amount box, but leaves other plugins' boxes alone. */
	private void closeInput()
	{
		ChatboxInput current = chatboxPanelManager.getCurrentInput();
		if (current != null && (current == itemSearch || current == amountInput))
		{
			chatboxPanelManager.close();
		}
		amountInput = null;
	}

	// ---- Characters and saving ----

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		clientThread.invoke(() -> switchAccount(event.getNewProfile()));
	}

	/** Saves the old character, clears everything, and only then loads the new one. */
	private void switchAccount(String newAccount)
	{
		saveSnapshot();
		stock.clear();
		forgetGroupSession();
		targets.replaceAll(List.of());

		account = newAccount;
		if (account != null)
		{
			targets.replaceAll(storage.loadTargets(account));
			StockSnapshot snapshot = storage.loadSnapshot(account);
			if (snapshot != null)
			{
				stock.restore(snapshot);
			}
			readInventory();
		}
		refresh();
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (stock.onTick(depositBoxOpen))
		{
			snapshotChanged = true;
			refresh();
		}
		// Items can still leave the inventory in the tick that the box closes
		depositBoxOpen &= !depositBoxClosed;
		depositBoxClosed = false;
		followGroupStorage();
		saveSnapshot();
	}

	private void saveSnapshot()
	{
		if (snapshotChanged && account != null)
		{
			storage.saveSnapshot(account, stock.snapshot(targets.getAll()));
		}
		snapshotChanged = false;
	}

	private void targetsChanged()
	{
		storage.saveTargets(account, targets.getAll());
		snapshotChanged = true;
		refresh();
	}

	/** Works out every status again and passes them to the overlay and the panel. */
	private void refresh()
	{
		stock.setCountGroupStorage(config.countGroupStorage());
		List<StockStatus> sorted = TargetEvaluator.evaluateSorted(targets.getAll(), stock);
		statuses = TargetEvaluator.byItemId(sorted);

		PanelView view = PanelView.LOGGED_OUT;
		if (account != null && client.getGameState() != GameState.LOGIN_SCREEN)
		{
			Player player = client.getLocalPlayer();
			String name = player == null ? null : player.getName();
			view = new PanelView(account, name, stock.getBankReadAt(), isGroupStorageUnread(), sorted);
		}
		if (lastView == null || !view.sameAs(lastView))
		{
			// Most changes are to items without a target, and those do not need to redraw the panel
			lastView = view;
			PanelView newView = view;
			SwingUtilities.invokeLater(() -> panel.showView(newView));
		}
	}

	// ---- Counting ----

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (event.getContainerId() == InventoryID.BANK)
		{
			stock.setBank(countItems(event.getItemContainer()), System.currentTimeMillis());
			snapshotChanged = true;
			refresh();
		}
		else if (event.getContainerId() == InventoryID.INV)
		{
			stock.setInventory(countItems(event.getItemContainer()));
			refresh();
		}
		else if (event.getContainerId() == InventoryID.INV_GROUP_TEMP)
		{
			Map<Integer, Integer> contents = countItems(event.getItemContainer());
			// Nothing can also mean that it has not been filled in yet
			if (!contents.isEmpty())
			{
				showGroupStorage(contents);
			}
		}
	}

	@Subscribe
	public void onScriptPostFired(ScriptPostFired event)
	{
		// The game has drawn group storage, so it is filled in by now, even if it is empty
		if (event.getScriptId() == ScriptID.GROUP_IRONMAN_STORAGE_BUILD && isGroupStorageOpen())
		{
			ItemContainer container = client.getItemContainer(InventoryID.INV_GROUP_TEMP);
			if (container != null)
			{
				showGroupStorage(countItems(container));
			}
		}
	}

	private void showGroupStorage(Map<Integer, Integer> contents)
	{
		if (groupSession.show(contents, isGroupStorageOpen()))
		{
			setGroupStorage(contents);
		}
	}

	private void setGroupStorage(Map<Integer, Integer> contents)
	{
		stock.setGroupStorage(contents);
		snapshotChanged = true;
		refresh();
	}

	private void followGroupStorage()
	{
		if (groupSession.isActive())
		{
			Widget message = client.getWidget(InterfaceID.LoadingIconModal.TEXT);
			boolean saving = groupStorageSaved || message != null && !message.isHidden() && isSaveMessage(message);
			Map<Integer, Integer> saved = groupSession.onTick(isGroupStorageOpen(), saving);
			if (saved != null)
			{
				setGroupStorage(saved);
			}
		}
		groupStorageSaved = false;
	}

	private void forgetGroupSession()
	{
		groupSession.reset();
		groupStorageSaved = false;
	}

	private boolean isGroupStorageOpen()
	{
		Widget items = client.getWidget(InterfaceID.SharedBank.ITEMS);
		return items != null && !items.isHidden();
	}

	/** The game uses the same message box for "Loading..." and "Saving...". */
	private static boolean isSaveMessage(Widget message)
	{
		return message.getText() != null && message.getText().toLowerCase().contains("saving");
	}

	/** Whether a group ironman still has to open group storage for some target. */
	private boolean isGroupStorageUnread()
	{
		// 4 to 6 are the kinds of group ironman
		return config.countGroupStorage() && client.getVarbitValue(VarbitID.IRONMAN) >= 4
			&& !targets.getAll().stream().allMatch(stock::isGroupStorageRead);
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (DropQuotaConfig.GROUP.equals(event.getGroup()) && DropQuotaConfig.COUNT_GROUP_STORAGE.equals(event.getKey()))
		{
			clientThread.invokeLater(this::refresh);
		}
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (event.getGroupId() == InterfaceID.BANK_DEPOSITBOX)
		{
			depositBoxOpen = true;
			depositBoxClosed = false;
		}
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event)
	{
		if (event.getGroupId() == InterfaceID.BANK_DEPOSITBOX && event.isUnload())
		{
			depositBoxClosed = true;
		}
		else if (event.getGroupId() == InterfaceID.LOADING_ICON_MODAL)
		{
			// It can come and go between two game ticks
			Widget message = client.getWidget(InterfaceID.LoadingIconModal.TEXT);
			groupStorageSaved |= message != null && isSaveMessage(message);
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGGED_IN)
		{
			readInventory();
			refresh();
		}
		else if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			depositBoxOpen = false;
			forgetGroupSession();
			refresh();
		}
		else if (event.getGameState() == GameState.HOPPING)
		{
			// Anything that was not saved is gone
			forgetGroupSession();
		}
	}

	private void readInventory()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		ItemContainer inventory = client.getItemContainer(InventoryID.INV);
		if (inventory != null)
		{
			stock.setInventory(countItems(inventory));
		}
	}

	private Map<Integer, Integer> countItems(ItemContainer container)
	{
		Item[] items = container.getItems();
		int[] itemIds = new int[items.length];
		int[] quantities = new int[items.length];
		for (int i = 0; i < items.length; i++)
		{
			itemIds[i] = items[i].getId();
			quantities[i] = items[i].getQuantity();
		}
		return StockTracker.tally(itemIds, quantities, itemManager::canonicalize, this::isPlaceholder);
	}

	private boolean isPlaceholder(int itemId)
	{
		return itemManager.getItemComposition(itemId).getPlaceholderTemplateId() != -1;
	}

	// ---- Items on the ground ----

	@Subscribe
	public void onItemSpawned(ItemSpawned event)
	{
		TileItem item = event.getItem();
		if (canTake(item))
		{
			Tile tile = event.getTile();
			groundItems.add(tile.getWorldLocation(), tile.getItemLayer(), itemManager.canonicalize(item.getId()));
		}
	}

	@Subscribe
	public void onItemDespawned(ItemDespawned event)
	{
		TileItem item = event.getItem();
		if (canTake(item))
		{
			groundItems.remove(event.getTile().getWorldLocation(), itemManager.canonicalize(item.getId()));
		}
	}

	@Subscribe
	public void onWorldViewUnloaded(WorldViewUnloaded event)
	{
		// The game does not announce despawns when an area unloads
		groundItems.removeLayers(layer -> layer.getWorldView() == event.getWorldView());
	}

	/** Your own drops, your group's drops and world spawns. */
	private static boolean canTake(TileItem item)
	{
		return item.getOwnership() != TileItem.OWNERSHIP_OTHER;
	}

	// ---- Choosing targets ----

	// Runs after Ground Items, which expects to find the item name at the end of the text
	@Subscribe(priority = -1)
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		if (event.getType() == MenuAction.GROUND_ITEM_THIRD_OPTION.getId())
		{
			addCountToTake(event);
			return;
		}

		if (account == null
			|| event.getActionParam1() != InterfaceID.Bankmain.ITEMS && event.getActionParam1() != InterfaceID.SharedBank.ITEMS
			|| !"Examine".equals(event.getOption()))
		{
			return;
		}

		String menuAccount = account;
		int itemId = itemManager.canonicalize(event.getItemId());
		boolean tracked = targets.get(itemId) != null;
		if (tracked)
		{
			addBankOption(event, "Clear stock target", () -> clearTarget(menuAccount, itemId));
		}
		addBankOption(event, tracked ? "Edit stock target" : "Set stock target", () -> askAmount(menuAccount, itemId));
	}

	private void addCountToTake(MenuEntryAdded event)
	{
		MenuEntry entry = event.getMenuEntry();
		int itemId = itemManager.canonicalize(event.getIdentifier());
		StockStatus status = statuses.get(itemId);
		if (!config.showMenuCount() || status == null || !status.isNeeded()
			|| !"Take".equals(Text.removeTags(entry.getOption())))
		{
			return;
		}

		// Leaves out other players' drops, which are not remembered
		WorldView view = client.getWorldView(entry.getWorldViewId());
		if (view != null)
		{
			WorldPoint tile = WorldPoint.fromScene(view, event.getActionParam0(), event.getActionParam1(), view.getPlane());
			if (groundItems.contains(tile, itemId))
			{
				entry.setTarget(entry.getTarget() + " (" + status.label() + ")");
			}
		}
	}

	private void addBankOption(MenuEntryAdded event, String option, Runnable onClick)
	{
		client.getMenu().createMenuEntry(-1)
			.setParam0(event.getActionParam0())
			.setParam1(event.getActionParam1())
			.setTarget(event.getTarget())
			.setOption(option)
			.setType(MenuAction.RUNELITE)
			.setIdentifier(event.getIdentifier())
			.setItemId(event.getItemId())
			.onClick(entry -> onClick.run());
	}

	private void askAmount(String forAccount, int itemId)
	{
		if (!isActive(forAccount))
		{
			// The plugin was turned off or the character changed
			return;
		}

		int primary = itemManager.canonicalize(itemId);
		String name = itemManager.getItemComposition(primary).getMembersName();
		StockTarget existing = targets.get(primary);
		String question = "How many " + name + " do you want?<br>" + AmountParser.HELP;
		ChatboxTextInput input = chatboxPanelManager.openTextInput(question);
		amountInput = input;
		input.addCharValidator(AmountParser::isAllowed)
			.value(existing == null ? "" : Integer.toString(existing.getTarget()))
			.onChanged(text -> input.prompt(question))
			.onDone(text ->
			{
				String problem = AmountParser.problem(text);
				if (problem != null)
				{
					// Keeps the box open so the number can be corrected
					input.prompt("<col=ff0000>" + problem + "</col><br>" + AmountParser.HELP);
					return false;
				}
				int amount = AmountParser.parse(text);
				edit(forAccount, () ->
				{
					StockTarget current = targets.get(primary);
					targets.put(current != null
						? current.withTarget(amount)
						: new StockTarget(name, primary, Set.of(primary), amount));
				});
				return true;
			})
			.build();
	}

	@Override
	public void addItem(String forAccount)
	{
		// The click left the keyboard with the side panel, so hand it to the game for typing
		client.getCanvas().requestFocusInWindow();
		clientThread.invokeLater(() ->
		{
			if (client.getGameState() != GameState.LOGGED_IN || !isActive(forAccount))
			{
				return;
			}
			itemSearch.open(itemId -> clientThread.invokeLater(() -> askAmount(forAccount, itemId)));
		});
	}

	@Override
	public void changeTarget(String forAccount, int primaryItemId, int amount)
	{
		edit(forAccount, () ->
		{
			StockTarget target = targets.get(primaryItemId);
			if (target != null)
			{
				targets.put(target.withTarget(amount));
			}
		});
	}

	@Override
	public void clearTarget(String forAccount, int primaryItemId)
	{
		edit(forAccount, () -> targets.remove(primaryItemId));
	}

	@Override
	public void restoreTarget(String forAccount, StockTarget target)
	{
		edit(forAccount, () -> targets.put(target));
	}

	@Override
	public void clearAll(String forAccount)
	{
		edit(forAccount, () -> targets.replaceAll(List.of()));
	}

	private boolean isActive(String forAccount)
	{
		return account != null && account.equals(forAccount);
	}

	/** Runs a change on the client thread, but only if the same character is still active. */
	private void edit(String forAccount, Runnable change)
	{
		clientThread.invokeLater(() ->
		{
			if (isActive(forAccount))
			{
				change.run();
				targetsChanged();
			}
		});
	}

	@Provides
	DropQuotaConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(DropQuotaConfig.class);
	}
}
