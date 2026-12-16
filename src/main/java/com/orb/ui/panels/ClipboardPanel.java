package com.orb.ui.panels;

import com.orb.core.settings.AppSettings;
import com.orb.core.utils.ClipboardWatcher;
import com.orb.core.utils.NotificationHelper;
import com.orb.features.clipboard.exception.ClipboardAccessException;
import com.orb.features.clipboard.model.ClipboardEntry;
import com.orb.features.clipboard.model.ImageClipboardEntry;
import com.orb.features.clipboard.model.SymbolCatalog;
import com.orb.features.clipboard.model.TextClipboardEntry;
import com.orb.features.clipboard.service.ClipboardManager;
import com.orb.ui.components.CustomScrollPane;
import com.orb.ui.components.ItemActionMenu;
import com.orb.ui.components.TileCard;
import com.orb.ui.components.UIKit;
import com.orb.ui.shell.ModalWindow;
import com.orb.ui.shell.QuickPreviewDialog;
import com.orb.ui.theme.OrbTheme;
import com.orb.ui.theme.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.AWTException;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Robot;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Anggota 1: panel Clipboard Manager solid 360x284 (sidebar rail 48px dengan 5 tab:
 * Favorites, History, Emojis, Symbols, Kaomoji; layout kronologis campuran maks 3 tile
 * + teks full-width; katalog scrollable berkategori ala WhatsApp dengan Recent; serta
 * auto-insert langsung ke input aktif saat Emoji/Symbol/Kaomoji diklik).
 *
 * Seluruh logika penyimpanan/pencarian/salin didelegasikan ke ClipboardManager (Anggota 3).
 */
public class ClipboardPanel extends JPanel {
    private enum Tab {
        FAVORITES, HISTORY, EMOJIS, SYMBOLS, KAOMOJI
    }

    private final ClipboardManager manager;
    private final SymbolCatalog catalog;
    private final ClipboardWatcher watcher;
    private final boolean dark;

    private Tab activeTab = Tab.HISTORY;
    private final List<RailButton> railButtons = new ArrayList<>();
    private final JPanel mainHost;

    public ClipboardPanel(ClipboardManager manager, SymbolCatalog catalog, AppSettings settings) {
        this(manager, catalog, settings, null);
    }

    public ClipboardPanel(ClipboardManager manager, SymbolCatalog catalog, AppSettings settings, ClipboardWatcher watcher) {
        this.manager = manager;
        this.catalog = catalog;
        this.watcher = watcher;
        this.dark = ThemeManager.isDarkMode();

        setOpaque(false);
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(360, 284));

        add(buildSidebar(), BorderLayout.WEST);

        this.mainHost = new JPanel(new BorderLayout());
        this.mainHost.setOpaque(false);
        add(mainHost, BorderLayout.CENTER);

        switchTab(Tab.HISTORY);
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                g.setColor(OrbTheme.divider(dark));
                g.drawLine(getWidth() - 1, 0, getWidth() - 1, getHeight());
            }
        };
        sidebar.setOpaque(false);
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setPreferredSize(new Dimension(48, 284));
        sidebar.setBorder(BorderFactory.createEmptyBorder(12, 8, 12, 8));

        RailButton favBtn = new RailButton(Tab.FAVORITES, "star", null, "Favorites");
        RailButton histBtn = new RailButton(Tab.HISTORY, "clipboard", null, "History");
        RailButton emojiBtn = new RailButton(Tab.EMOJIS, "face-slightly-smiling", null, "Emojis");
        RailButton symBtn = new RailButton(Tab.SYMBOLS, "lambda", null, "Symbols");
        RailButton kaoBtn = new RailButton(Tab.KAOMOJI, null, "0_o", "Kaomoji");

        railButtons.addAll(List.of(favBtn, histBtn, emojiBtn, symBtn, kaoBtn));
        for (int i = 0; i < railButtons.size(); i++) {
            RailButton btn = railButtons.get(i);
            btn.setAlignmentX(Component.CENTER_ALIGNMENT);
            sidebar.add(btn);
            if (i < railButtons.size() - 1) {
                sidebar.add(Box.createVerticalStrut(8));
            }
        }
        return sidebar;
    }

    private void switchTab(Tab tab) {
        this.activeTab = tab;
        for (RailButton btn : railButtons) {
            btn.setActive(btn.tab == tab);
        }

        mainHost.removeAll();
        JComponent view = switch (tab) {
            case FAVORITES -> buildFavoritesView();
            case HISTORY -> buildHistoryView();
            case EMOJIS -> buildCategorizedPickerView(
                    "emojis", "Search emojis...", catalog.getEmojiGroups(), 7, 36, false, UIKit.emojiFont());
            case SYMBOLS -> buildCategorizedPickerView(
                    "symbols", "Search symbols...", catalog.getSymbolGroups(), 7, 34, false, UIKit.symbolFont());
            case KAOMOJI -> buildCategorizedPickerView(
                    "kaomoji", "Search kaomoji...", catalog.getKaomojiGroups(), 3, 34, false, UIKit.kaomojiFont());
        };
        mainHost.add(view, BorderLayout.CENTER);
        mainHost.revalidate();
        mainHost.repaint();
    }

    private JComponent buildFavoritesView() {
        JPanel body = createMainColumn();
        JLabel heading = UIKit.createSectionLabel("Favorites", dark);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(heading);
        body.add(Box.createVerticalStrut(10));

        List<ClipboardEntry> favs = manager.getFavorites();
        if (favs.isEmpty()) {
            body.add(UIKit.createMutedLabel("Star items from History to pin them here.", dark));
        } else {
            appendMixedEntries(body, favs);
        }
        return new CustomScrollPane(body, dark);
    }

    private JPanel buildHistoryView() {
        JPanel root = new JPanel(new BorderLayout());
        root.setOpaque(false);

        JPanel listCol = createMainColumn();
        UIKit.RoundedTextField searchField = new UIKit.RoundedTextField("Search clipboard...", dark);
        searchField.setAlignmentX(Component.LEFT_ALIGNMENT);
        enableFocusOnSearchClick(searchField);

        JPanel entriesContainer = new JPanel();
        entriesContainer.setOpaque(false);
        entriesContainer.setLayout(new BoxLayout(entriesContainer, BoxLayout.Y_AXIS));
        entriesContainer.setAlignmentX(Component.LEFT_ALIGNMENT);

        Runnable reload = () -> {
            entriesContainer.removeAll();
            String q = searchField.getText();
            List<ClipboardEntry> items = queryHistorySafely(q);
            if (items.isEmpty()) {
                entriesContainer.add(UIKit.createMutedLabel(
                        (q == null || q.isBlank()) ? "No clipboard history yet. Copy something to begin." : "No matching items.",
                        dark));
            } else {
                appendMixedEntries(entriesContainer, items);
            }
            entriesContainer.revalidate();
            entriesContainer.repaint();
        };

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { reload.run(); }
            @Override public void removeUpdate(DocumentEvent e) { reload.run(); }
            @Override public void changedUpdate(DocumentEvent e) { reload.run(); }
        });

        listCol.add(searchField);
        listCol.add(Box.createVerticalStrut(10));
        listCol.add(entriesContainer);
        reload.run();

        root.add(new CustomScrollPane(listCol, dark), BorderLayout.CENTER);
        return root;
    }

    /**
     * Tampilan picker scrollable berkategori ala WhatsApp: bagian Recent di atas
     * diikuti kategori-kategori berurutan tanpa tab pemisah tambahan.
     */
    private JComponent buildCategorizedPickerView(
            String tabKey,
            String placeholder,
            Map<String, List<String>> groups,
            int cols,
            int cellHeight,
            boolean borderedCard,
            Font tileFont
    ) {
        JPanel body = createMainColumn();
        UIKit.RoundedTextField searchField = new UIKit.RoundedTextField(placeholder, dark);
        searchField.setAlignmentX(Component.LEFT_ALIGNMENT);
        enableFocusOnSearchClick(searchField);

        JPanel sectionsHolder = new JPanel();
        sectionsHolder.setOpaque(false);
        sectionsHolder.setLayout(new BoxLayout(sectionsHolder, BoxLayout.Y_AXIS));
        sectionsHolder.setAlignmentX(Component.LEFT_ALIGNMENT);

        Runnable render = () -> {
            sectionsHolder.removeAll();
            String query = searchField.getText() != null ? searchField.getText().trim() : "";
            boolean hasAnySection = false;

            if (query.isEmpty()) {
                List<String> recents = catalog.getRecents(tabKey);
                if (!recents.isEmpty()) {
                    appendPickerSection(sectionsHolder, "Recent", recents, cols, cellHeight, borderedCard, tileFont, tabKey);
                    hasAnySection = true;
                }
            }

            for (Map.Entry<String, List<String>> entry : groups.entrySet()) {
                String groupName = entry.getKey();
                List<String> filtered = entry.getValue().stream()
                        .filter(sym -> catalog.matchesSearch(sym, groupName, query))
                        .toList();
                if (!filtered.isEmpty()) {
                    if (hasAnySection) {
                        sectionsHolder.add(Box.createVerticalStrut(10));
                    }
                    appendPickerSection(sectionsHolder, groupName, filtered, cols, cellHeight, borderedCard, tileFont, tabKey);
                    hasAnySection = true;
                }
            }

            if (!hasAnySection) {
                JLabel empty = UIKit.createMutedLabel("No matching results.", dark);
                empty.setAlignmentX(Component.LEFT_ALIGNMENT);
                sectionsHolder.add(empty);
            }

            sectionsHolder.revalidate();
            sectionsHolder.repaint();
        };

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { render.run(); }
            @Override public void removeUpdate(DocumentEvent e) { render.run(); }
            @Override public void changedUpdate(DocumentEvent e) { render.run(); }
        });

        body.add(searchField);
        body.add(Box.createVerticalStrut(10));
        body.add(sectionsHolder);
        render.run();

        return new CustomScrollPane(body, dark);
    }

    private void appendPickerSection(
            JPanel target,
            String sectionTitle,
            List<String> items,
            int cols,
            int cellHeight,
            boolean borderedCard,
            Font tileFont,
            String tabKey
    ) {
        JLabel title = UIKit.createMutedLabel(sectionTitle, dark);
        title.setFont(UIKit.labelFont());
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        target.add(title);
        target.add(Box.createVerticalStrut(6));

        int gap = borderedCard ? 6 : 2;
        int rows = Math.max(1, (int) Math.ceil(items.size() / (double) cols));
        int totalH = rows * cellHeight + Math.max(0, rows - 1) * gap;

        JPanel grid = new JPanel(new GridLayout(rows, cols, gap, gap));
        grid.setOpaque(false);
        grid.setAlignmentX(Component.LEFT_ALIGNMENT);
        grid.setPreferredSize(new Dimension(280, totalH));
        grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, totalH));

        for (String sym : items) {
            grid.add(createPickerCell(sym, tileFont, cellHeight, borderedCard, tabKey));
        }
        int remainder = (rows * cols) - items.size();
        for (int i = 0; i < remainder; i++) {
            JPanel spacer = new JPanel();
            spacer.setOpaque(false);
            grid.add(spacer);
        }
        target.add(grid);
    }

    private JButton createPickerCell(String symbol, Font font, int height, boolean borderedCard, String tabKey) {
        Font resolvedFont = UIKit.resolveSymbolFont(symbol, font);
        JButton btn = new JButton(symbol) {
            private boolean hovered;

            {
                setFont(resolvedFont);
                setForeground(OrbTheme.textPrimary(dark));
                setOpaque(false);
                setContentAreaFilled(false);
                setBorderPainted(false);
                setFocusPainted(false);
                setMargin(new Insets(0, 0, 0, 0));
                setBorder(BorderFactory.createEmptyBorder(0, borderedCard ? 4 : 0, 0, borderedCard ? 4 : 0));
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setPreferredSize(new Dimension(borderedCard ? 120 : 36, height));
                setMinimumSize(new Dimension(28, height));
                setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
                addMouseListener(new MouseAdapter() {
                    @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                    @Override public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                if (borderedCard || hovered) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    RoundRectangle2D shape = new RoundRectangle2D.Float(
                            0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, OrbTheme.RADIUS_SM * 2f, OrbTheme.RADIUS_SM * 2f);
                    if (hovered) {
                        g2.setColor(OrbTheme.hoverFill(dark));
                        g2.fill(shape);
                    } else if (borderedCard) {
                        g2.setColor(OrbTheme.surfaceCard(dark));
                        g2.fill(shape);
                    }
                    if (borderedCard) {
                        g2.setColor(OrbTheme.divider(dark));
                        g2.draw(shape);
                    }
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        btn.addActionListener(e -> insertSymbolIntoActiveInput(tabKey, symbol));
        return btn;
    }

    /**
     * Hanya mengaktifkan fokus jendela Clipboard saat pengguna benar-benar mengklik kolom pencarian,
     * sehingga klik biasa di panel Emoji/Symbol/Kaomoji tidak mengambil fokus dari kolom ketik aktif.
     */
    private void enableFocusOnSearchClick(UIKit.RoundedTextField searchField) {
        searchField.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                Window owner = SwingUtilities.getWindowAncestor(ClipboardPanel.this);
                if (owner != null && !owner.getFocusableWindowState()) {
                    owner.setFocusableWindowState(true);
                    owner.toFront();
                }
                searchField.requestFocusInWindow();
            }
        });
    }

    /**
     * Memasukkan Emoji/Symbol/Kaomoji langsung ke kolom input Windows yang aktif
     * tanpa mencuri fokus input apabila modal tidak sedang memegang fokus pencarian.
     */
    private void insertSymbolIntoActiveInput(String tabKey, String symbol) {
        try {
            catalog.recordRecent(tabKey, symbol);
            if (watcher != null) {
                watcher.ignoreNextText(symbol);
            }
            manager.copyRawTextToSystem(symbol);

            Window owner = SwingUtilities.getWindowAncestor(this);
            boolean stoleFocus = owner != null && owner.getFocusableWindowState();
            if (stoleFocus) {
                if (owner instanceof ModalWindow modal) {
                    modal.disposeImmediately();
                } else {
                    owner.dispose();
                }
            }

            int delayMs = stoleFocus ? 115 : 25;
            Timer pasteTimer = new Timer(delayMs, ev -> sendSystemPaste());
            pasteTimer.setRepeats(false);
            pasteTimer.start();
        } catch (ClipboardAccessException ex) {
            NotificationHelper.showError(this, "Insert Failed", ex.getMessage());
        } catch (UnsupportedOperationException ex) {
            NotificationHelper.showWarning(this, "Service Pending", ex.getMessage());
        }
    }

    private void sendSystemPaste() {
        try {
            Robot robot = new Robot();
            robot.keyPress(KeyEvent.VK_CONTROL);
            robot.keyPress(KeyEvent.VK_V);
            robot.delay(25);
            robot.keyRelease(KeyEvent.VK_V);
            robot.keyRelease(KeyEvent.VK_CONTROL);
        } catch (AWTException | SecurityException ex) {
            NotificationHelper.showInfo(this, "Copied to Clipboard", "Press Ctrl+V to paste");
        }
    }

    /**
     * Layout kronologis campuran: item non-teks berurutan dikelompokkan maks 3 tile per baris,
     * sedangkan item teks selalu menempati 1 baris full-width.
     */
    private void appendMixedEntries(JPanel target, List<ClipboardEntry> entries) {
        List<ClipboardEntry> tileBuffer = new ArrayList<>();
        for (ClipboardEntry entry : entries) {
            if (entry instanceof TextClipboardEntry textEntry) {
                flushTileBuffer(target, tileBuffer);
                target.add(createTextRow(textEntry));
                target.add(Box.createVerticalStrut(8));
            } else {
                tileBuffer.add(entry);
                if (tileBuffer.size() == 3) {
                    flushTileBuffer(target, tileBuffer);
                }
            }
        }
        flushTileBuffer(target, tileBuffer);
    }

    private void flushTileBuffer(JPanel target, List<ClipboardEntry> buffer) {
        if (buffer.isEmpty()) {
            return;
        }
        JPanel row = new JPanel(new GridLayout(1, 3, OrbTheme.SPACE_SM, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));

        for (int i = 0; i < 3; i++) {
            if (i < buffer.size()) {
                ClipboardEntry entry = buffer.get(i);
                row.add(createMediaTile(entry));
            } else {
                JPanel empty = new JPanel();
                empty.setOpaque(false);
                row.add(empty);
            }
        }
        target.add(row);
        target.add(Box.createVerticalStrut(8));
        buffer.clear();
    }

    private TileCard createMediaTile(ClipboardEntry entry) {
        String label = safePreview(entry);
        return new TileCard(
                "file-image",
                label,
                dark,
                () -> copyEntry(entry),
                anchor -> ItemActionMenu.showAt(anchor, dark, List.of(
                        new ItemActionMenu.ActionSpec("star", entry.isPinned() ? "Unfavorite" : "Favorite", entry.isPinned(), false, () -> {
                            manager.togglePin(entry.getId());
                            switchTab(activeTab);
                        }),
                        new ItemActionMenu.ActionSpec("copy", "Copy", false, false, () -> copyEntry(entry)),
                        new ItemActionMenu.ActionSpec("eye", "Preview", false, false, () -> previewMediaEntry(entry)),
                        new ItemActionMenu.ActionSpec("trash", "Remove", false, true, () -> {
                            manager.removeEntry(entry.getId());
                            switchTab(activeTab);
                        })
                ))
        );
    }

    private JPanel createTextRow(TextClipboardEntry entry) {
        UIKit.RoundedPanel row = new UIKit.RoundedPanel(OrbTheme.RADIUS_SM, OrbTheme.surfaceCard(dark), OrbTheme.divider(dark));
        row.setLayout(new BorderLayout(8, 0));
        row.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 8));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        String preview = safePreview(entry);
        JLabel txt = new JLabel("<html><body style='width:210px'>" + escapeHtml(preview) + "</body></html>");
        txt.setFont(UIKit.bodyFont());
        txt.setForeground(OrbTheme.textPrimary(dark));

        JButton menuBtn = UIKit.createIconButton("ellipsis-vertical", OrbTheme.ICON_SM, 24, dark, true);
        menuBtn.addActionListener(e -> ItemActionMenu.showAt(menuBtn, dark, List.of(
                new ItemActionMenu.ActionSpec("star", entry.isPinned() ? "Unfavorite" : "Favorite", entry.isPinned(), false, () -> {
                    manager.togglePin(entry.getId());
                    switchTab(activeTab);
                }),
                new ItemActionMenu.ActionSpec("copy", "Copy", false, false, () -> copyEntry(entry)),
                new ItemActionMenu.ActionSpec("pencil", "Edit", false, false, () -> EditTextDialog.open(entry.getText(), updated -> {
                    manager.updateTextEntry(entry.getId(), updated);
                    switchTab(activeTab);
                    NotificationHelper.showSuccess(this, "Item Updated", "Clipboard text saved");
                })),
                new ItemActionMenu.ActionSpec("trash", "Remove", false, true, () -> {
                    manager.removeEntry(entry.getId());
                    switchTab(activeTab);
                })
        )));

        MouseAdapter clickCopy = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                row.setFillColor(OrbTheme.hoverFill(dark));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                row.setFillColor(OrbTheme.surfaceCard(dark));
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                copyEntry(entry);
            }
        };
        row.addMouseListener(clickCopy);
        txt.addMouseListener(clickCopy);

        row.add(txt, BorderLayout.CENTER);
        row.add(menuBtn, BorderLayout.EAST);
        return row;
    }

    private JPanel createMainColumn() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 6));
        return p;
    }

    private List<ClipboardEntry> queryHistorySafely(String keyword) {
        try {
            if (keyword == null || keyword.isBlank()) {
                return manager.getHistory();
            }
            return manager.search(keyword);
        } catch (UnsupportedOperationException ex) {
            return manager.getHistory();
        }
    }

    private void copyEntry(ClipboardEntry entry) {
        try {
            if (watcher != null) {
                if (entry instanceof TextClipboardEntry textEntry) {
                    watcher.ignoreNextText(textEntry.getText());
                } else if (entry instanceof ImageClipboardEntry imgEntry) {
                    watcher.ignoreNextImage(imgEntry.getImage());
                }
            }
            manager.copyBackToSystem(entry);
            NotificationHelper.showInfo(this, "Copied to Clipboard", "Ready to paste anywhere");
        } catch (ClipboardAccessException ex) {
            NotificationHelper.showError(this, "Copy Failed", ex.getMessage());
        } catch (UnsupportedOperationException ex) {
            NotificationHelper.showWarning(this, "Service Pending", ex.getMessage());
        }
    }

    private void previewMediaEntry(ClipboardEntry entry) {
        if (entry instanceof ImageClipboardEntry imgEntry) {
            Image src = imgEntry.getImage();
            BufferedImage buf = toBufferedImage(src);
            QuickPreviewDialog.showImage("Clipboard Image", buf, () ->
                    NotificationHelper.showInfo(this, "Quick Preview", "Copy or save image from Capture/Dropper"));
        }
    }

    private BufferedImage toBufferedImage(Image img) {
        if (img instanceof BufferedImage bi) {
            return bi;
        }
        if (img == null) {
            return null;
        }
        int w = Math.max(1, img.getWidth(null));
        int h = Math.max(1, img.getHeight(null));
        BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        g.drawImage(img, 0, 0, null);
        g.dispose();
        return bi;
    }

    private String safePreview(ClipboardEntry entry) {
        try {
            return entry.getPreviewText();
        } catch (UnsupportedOperationException ex) {
            if (entry instanceof TextClipboardEntry te) {
                return te.getText();
            }
            return entry.getTypeLabel();
        }
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private final class RailButton extends JButton {
        final Tab tab;
        private final String iconName;
        private boolean active;
        private boolean hovered;

        RailButton(Tab tab, String iconName, String textLabel, String tooltip) {
            this.tab = tab;
            this.iconName = iconName;
            setToolTipText(tooltip);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setMargin(new Insets(0, 0, 0, 0));
            setBorder(BorderFactory.createEmptyBorder());
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            Dimension size = new Dimension(32, 32);
            setPreferredSize(size);
            setMinimumSize(size);
            setMaximumSize(size);

            if (textLabel != null) {
                setText(textLabel);
                setFont(UIKit.captionFont());
            }
            refreshVisual();

            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
            });
            addActionListener(e -> switchTab(tab));
        }

        void setActive(boolean active) {
            this.active = active;
            refreshVisual();
            repaint();
        }

        private void refreshVisual() {
            Color fg = active ? OrbTheme.textPrimary(dark) : OrbTheme.textMuted(dark);
            setForeground(fg);
            if (iconName != null) {
                setIcon(UIKit.icon(iconName, OrbTheme.ICON_MD, fg));
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (active || hovered) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(active ? OrbTheme.activeFill(dark) : OrbTheme.hoverFill(dark));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), OrbTheme.RADIUS_SM * 2f, OrbTheme.RADIUS_SM * 2f));
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }
}
