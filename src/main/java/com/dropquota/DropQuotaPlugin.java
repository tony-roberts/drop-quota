package com.dropquota;

import com.google.inject.Provides;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.AccessLevel;
import lombok.Getter;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.GameState;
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
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ItemDespawned;
import net.runelite.api.events.ItemSpawned;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WorldViewUnloaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetUtil;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.game.ItemManager;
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
	// The varbit is 4, 5 or 6 for the different kinds of group ironman
	private static final int GROUP_IRONMAN = 4;
	private static final Set<Integer> HERB_SACKS = Set.of(
		ItemID.SLAYER_HERB_SACK,
		ItemID.SLAYER_HERB_SACK_OPEN,
		ItemID.SLAYER_HERB_SACK_SILK,
		ItemID.SLAYER_HERB_SACK_SILK_OPEN
	);
	// The settings that change how much the player owns
	private static final Set<String> COUNT_SETTINGS = Set.of(
		DropQuotaConfig.COUNT_GROUP_STORAGE,
		DropQuotaConfig.COUNT_RUNE_POUCH,
		DropQuotaConfig.COUNT_HERB_SACK
	);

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
	private ConfigManager configManager;

	@Inject
	private AccountStorage storage;

	@Inject
	private ChatboxPrompts prompts;

	@Inject
	private LootOverlay lootOverlay;

	@Inject
	private BankOverlay bankOverlay;

	@Inject
	private DropQuotaConfig config;

	// Everything below is only used on the client thread, except the panel and its button
	private final StockTracker stock = new StockTracker();
	private final GroupStorageSession groupSession = new GroupStorageSession();
	// Item id to target, in the order they were added
	private final Map<Integer, StockTarget> targets = new LinkedHashMap<>();
	@Getter(AccessLevel.PACKAGE)
	private final GroundItemTracker<WorldPoint, ItemLayer> groundItems = new GroundItemTracker<>();
	// Item id to how its target is doing
	@Getter(AccessLevel.PACKAGE)
	private Map<Integer, StockStatus> statuses = Map.of();
	private boolean refreshNeeded;
	// The RuneScape profile of the active character, or null when there is none
	private String account;

	private TargetPanel panel;
	private NavigationButton navigationButton;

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
		clientThread.invokeLater(() -> switchAccount(configManager.getRSProfileKey()));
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
			// Queued separately, so that a prompt which is already waiting to open is closed too
			clientThread.invokeLater(prompts::close);
		});
	}

	// ---- Characters ----

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		clientThread.invoke(() -> switchAccount(event.getNewProfile()));
	}

	/** Forgets everything about the old character before loading the new one. */
	private void switchAccount(String newAccount)
	{
		stock.clear();
		groupSession.reset();
		targets.clear();

		account = newAccount;
		if (account != null)
		{
			storage.loadTargets(account).forEach(target -> targets.put(target.getItemId(), target));
			StockSnapshot snapshot = storage.loadSnapshot(account);
			if (snapshot != null)
			{
				stock.restore(snapshot);
			}
			readInventory();
			readRunePouch();
		}
		refresh();
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		switch (event.getGameState())
		{
			case LOGGED_IN:
				readInventory();
				readRunePouch();
				refresh();
				break;
			case HOPPING:
			case LOGIN_SCREEN:
				stock.leaveWorld();
				// Anything that was not saved is gone
				groupSession.reset();
				refresh();
				break;
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (DropQuotaConfig.GROUP.equals(event.getGroup()) && COUNT_SETTINGS.contains(event.getKey()))
		{
			clientThread.invokeLater(this::refresh);
		}
	}

	private void targetsChanged()
	{
		storage.saveTargets(account, targets.values());
		countsChanged();
		refresh();
	}

	/** Call when the bank, group storage, herb sack or deposits were counted. The rest can always be read again. */
	private void countsChanged()
	{
		if (account != null)
		{
			storage.saveSnapshot(account, stock.snapshot(targets.values()));
		}
		refreshNeeded = true;
	}

	/** Works out every status again and passes them to the overlays and the panel. */
	private void refresh()
	{
		refreshNeeded = false;
		stock.setCountGroupStorage(config.countGroupStorage());
		stock.setCountRunePouch(config.countRunePouch());
		stock.setCountHerbSack(config.countHerbSack());
		List<StockStatus> sorted = TargetEvaluator.evaluateAll(targets.values(), stock);
		statuses = sorted.stream().collect(Collectors.toMap(status -> status.getTarget().getItemId(), status -> status));

		PanelView view = makeView(sorted);
		SwingUtilities.invokeLater(() -> panel.showView(view));
	}

	private PanelView makeView(List<StockStatus> sorted)
	{
		if (account == null || client.getGameState() == GameState.LOGIN_SCREEN)
		{
			return PanelView.LOGGED_OUT;
		}
		Player player = client.getLocalPlayer();
		String name = player == null ? null : player.getName();
		return new PanelView(account, name, stock.getBankReadAt(), isGroupStorageUnread(), isHerbSackUnchecked(), sorted);
	}

	/** Whether a group ironman still has to open group storage for some target. */
	private boolean isGroupStorageUnread()
	{
		return config.countGroupStorage() && client.getVarbitValue(VarbitID.IRONMAN) >= GROUP_IRONMAN
			&& !targets.keySet().stream().allMatch(stock::isGroupStorageRead);
	}

	/** Whether the player carries a herb sack that was never checked, and has a target for a herb that fits in it. */
	private boolean isHerbSackUnchecked()
	{
		ItemContainer inventory = client.getItemContainer(InventoryID.INV);
		return config.countHerbSack() && !stock.getHerbSack().isKnown() && inventory != null
			&& HERB_SACKS.stream().anyMatch(inventory::contains)
			&& targets.keySet().stream().anyMatch(HerbSack::holds);
	}

	// ---- Counting ----

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		switch (event.getContainerId())
		{
			case InventoryID.INV:
				stock.setInventory(countItems(event.getItemContainer()));
				refreshNeeded = true;
				break;
			case InventoryID.BANK:
				stock.setBank(countItems(event.getItemContainer()), System.currentTimeMillis());
				countsChanged();
				break;
			case InventoryID.INV_GROUP_TEMP:
				Map<Integer, Integer> counts = countItems(event.getItemContainer());
				// Nothing can also mean that it has not been filled in yet
				if (!counts.isEmpty())
				{
					showGroupStorage(counts);
				}
				break;
		}
	}

	private void readInventory()
	{
		ItemContainer inventory = client.getItemContainer(InventoryID.INV);
		if (client.getGameState() == GameState.LOGGED_IN && inventory != null)
		{
			stock.setInventory(countItems(inventory));
		}
	}

	private void readRunePouch()
	{
		if (client.getGameState() == GameState.LOGGED_IN)
		{
			EnumComposition runes = client.getEnum(EnumID.RUNEPOUCH_RUNE);
			stock.setRunePouch(RunePouch.read(client::getVarbitValue, runes::getIntValue));
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (RunePouch.isPouchVarbit(event.getVarbitId()))
		{
			readRunePouch();
			refreshNeeded = true;
		}
	}

	private Map<Integer, Integer> countItems(ItemContainer container)
	{
		return StockTracker.tally(container.getItems(), itemManager::canonicalize,
			itemId -> itemManager.getItemComposition(itemId).getPlaceholderTemplateId() != -1);
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (stock.onTick(isVisible(InterfaceID.BankDepositbox.UNIVERSE)))
		{
			countsChanged();
		}

		if (groupSession.isActive())
		{
			if (isVisible(InterfaceID.LoadingIconModal.TEXT))
			{
				checkSaveMessage();
			}
			Map<Integer, Integer> saved = groupSession.onTick(isVisible(InterfaceID.SharedBank.ITEMS));
			if (saved != null)
			{
				stock.setGroupStorage(saved);
				countsChanged();
			}
		}

		// The game reports the inventory and the bank one after the other, so a withdrawn
		// item is in both for a moment. By now it has reported everything for this tick.
		if (refreshNeeded)
		{
			refresh();
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		noticeHerbSack(event);
		noticeUseOnDepositBox(event);
	}

	/** An item can also be used straight on a deposit box, which never opens it. */
	private void noticeUseOnDepositBox(MenuOptionClicked event)
	{
		switch (event.getMenuAction())
		{
			case WIDGET_TARGET_ON_GAME_OBJECT:
				String target = Text.removeTags(event.getMenuTarget()).toLowerCase();
				stock.setUsedOnDepositBox(target.contains("-> bank deposit"));
				break;
			case CC_OP:
			case CC_OP_LOW_PRIORITY:
			case WIDGET_CONTINUE:
			case CANCEL:
				// Can be the answer to how many to deposit, unless it is something like dropping an item or teleporting
				if (event.getParam1() == InterfaceID.Inventory.ITEMS
					|| WidgetUtil.componentToInterface(event.getParam1()) == InterfaceID.MAGIC_SPELLBOOK)
				{
					stock.setUsedOnDepositBox(false);
				}
				break;
			default:
				// The player went on to do something else
				stock.setUsedOnDepositBox(false);
				break;
		}
	}

	private void noticeHerbSack(MenuOptionClicked event)
	{
		String option = Text.removeTags(event.getMenuOption());
		if (event.getMenuAction() == MenuAction.GROUND_ITEM_THIRD_OPTION)
		{
			// "Take", where the id is the item
			stock.getHerbSack().onOtherClick(itemManager.canonicalize(event.getId()));
			return;
		}
		if (option.equals("Clean") || option.equals("Drop"))
		{
			stock.getHerbSack().onOtherClick(event.getItemId());
			return;
		}
		if (!HERB_SACKS.contains(event.getItemId()))
		{
			return;
		}

		if (option.equals("Fill"))
		{
			stock.getHerbSack().expectFill();
		}
		else if (option.startsWith("Empty"))
		{
			if (event.getParam1() == InterfaceID.BankDepositbox.INVENTORY)
			{
				// Goes straight into the bank, which cannot be seen from here
				stock.emptyHerbSack(true);
				countsChanged();
			}
			else
			{
				stock.getHerbSack().expectEmpty();
			}
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
		{
			return;
		}

		String message = Text.removeTags(event.getMessage());
		if (message.equals("You empty all of your containers into the bank."))
		{
			stock.emptyHerbSack(isVisible(InterfaceID.BankDepositbox.UNIVERSE));
			countsChanged();
		}
		else if (stock.getHerbSack().onMessage(message))
		{
			countsChanged();
		}
	}

	private boolean isVisible(int componentId)
	{
		Widget widget = client.getWidget(componentId);
		return widget != null && !widget.isHidden();
	}

	// ---- Group storage ----

	@Subscribe
	public void onScriptPostFired(ScriptPostFired event)
	{
		// The game has drawn group storage, so it is filled in by now, even if it is empty
		if (event.getScriptId() == ScriptID.GROUP_IRONMAN_STORAGE_BUILD && isVisible(InterfaceID.SharedBank.ITEMS))
		{
			ItemContainer container = client.getItemContainer(InventoryID.INV_GROUP_TEMP);
			if (container != null)
			{
				showGroupStorage(countItems(container));
			}
		}
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event)
	{
		if (event.getGroupId() == InterfaceID.LOADING_ICON_MODAL)
		{
			// It can come and go between two game ticks
			checkSaveMessage();
		}
	}

	private void showGroupStorage(Map<Integer, Integer> contents)
	{
		if (groupSession.show(contents, isVisible(InterfaceID.SharedBank.ITEMS)))
		{
			stock.setGroupStorage(contents);
			countsChanged();
		}
	}

	/** The game uses the same message box for "Loading..." and "Saving...". */
	private void checkSaveMessage()
	{
		Widget message = client.getWidget(InterfaceID.LoadingIconModal.TEXT);
		if (message != null && message.getText() != null && message.getText().toLowerCase().contains("saving"))
		{
			groupSession.saving();
		}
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
		boolean tracked = targets.containsKey(itemId);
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

	@Override
	public void addItem(String forAccount)
	{
		// The click left the keyboard with the side panel, so hand it to the game for typing
		client.getCanvas().requestFocusInWindow();
		clientThread.invokeLater(() ->
		{
			if (isActive(forAccount) && client.getGameState() == GameState.LOGGED_IN)
			{
				prompts.askItem(itemId -> clientThread.invokeLater(() -> askAmount(forAccount, itemId)));
			}
		});
	}

	private void askAmount(String forAccount, int itemId)
	{
		if (isActive(forAccount))
		{
			String name = itemManager.getItemComposition(itemId).getMembersName();
			StockTarget existing = targets.get(itemId);
			prompts.askAmount(name, existing == null ? "" : Integer.toString(existing.getAmount()),
				amount -> edit(forAccount, () -> targets.put(itemId, new StockTarget(name, itemId, amount))));
		}
	}

	@Override
	public void changeAmount(String forAccount, int itemId, int amount)
	{
		edit(forAccount, () -> targets.computeIfPresent(itemId, (id, old) -> new StockTarget(old.getName(), id, amount)));
	}

	@Override
	public void clearTarget(String forAccount, int itemId)
	{
		edit(forAccount, () -> targets.remove(itemId));
	}

	@Override
	public void restoreTarget(String forAccount, StockTarget target)
	{
		// The item can have a new target by now, which is the one to keep
		edit(forAccount, () -> targets.putIfAbsent(target.getItemId(), target));
	}

	@Override
	public void clearAll(String forAccount)
	{
		edit(forAccount, targets::clear);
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
