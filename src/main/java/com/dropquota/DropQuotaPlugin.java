package com.dropquota;

import com.google.inject.Provides;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.ItemLayer;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Player;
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
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.events.WorldViewUnloaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.game.ItemManager;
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
	description = "Marks loot with a count like 312/500 until your bank is stocked",
	tags = {"ironman", "loot", "stock", "bank", "supplies", "herbs", "ground items", "target"}
)
public class DropQuotaPlugin extends Plugin implements TargetActions
{
	private static final Set<Integer> HERB_SACKS = Set.of(
		ItemID.SLAYER_HERB_SACK,
		ItemID.SLAYER_HERB_SACK_OPEN,
		ItemID.SLAYER_HERB_SACK_SILK,
		ItemID.SLAYER_HERB_SACK_SILK_OPEN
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
	private final TargetStore targets = new TargetStore();
	private final GroundItemTracker<WorldPoint, ItemLayer> groundItems = new GroundItemTracker<>();
	private Map<Integer, StockStatus> statuses = Map.of();
	private String account;
	private boolean snapshotChanged;
	private boolean depositBoxOpen;
	private boolean depositBoxClosed;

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
		});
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
		List<StockStatus> sorted = TargetEvaluator.evaluateSorted(targets.getAll(), stock);
		statuses = TargetEvaluator.byItemId(sorted);

		PanelView view = PanelView.LOGGED_OUT;
		if (account != null && client.getGameState() != GameState.LOGIN_SCREEN)
		{
			Player player = client.getLocalPlayer();
			String name = player == null ? null : player.getName();
			view = new PanelView(account, name, stock.getBankReadAt(), isSackUnchecked(), sorted);
		}
		PanelView newView = view;
		SwingUtilities.invokeLater(() -> panel.showView(newView));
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
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
		{
			return;
		}

		String message = Text.removeTags(event.getMessage());
		boolean changed;
		if (message.equals("You empty all of your containers into the bank."))
		{
			if (depositBoxOpen)
			{
				stock.depositHerbSack();
			}
			else
			{
				stock.getHerbSack().clear();
			}
			changed = true;
		}
		else
		{
			changed = stock.getHerbSack().onMessage(message);
		}

		if (changed)
		{
			snapshotChanged = true;
			refresh();
		}
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		if (!HERB_SACKS.contains(event.getItemId()))
		{
			return;
		}

		String option = Text.removeTags(event.getMenuOption());
		boolean empty = option.startsWith("Empty");
		if (empty && event.getParam1() == InterfaceID.BankDepositbox.INVENTORY)
		{
			stock.depositHerbSack();
			snapshotChanged = true;
			refresh();
		}
		else if (empty || option.equals("Fill"))
		{
			stock.getHerbSack().expectMove();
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
	}

	private boolean isSackUnchecked()
	{
		boolean wantsHerbs = targets.getAll().stream()
			.flatMap(target -> target.getItemIds().stream())
			.anyMatch(HerbForms::isGrimy);
		ItemContainer inventory = client.getItemContainer(InventoryID.INV);
		return wantsHerbs && inventory != null && !stock.getHerbSack().isKnown()
			&& HERB_SACKS.stream().anyMatch(inventory::contains);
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
			refresh();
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
			|| event.getActionParam1() != InterfaceID.Bankmain.ITEMS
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
		client.createMenuEntry(-1)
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
		int primary = itemManager.canonicalize(itemId);
		String name = itemManager.getItemComposition(primary).getMembersName();
		StockTarget existing = targets.get(primary);
		String question = "How many " + name + " do you want?<br>" + AmountParser.HELP;
		ChatboxTextInput input = chatboxPanelManager.openTextInput(question);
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
						: new StockTarget(name, primary, Set.of(primary), amount, true));
				});
				return true;
			})
			.build();
	}

	@Override
	public void addItem(String forAccount)
	{
		clientThread.invokeLater(() ->
		{
			if (client.getGameState() != GameState.LOGGED_IN)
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
	public void setEnabled(String forAccount, int primaryItemId, boolean enabled)
	{
		edit(forAccount, () ->
		{
			StockTarget target = targets.get(primaryItemId);
			if (target != null)
			{
				targets.put(target.withEnabled(enabled));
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

	/** Runs a change on the client thread, but only if the same character is still active. */
	private void edit(String forAccount, Runnable change)
	{
		clientThread.invokeLater(() ->
		{
			if (account != null && Objects.equals(account, forAccount))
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
