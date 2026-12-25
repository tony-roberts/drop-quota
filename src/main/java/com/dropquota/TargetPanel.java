package com.dropquota;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

/** The side panel. Only used on the Swing thread. */
class TargetPanel extends PluginPanel
{
	private static final int UNDO_MILLIS = 10_000;
	private static final int AGE_REFRESH_MILLIS = 30_000;

	private final TargetActions actions;
	private final ItemManager itemManager;

	private final JLabel status = new JLabel();
	private final JLabel unknownHint = new JLabel("? = open your bank to count it");
	private final JLabel groupHint = new JLabel("Open group storage to count it too");
	private final JButton add = new JButton("Add item");
	private final JLabel hint = new JLabel();
	private final JPanel list = new JPanel();
	private final JPanel undoBar = new JPanel(new BorderLayout(6, 0));
	private final JLabel undoText = new JLabel();
	private final JButton clearAll = new JButton("Clear all");
	private final Map<Integer, TargetRow> rows = new HashMap<>();
	private final Timer undoTimer = new Timer(UNDO_MILLIS, e -> hideUndo());
	private final Timer ageTimer = new Timer(AGE_REFRESH_MILLIS, e -> showStatus());

	private PanelView view = PanelView.LOGGED_OUT;
	private StockTarget cleared;
	// Item ids in the order they are on screen, or null when the list has to be filled again
	private List<Integer> shownOrder;

	TargetPanel(TargetActions actions, ItemManager itemManager)
	{
		this.actions = actions;
		this.itemManager = itemManager;
		undoTimer.setRepeats(false);

		setLayout(new BorderLayout(0, 8));
		setBorder(BorderFactory.createEmptyBorder(10, 8, 10, 8));
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		JLabel title = new JLabel("Drop Quota");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		status.setFont(FontManager.getRunescapeSmallFont());
		status.setForeground(ColorScheme.LIGHT_GRAY_COLOR);

		JPanel hints = new JPanel(new BorderLayout(0, 4));
		hints.setOpaque(false);
		hints.add(unknownHint, BorderLayout.NORTH);
		hints.add(groupHint, BorderLayout.SOUTH);
		for (JLabel label : List.of(unknownHint, groupHint))
		{
			label.setFont(FontManager.getRunescapeSmallFont());
			label.setForeground(ColorScheme.PROGRESS_INPROGRESS_COLOR);
		}
		JPanel info = new JPanel(new BorderLayout(0, 4));
		info.setOpaque(false);
		info.add(status, BorderLayout.NORTH);
		info.add(hints, BorderLayout.SOUTH);

		add.setFocusPainted(false);
		add.setToolTipText("Search for an item in the chatbox");
		add.addActionListener(e -> actions.addItem(view.getAccount()));

		JPanel header = new JPanel(new BorderLayout(0, 6));
		header.setOpaque(false);
		header.add(title, BorderLayout.NORTH);
		header.add(info, BorderLayout.CENTER);
		header.add(add, BorderLayout.SOUTH);
		add(header, BorderLayout.NORTH);

		hint.setFont(FontManager.getRunescapeSmallFont());
		hint.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		hint.setHorizontalAlignment(SwingConstants.CENTER);
		hint.setAlignmentX(Component.LEFT_ALIGNMENT);
		hint.setText("<html><center>No targets yet.<br>Add an item here, or<br>right-click one<br>in your bank.</center></html>");
		list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
		list.setOpaque(false);
		add(list, BorderLayout.CENTER);

		JButton undo = new JButton("Undo");
		undo.setFocusPainted(false);
		undo.addActionListener(e -> undo());
		undoText.setFont(FontManager.getRunescapeSmallFont());
		undoText.setForeground(Color.WHITE);
		undoBar.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		undoBar.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
		undoBar.add(undoText, BorderLayout.CENTER);
		undoBar.add(undo, BorderLayout.EAST);
		undoBar.setVisible(false);

		clearAll.setFocusPainted(false);
		clearAll.addActionListener(e -> confirmClearAll());

		JPanel footer = new JPanel(new BorderLayout(0, 6));
		footer.setOpaque(false);
		footer.add(undoBar, BorderLayout.NORTH);
		footer.add(clearAll, BorderLayout.SOUTH);
		add(footer, BorderLayout.SOUTH);

		showView(PanelView.LOGGED_OUT);
	}

	void start()
	{
		ageTimer.start();
	}

	void stop()
	{
		ageTimer.stop();
		hideUndo();
	}

	void showView(PanelView newView)
	{
		if (!Objects.equals(view.getAccount(), newView.getAccount()))
		{
			// A different character: start again
			hideUndo();
			rows.clear();
			list.removeAll();
			shownOrder = null;
		}
		view = newView;

		boolean loggedIn = view.getAccount() != null;
		add.setEnabled(loggedIn);
		unknownHint.setVisible(view.hasUnknown());
		groupHint.setVisible(view.isGroupStorageUnread());
		clearAll.setVisible(!view.getStatuses().isEmpty());
		showStatus();
		showRows();
	}

	private void showRows()
	{
		List<Integer> order = new ArrayList<>();
		boolean editing = false;
		for (StockStatus stock : view.getStatuses())
		{
			int itemId = stock.getTarget().getPrimaryItemId();
			order.add(itemId);
			TargetRow row = rows.computeIfAbsent(itemId, this::createRow);
			row.update(stock);
			editing |= row.isEditing();
		}

		if (order.equals(shownOrder))
		{
			// The rows are already in place, and have been updated
			return;
		}

		Set<Integer> current = new HashSet<>(order);
		boolean sameRows = rows.keySet().equals(current);
		rows.keySet().retainAll(current);
		if (editing && sameRows && list.getComponentCount() >= current.size())
		{
			// Moving rows would interrupt typing, so sort when the editing ends
			return;
		}

		shownOrder = order;
		list.removeAll();
		if (view.getAccount() != null && current.isEmpty())
		{
			list.add(hint);
		}
		for (StockStatus stock : view.getStatuses())
		{
			TargetRow row = rows.get(stock.getTarget().getPrimaryItemId());
			row.setAlignmentX(Component.LEFT_ALIGNMENT);
			list.add(row);
			list.add(Box.createVerticalStrut(5));
		}
		list.revalidate();
		list.repaint();
	}

	private TargetRow createRow(int itemId)
	{
		JLabel icon = new JLabel();
		icon.setHorizontalAlignment(SwingConstants.CENTER);
		itemManager.getImage(itemId).addTo(icon);
		return new TargetRow(icon,
			amount -> actions.changeTarget(view.getAccount(), itemId, amount),
			this::showRows,
			() -> clear(itemId));
	}

	private void clear(int itemId)
	{
		for (StockStatus stock : view.getStatuses())
		{
			if (stock.getTarget().getPrimaryItemId() == itemId)
			{
				cleared = stock.getTarget();
				undoText.setText("Cleared " + cleared.getName());
				undoBar.setVisible(true);
				undoTimer.restart();
				actions.clearTarget(view.getAccount(), itemId);
				return;
			}
		}
	}

	private void undo()
	{
		if (cleared != null)
		{
			actions.restoreTarget(view.getAccount(), cleared);
		}
		hideUndo();
	}

	private void hideUndo()
	{
		undoTimer.stop();
		cleared = null;
		undoBar.setVisible(false);
	}

	private void confirmClearAll()
	{
		// Remember who was asked about, in case the character changes while the box is open
		PanelView asked = view;
		int count = asked.getStatuses().size();
		String who = asked.getCharacterName() == null ? "this character" : asked.getCharacterName();
		int answer = JOptionPane.showConfirmDialog(this,
			"Clear " + (count == 1 ? "the only target" : "all " + count + " targets") + " for " + who + "?",
			"Drop Quota", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
		if (answer == JOptionPane.YES_OPTION)
		{
			hideUndo();
			actions.clearAll(asked.getAccount());
		}
	}

	private void showStatus()
	{
		if (view.getAccount() == null)
		{
			status.setText("Log in to see your targets");
		}
		else if (view.getBankReadAt() == 0)
		{
			status.setText("Open your bank to start counting");
		}
		else
		{
			status.setText("Bank read " + age(System.currentTimeMillis() - view.getBankReadAt()));
		}
	}

	static String age(long millis)
	{
		long minutes = millis / 60_000;
		if (minutes < 1)
		{
			return "just now";
		}
		if (minutes < 60)
		{
			return minutes + (minutes == 1 ? " minute ago" : " minutes ago");
		}
		long hours = minutes / 60;
		if (hours < 24)
		{
			return hours + (hours == 1 ? " hour ago" : " hours ago");
		}
		long days = hours / 24;
		return days + (days == 1 ? " day ago" : " days ago");
	}
}
