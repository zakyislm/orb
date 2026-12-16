package com.orb.ui.shell;

import com.orb.core.contracts.FeatureModule;
import com.orb.core.registry.FeatureRegistry;
import com.orb.core.settings.AppSettings;
import com.orb.core.settings.SettingsService;
import com.orb.ui.components.UIKit;
import com.orb.ui.panels.SettingsPanel;
import com.orb.ui.theme.OrbTheme;
import com.orb.ui.theme.ThemeManager;

import javax.swing.Icon;
import javax.swing.JFrame;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Anggota 1: jendela utama Orb berbentuk bola radial mist melayang yang dapat di-drag bebas
 * dan morph/slide-in menjadi Solid Monochrome Pill Dock (336x64).
 */
public class OrbWindow extends JFrame {
    private static final int SHADOW_PAD = 12;
    private static final int ANIMATION_DURATION_MS = 165;
    private static final int FRAME_DELAY_MS = 12;

    private enum ViewState {
        COLLAPSED,
        EXPANDING,
        EXPANDED,
        COLLAPSING
    }

    private static final class DockItem {
        final String id;
        final String label;
        final String iconName;
        final Runnable action;
        Rectangle hitBounds = new Rectangle();

        DockItem(String id, String label, String iconName, Runnable action) {
            this.id = id;
            this.label = label;
            this.iconName = iconName;
            this.action = action;
        }
    }

    private final SettingsService settingsService;
    private final FeatureRegistry registry;
    private final List<DockItem> dockItems = new ArrayList<>();
    private final JPopupMenu contextMenu = new JPopupMenu();
    private final JPanel surfacePanel;

    private ViewState state = ViewState.COLLAPSED;
    private float progress = 0f;
    private long animationStartNanos;
    private float animationStartProgress;
    private Runnable pendingCollapseAction;
    private final Timer animationTimer;
    private final Timer autoCollapseTimer;

    private int orbVisualX;
    private int orbVisualY;
    private boolean expandLeft = true;

    private Rectangle animFromRect = new Rectangle();
    private Rectangle animToRect = new Rectangle();
    private Rectangle animUnionRect = new Rectangle();

    private boolean orbHovered;
    private boolean orbPressed;
    private int hoveredItemIndex = -1;
    private int pressedItemIndex = -1;
    private int focusedItemIndex = -1;
    private String activeFeatureId = null;
    private ModalWindow activeModal = null;

    private Point dragOffsetInWindow;
    private Point pressScreenLocation;
    private boolean dragged;

    public OrbWindow(SettingsService settingsService, FeatureRegistry registry) {
        this.settingsService = settingsService;
        this.registry = registry;

        setTitle("Orb");
        setIconImages(UIKit.appIcons());
        setUndecorated(true);
        setType(Window.Type.UTILITY);
        setAlwaysOnTop(true);
        setFocusableWindowState(false);
        setBackground(new Color(0, 0, 0, 0));
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        buildContextMenu();
        rebuildDockItems();

        this.surfacePanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                paintOrbAndDock((Graphics2D) g);
            }
        };
        this.surfacePanel.setOpaque(false);
        this.surfacePanel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setContentPane(surfacePanel);

        this.animationTimer = new Timer(FRAME_DELAY_MS, e -> stepAnimation());
        this.autoCollapseTimer = new Timer(2200, e -> {
            if (state == ViewState.EXPANDED && !contextMenu.isVisible()) {
                collapseToOrb();
            }
        });
        this.autoCollapseTimer.setRepeats(false);
        attachListeners();

        placeInitialPosition();
        syncWindowBounds(orbVisualX, orbVisualY, getOrbSize(), getOrbSize());
    }

    private void buildContextMenu() {
        JMenuItem settingsItem = new JMenuItem("Settings");
        settingsItem.addActionListener(e -> openSettingsModal());

        JMenuItem exitItem = new JMenuItem("Quit Orb");
        exitItem.addActionListener(e -> exitApplication());

        contextMenu.add(settingsItem);
        contextMenu.addSeparator();
        contextMenu.add(exitItem);
    }

    private void rebuildDockItems() {
        dockItems.clear();
        for (FeatureModule feature : registry.getEnabledFeatures()) {
            dockItems.add(new DockItem(
                    feature.getId(),
                    feature.getDisplayName(),
                    feature.getIconText(),
                    () -> openFeatureModal(feature)
            ));
        }
        dockItems.add(new DockItem("settings", "Settings", "settings", this::openSettingsModal));
    }

    private int getOrbSize() {
        return settingsService.getSettings().getOrbSize();
    }

    private int computeDockWidth() {
        int count = Math.max(1, dockItems.size());
        return OrbTheme.DOCK_PADDING * 2
                + count * OrbTheme.DOCK_ITEM_WIDTH
                + Math.max(0, count - 1) * OrbTheme.DOCK_GAP;
    }

    private void placeInitialPosition() {
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int size = getOrbSize();
        this.orbVisualX = screen.width - size - 24;
        this.orbVisualY = (screen.height - size) / 2;
    }

    private void syncWindowBounds(int visualX, int visualY, int visualW, int visualH) {
        setBounds(
                visualX - SHADOW_PAD,
                visualY - SHADOW_PAD,
                visualW + SHADOW_PAD * 2,
                visualH + SHADOW_PAD * 2
        );
    }

    private void attachListeners() {
        MouseAdapter mouseAdapter = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                orbHovered = true;
                autoCollapseTimer.stop();
                updateHoverState(e.getPoint());
                surfacePanel.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                orbHovered = false;
                hoveredItemIndex = -1;
                if (state == ViewState.EXPANDED && !contextMenu.isVisible()) {
                    autoCollapseTimer.restart();
                }
                surfacePanel.repaint();
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                updateHoverState(e.getPoint());
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e)) {
                    showContextMenu(e);
                    return;
                }
                if (!SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }

                if (state == ViewState.COLLAPSED) {
                    orbPressed = true;
                    dragOffsetInWindow = e.getPoint();
                    pressScreenLocation = e.getLocationOnScreen();
                    dragged = false;
                    surfacePanel.repaint();
                } else if (state == ViewState.EXPANDED) {
                    pressedItemIndex = findDockItemAt(e.getPoint());
                    surfacePanel.repaint();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (state != ViewState.COLLAPSED || !SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                Point currentScreen = e.getLocationOnScreen();
                if (pressScreenLocation != null && pressScreenLocation.distance(currentScreen) > 4) {
                    dragged = true;
                }
                if (dragOffsetInWindow != null) {
                    int newWinX = currentScreen.x - dragOffsetInWindow.x;
                    int newWinY = currentScreen.y - dragOffsetInWindow.y;
                    orbVisualX = newWinX + SHADOW_PAD;
                    orbVisualY = newWinY + SHADOW_PAD;
                    setLocation(newWinX, newWinY);
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e)) {
                    showContextMenu(e);
                    return;
                }
                if (!SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }

                if (state == ViewState.COLLAPSED) {
                    orbPressed = false;
                    if (dragged) {
                        if (settingsService.getSettings().isSnapToEdge()) {
                            snapToNearestEdge();
                        } else {
                            clampOrbToScreen();
                        }
                        surfacePanel.repaint();
                    } else {
                        expandToDock();
                    }
                } else if (state == ViewState.EXPANDED) {
                    int releasedIdx = findDockItemAt(e.getPoint());
                    int targetIdx = (releasedIdx == pressedItemIndex) ? releasedIdx : -1;
                    pressedItemIndex = -1;
                    surfacePanel.repaint();
                    if (targetIdx >= 0 && targetIdx < dockItems.size()) {
                        Runnable action = dockItems.get(targetIdx).action;
                        collapseToOrb(action);
                    }
                }
            }
        };

        surfacePanel.addMouseListener(mouseAdapter);
        surfacePanel.addMouseMotionListener(mouseAdapter);

        addWindowFocusListener(new WindowAdapter() {
            @Override
            public void windowLostFocus(WindowEvent e) {
                if ((state == ViewState.EXPANDED || state == ViewState.EXPANDING) && !contextMenu.isVisible()) {
                    collapseToOrb();
                }
            }
        });

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (state != ViewState.EXPANDED) {
                    return;
                }
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    collapseToOrb();
                } else if (e.getKeyCode() == KeyEvent.VK_RIGHT || e.getKeyCode() == KeyEvent.VK_TAB) {
                    focusedItemIndex = (focusedItemIndex + 1) % dockItems.size();
                    surfacePanel.repaint();
                } else if (e.getKeyCode() == KeyEvent.VK_LEFT) {
                    focusedItemIndex = (focusedItemIndex <= 0) ? dockItems.size() - 1 : focusedItemIndex - 1;
                    surfacePanel.repaint();
                } else if (e.getKeyCode() == KeyEvent.VK_ENTER || e.getKeyCode() == KeyEvent.VK_SPACE) {
                    if (focusedItemIndex >= 0 && focusedItemIndex < dockItems.size()) {
                        Runnable action = dockItems.get(focusedItemIndex).action;
                        collapseToOrb(action);
                    }
                }
            }
        });
    }

    private void showContextMenu(MouseEvent e) {
        contextMenu.show(surfacePanel, e.getX(), e.getY());
    }

    private void updateHoverState(Point point) {
        if (state == ViewState.EXPANDED) {
            int idx = findDockItemAt(point);
            if (idx != hoveredItemIndex) {
                hoveredItemIndex = idx;
                surfacePanel.setCursor(Cursor.getPredefinedCursor(
                        idx >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                surfacePanel.repaint();
            }
        } else {
            surfacePanel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
    }

    private int findDockItemAt(Point point) {
        for (int i = 0; i < dockItems.size(); i++) {
            if (dockItems.get(i).hitBounds.contains(point)) {
                return i;
            }
        }
        return -1;
    }

    private void snapToNearestEdge() {
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int size = getOrbSize();
        int margin = 16;
        int centerX = orbVisualX + size / 2;
        orbVisualX = (centerX < screen.width / 2) ? margin : (screen.width - size - margin);
        orbVisualY = Math.max(margin, Math.min(orbVisualY, screen.height - size - 48));
        syncWindowBounds(orbVisualX, orbVisualY, size, size);
    }

    private void clampOrbToScreen() {
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int size = getOrbSize();
        int margin = 8;
        orbVisualX = Math.max(margin, Math.min(orbVisualX, screen.width - size - margin));
        orbVisualY = Math.max(margin, Math.min(orbVisualY, screen.height - size - 48));
        syncWindowBounds(orbVisualX, orbVisualY, size, size);
    }

    private void expandToDock() {
        rebuildDockItems();
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int orbSize = getOrbSize();
        int dockW = computeDockWidth();
        int dockH = OrbTheme.DOCK_HEIGHT;

        expandLeft = (orbVisualX + orbSize / 2) >= (screen.width / 2);

        int targetX = expandLeft ? (orbVisualX + orbSize - dockW) : orbVisualX;
        targetX = Math.max(12, Math.min(targetX, screen.width - dockW - 12));

        int targetY = orbVisualY + (orbSize - dockH) / 2;
        targetY = Math.max(12, Math.min(targetY, screen.height - dockH - 48));

        animFromRect = new Rectangle(orbVisualX, orbVisualY, orbSize, orbSize);
        animToRect = new Rectangle(targetX, targetY, dockW, dockH);
        animUnionRect = animFromRect.union(animToRect);
        syncWindowBounds(animUnionRect.x, animUnionRect.y, animUnionRect.width, animUnionRect.height);

        focusedItemIndex = -1;
        hoveredItemIndex = -1;
        state = ViewState.EXPANDING;
        autoCollapseTimer.stop();
        animationStartProgress = progress;
        animationStartNanos = System.nanoTime();
        animationTimer.start();
        toFront();
    }

    private void collapseToOrb() {
        collapseToOrb(null);
    }

    private void collapseToOrb(Runnable onComplete) {
        if (onComplete != null) {
            this.pendingCollapseAction = onComplete;
        }
        if (state == ViewState.COLLAPSED) {
            runPendingCollapseAction();
            return;
        }
        if (state == ViewState.COLLAPSING) {
            return;
        }
        int orbSize = getOrbSize();
        animFromRect = new Rectangle(orbVisualX, orbVisualY, orbSize, orbSize);
        state = ViewState.COLLAPSING;
        hoveredItemIndex = -1;
        pressedItemIndex = -1;
        focusedItemIndex = -1;
        animationStartProgress = progress;
        animationStartNanos = System.nanoTime();
        animationTimer.start();
    }

    private void runPendingCollapseAction() {
        Runnable action = this.pendingCollapseAction;
        this.pendingCollapseAction = null;
        if (action != null) {
            SwingUtilities.invokeLater(action);
        }
    }

    private void stepAnimation() {
        double elapsedMs = (System.nanoTime() - animationStartNanos) / 1_000_000.0;
        float t = (float) Math.min(1.0, elapsedMs / ANIMATION_DURATION_MS);
        float eased = 1f - (float) Math.pow(1f - t, 3);

        if (state == ViewState.EXPANDING) {
            progress = animationStartProgress + (1f - animationStartProgress) * eased;
        } else if (state == ViewState.COLLAPSING) {
            progress = animationStartProgress * (1f - eased);
        }

        if (t >= 1f) {
            animationTimer.stop();
            if (state == ViewState.EXPANDING) {
                progress = 1f;
                state = ViewState.EXPANDED;
            } else {
                progress = 0f;
                state = ViewState.COLLAPSED;
                syncWindowBounds(orbVisualX, orbVisualY, getOrbSize(), getOrbSize());
                runPendingCollapseAction();
            }
        }
        surfacePanel.repaint();
    }

    private int lerp(int a, int b, float t) {
        return Math.round(a + (b - a) * t);
    }

    private void paintOrbAndDock(Graphics2D g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setComposite(AlphaComposite.Clear);
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.setComposite(AlphaComposite.SrcOver);

        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);

        AppSettings settings = settingsService.getSettings();
        boolean dark = settings.isDarkMode();

        int x;
        int y;
        int w;
        int h;
        if (state == ViewState.COLLAPSED) {
            // Selalu kunci posisi gambar ke koordinat layar orbVisualX/Y agar tidak pernah loncat ke kiri saat resize selesai
            w = getOrbSize();
            h = w;
            x = orbVisualX - getX();
            y = orbVisualY - getY();
        } else {
            int curX = lerp(animFromRect.x, animToRect.x, progress);
            int curY = lerp(animFromRect.y, animToRect.y, progress);
            w = Math.max(1, lerp(animFromRect.width, animToRect.width, progress));
            h = Math.max(1, lerp(animFromRect.height, animToRect.height, progress));
            x = curX - getX();
            y = curY - getY();
        }

        if (progress <= 0.005f) {
            paintRadialMistOrb(g2, x, y, w, h, settings, dark);
        } else if (progress < 0.25f) {
            float dockAlpha = progress / 0.25f;
            float orbAlpha = 1f - dockAlpha;

            Composite prev = g2.getComposite();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, orbAlpha));
            paintRadialMistOrb(g2, x, y, w, h, settings, dark);

            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, dockAlpha));
            paintSolidPillDock(g2, x, y, w, h, dark, progress);
            g2.setComposite(prev);
        } else {
            paintSolidPillDock(g2, x, y, w, h, dark, progress);
        }

        g2.dispose();
    }

    private void paintRadialMistOrb(Graphics2D g2, int x, int y, int w, int h, AppSettings settings, boolean dark) {
        float baseAlpha = (orbHovered || orbPressed) ? 1.0f : settings.getIdleOpacity();
        float radius = Math.min(w, h) / 2f;
        float cx = x + w / 2f;
        float cy = y + h / 2f;

        // 1. Soft dark ambient shadow di belakang Orb putih agar tetap terlihat jelas di atas aplikasi putih
        float shadowRadius = radius + 6f;
        RadialGradientPaint shadowPaint = new RadialGradientPaint(
                new Point2D.Float(cx, cy + 2f),
                shadowRadius,
                new float[]{0.35f, 0.72f, 1f},
                new Color[]{
                        new Color(15, 20, 32, Math.round(78 * baseAlpha)),
                        new Color(15, 20, 32, Math.round(32 * baseAlpha)),
                        new Color(15, 20, 32, 0)
                }
        );
        g2.setPaint(shadowPaint);
        g2.fillOval(Math.round(cx - shadowRadius), Math.round(cy + 2f - shadowRadius),
                Math.round(shadowRadius * 2f), Math.round(shadowRadius * 2f));

        // 2. Satu warna Orb putih lembut (radial mist) konsisten di Light maupun Dark Mode
        Color[] colors = new Color[]{
                new Color(255, 255, 255, Math.round(248 * baseAlpha)),
                new Color(240, 244, 250, Math.round(180 * baseAlpha)),
                new Color(218, 224, 234, Math.round(68 * baseAlpha)),
                new Color(218, 224, 234, 0)
        };

        RadialGradientPaint paint = new RadialGradientPaint(
                new Point2D.Float(cx, cy),
                radius,
                new float[]{0f, 0.48f, 0.80f, 1f},
                colors
        );
        g2.setPaint(paint);
        g2.fillOval(x, y, w, h);
    }

    private void paintSolidPillDock(Graphics2D g2, int x, int y, int w, int h, boolean dark, float p) {
        float arc = Math.min(h, Math.max(OrbTheme.RADIUS_LG * 2, h));

        // Soft elevation shadow
        g2.setColor(new Color(10, 12, 20, dark ? Math.round(80 * p) : Math.round(32 * p)));
        g2.fill(new RoundRectangle2D.Float(x, y + 5, w, h, arc, arc));
        g2.setColor(new Color(10, 12, 20, dark ? Math.round(40 * p) : Math.round(16 * p)));
        g2.fill(new RoundRectangle2D.Float(x, y + 2, w, h, arc, arc));

        // Solid monochrome pill surface (100% opaque)
        RoundRectangle2D pill = new RoundRectangle2D.Float(x + 0.5f, y + 0.5f, w - 1f, h - 1f, arc, arc);
        g2.setColor(OrbTheme.surfaceModal(dark));
        g2.fill(pill);
        g2.setColor(OrbTheme.borderModal(dark));
        g2.setStroke(new BasicStroke(1f));
        g2.draw(pill);

        if (p < 0.35f) {
            return;
        }

        float contentAlpha = Math.min(1f, (p - 0.35f) / 0.65f);
        Composite prev = g2.getComposite();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, contentAlpha));

        int totalItems = dockItems.size();
        int contentWidth = totalItems * OrbTheme.DOCK_ITEM_WIDTH + Math.max(0, totalItems - 1) * OrbTheme.DOCK_GAP;
        int startX = x + (w - contentWidth) / 2;
        int itemY = y + (h - OrbTheme.DOCK_ITEM_HEIGHT) / 2;

        Font labelFont = UIKit.dockLabelFont();
        g2.setFont(labelFont);
        FontRenderContext frc = g2.getFontRenderContext();

        for (int i = 0; i < totalItems; i++) {
            DockItem item = dockItems.get(i);
            int ix = startX + i * (OrbTheme.DOCK_ITEM_WIDTH + OrbTheme.DOCK_GAP);
            item.hitBounds.setBounds(ix, itemY, OrbTheme.DOCK_ITEM_WIDTH, OrbTheme.DOCK_ITEM_HEIGHT);

            boolean hovered = (i == hoveredItemIndex);
            boolean pressed = (i == pressedItemIndex);
            boolean focused = (i == focusedItemIndex);
            boolean active = item.id.equals(activeFeatureId);

            // Tanpa kotak background hover/active — cukup angkat warna & skala ikon + dot kecil saat aktif
            if (focused) {
                g2.setColor(OrbTheme.focusRing(dark));
                g2.setStroke(new BasicStroke(1.5f));
                g2.draw(new RoundRectangle2D.Float(ix + 1, itemY + 1, OrbTheme.DOCK_ITEM_WIDTH - 2, OrbTheme.DOCK_ITEM_HEIGHT - 2, 10, 10));
            }

            Color fg = (hovered || pressed || active) ? OrbTheme.textPrimary(dark) : OrbTheme.textMuted(dark);
            int iconSize = hovered ? 22 : OrbTheme.ICON_DOCK;
            int liftY = hovered ? -1 : (pressed ? 1 : 0);

            Icon icon = UIKit.icon(item.iconName, iconSize, fg);
            if (icon != null) {
                int iconX = ix + (OrbTheme.DOCK_ITEM_WIDTH - icon.getIconWidth()) / 2;
                int iconY = itemY + 6 + liftY + (OrbTheme.ICON_DOCK - icon.getIconHeight()) / 2;
                icon.paintIcon(surfacePanel, g2, iconX, iconY);
            }

            GlyphVector gv = labelFont.createGlyphVector(frc, item.label);
            Rectangle2D vb = gv.getVisualBounds();
            float tx = (float) (ix + (OrbTheme.DOCK_ITEM_WIDTH - vb.getWidth()) / 2.0 - vb.getX());
            float ty = (float) (itemY + 37 + liftY);
            Shape outline = gv.getOutline(tx, ty);
            g2.setColor(fg);
            g2.fill(outline);

            if (active) {
                g2.setColor(OrbTheme.textPrimary(dark));
                g2.fillOval(ix + (OrbTheme.DOCK_ITEM_WIDTH - 4) / 2, itemY + OrbTheme.DOCK_ITEM_HEIGHT - 4, 4, 4);
            }
        }

        g2.setComposite(prev);
    }

    private void closeActiveModal() {
        if (activeModal != null) {
            ModalWindow prev = activeModal;
            activeModal = null;
            activeFeatureId = null;
            prev.disposeImmediately();
        }
    }

    private void openFeatureModal(FeatureModule feature) {
        closeActiveModal();
        activeFeatureId = feature.getId();
        int width = switch (feature.getId()) {
            case "clipboard" -> 360;
            case "dropper" -> 360;
            case "screenshot" -> 360;
            default -> 384;
        };
        ModalWindow modal = new ModalWindow(feature.getIconText(), feature.getDisplayName(), feature.createContentPanel(), width);
        if ("clipboard".equals(feature.getId())) {
            // Biarkan fokus tetap di kolom ketik aplikasi lain agar klik Emoji/Symbol/Kaomoji langsung ter-insert
            modal.setFocusableWindowState(false);
        }
        activeModal = modal;
        modal.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (activeModal == modal) {
                    activeModal = null;
                    activeFeatureId = null;
                    surfacePanel.repaint();
                }
            }
        });
        modal.setVisible(true);
    }

    private void openSettingsModal() {
        closeActiveModal();
        activeFeatureId = "settings";
        final ModalWindow[] holder = new ModalWindow[1];
        SettingsPanel panel = new SettingsPanel(settingsService, registry, () -> {
            applySettingsLive();
            if (holder[0] != null) {
                holder[0].dispose();
            }
        });
        ModalWindow modal = new ModalWindow("settings", "Settings", panel, 384);
        holder[0] = modal;
        activeModal = modal;
        modal.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                if (activeModal == modal) {
                    activeModal = null;
                    activeFeatureId = null;
                    surfacePanel.repaint();
                }
            }
        });
        modal.setVisible(true);
    }

    public void applySettingsLive() {
        AppSettings s = settingsService.getSettings();
        ThemeManager.applyTheme(s.isDarkMode());
        rebuildDockItems();
        if (state == ViewState.COLLAPSED) {
            if (s.isSnapToEdge()) {
                snapToNearestEdge();
            } else {
                clampOrbToScreen();
            }
        }
        surfacePanel.repaint();
    }

    private void exitApplication() {
        registry.shutdownAll();
        dispose();
        System.exit(0);
    }
}
