package com.orb.ui.components;

import com.orb.ui.theme.OrbTheme;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AWTEvent;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.IllegalComponentStateException;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * Anggota 1: popover mengambang berbasis JWindow transparan dengan animasi 60fps
 * slide + fade tanpa kedip kotak sudut JPopupMenu.
 */
public final class FloatingPopover {
    private static final double ENTER_MS = 140.0;
    private static final double EXIT_MS = 100.0;
    private static final int SLIDE_PX = 6;

    private static FloatingPopover active;

    private final JWindow window;
    private final Window owner;
    private Timer animTimer;
    private AWTEventListener outsideClickListener;
    private WindowAdapter ownerWindowListener;
    private boolean closing;

    private FloatingPopover(Window owner, JComponent content, boolean dark) {
        this.owner = owner;
        this.window = new JWindow(owner);
        this.window.setAlwaysOnTop(true);
        this.window.setFocusableWindowState(false);
        this.window.setBackground(new Color(0, 0, 0, 0));

        JPanel shell = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                RoundRectangle2D shape = new RoundRectangle2D.Float(
                        0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, OrbTheme.RADIUS_MD * 2f, OrbTheme.RADIUS_MD * 2f);
                g2.setColor(OrbTheme.surfaceModal(dark));
                g2.fill(shape);
                g2.setColor(OrbTheme.borderModal(dark));
                g2.setStroke(new BasicStroke(1f));
                g2.draw(shape);
                g2.dispose();
            }
        };
        shell.setOpaque(false);
        shell.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        shell.add(content, BorderLayout.CENTER);

        this.window.setContentPane(shell);
        this.window.pack();
    }

    public static FloatingPopover show(JComponent anchor, JComponent content, boolean dark, boolean alignRight, int gapY) {
        if (active != null) {
            active.closeImmediately();
        }
        Window owner = anchor != null ? SwingUtilities.getWindowAncestor(anchor) : null;
        FloatingPopover popover = new FloatingPopover(owner, content, dark);
        active = popover;
        popover.openAt(anchor, alignRight, gapY);
        return popover;
    }

    private void openAt(JComponent anchor, boolean alignRight, int gapY) {
        Point anchorScreen = anchor.getLocationOnScreen();
        Dimension popSize = window.getSize();

        GraphicsConfiguration gc = anchor.getGraphicsConfiguration();
        Rectangle bounds = gc != null ? gc.getBounds() : new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
        Insets insets = gc != null ? Toolkit.getDefaultToolkit().getScreenInsets(gc) : new Insets(0, 0, 0, 0);
        int minX = bounds.x + insets.left + 6;
        int maxX = bounds.x + bounds.width - insets.right - popSize.width - 6;
        int minY = bounds.y + insets.top + 6;
        int maxY = bounds.y + bounds.height - insets.bottom - popSize.height - 6;

        int rawX = alignRight
                ? anchorScreen.x + anchor.getWidth() - popSize.width
                : anchorScreen.x;
        int targetX = Math.max(minX, Math.min(rawX, Math.max(minX, maxX)));

        int belowY = anchorScreen.y + anchor.getHeight() + gapY;
        boolean opensUpward = belowY > maxY && (anchorScreen.y - popSize.height - gapY) >= minY;
        int targetY = opensUpward
                ? anchorScreen.y - popSize.height - gapY
                : Math.max(minY, Math.min(belowY, Math.max(minY, maxY)));

        int startOffset = opensUpward ? SLIDE_PX : -SLIDE_PX;
        setOpacitySafe(0f);
        window.setLocation(targetX, targetY + startOffset);
        window.setVisible(true);
        installDismissListeners();

        long startNanos = System.nanoTime();
        Timer timer = new Timer(16, null);
        timer.setCoalesce(true);
        timer.addActionListener(e -> {
            if (closing || !window.isDisplayable()) {
                timer.stop();
                return;
            }
            double elapsed = (System.nanoTime() - startNanos) / 1_000_000.0;
            float t = (float) Math.min(1.0, elapsed / ENTER_MS);
            float eased = 1f - (float) Math.pow(1f - t, 3);
            int curY = Math.round(targetY + startOffset * (1f - eased));
            window.setLocation(targetX, curY);
            setOpacitySafe(eased);
            if (t >= 1f) {
                window.setLocation(targetX, targetY);
                setOpacitySafe(1f);
                timer.stop();
                animTimer = null;
            }
        });
        animTimer = timer;
        timer.start();
    }

    private void installDismissListeners() {
        outsideClickListener = event -> {
            if (closing || !window.isVisible()) {
                return;
            }
            if (event instanceof MouseEvent me && me.getID() == MouseEvent.MOUSE_PRESSED) {
                Object src = me.getSource();
                if (src instanceof Component comp) {
                    Window w = SwingUtilities.getWindowAncestor(comp);
                    if (w != window) {
                        SwingUtilities.invokeLater(this::dismiss);
                    }
                }
            } else if (event instanceof KeyEvent ke
                    && ke.getID() == KeyEvent.KEY_PRESSED
                    && ke.getKeyCode() == KeyEvent.VK_ESCAPE) {
                SwingUtilities.invokeLater(this::dismiss);
            }
        };
        Toolkit.getDefaultToolkit().addAWTEventListener(
                outsideClickListener, AWTEvent.MOUSE_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);

        if (owner != null) {
            ownerWindowListener = new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    closeImmediately();
                }

                @Override
                public void windowClosed(WindowEvent e) {
                    closeImmediately();
                }

                @Override
                public void windowDeactivated(WindowEvent e) {
                    SwingUtilities.invokeLater(() -> {
                        if (!window.isFocused() && !owner.isFocused()) {
                            dismiss();
                        }
                    });
                }
            };
            owner.addWindowListener(ownerWindowListener);
        }
    }

    private void removeDismissListeners() {
        if (outsideClickListener != null) {
            Toolkit.getDefaultToolkit().removeAWTEventListener(outsideClickListener);
            outsideClickListener = null;
        }
        if (owner != null && ownerWindowListener != null) {
            owner.removeWindowListener(ownerWindowListener);
            ownerWindowListener = null;
        }
    }

    public void dismiss() {
        if (closing) {
            return;
        }
        closing = true;
        removeDismissListeners();
        if (animTimer != null) {
            animTimer.stop();
            animTimer = null;
        }
        if (!window.isDisplayable() || !window.isVisible()) {
            finishDispose();
            return;
        }

        float startOpacity = getOpacitySafe();
        int startX = window.getX();
        int startY = window.getY();
        long startNanos = System.nanoTime();

        Timer timer = new Timer(16, null);
        timer.setCoalesce(true);
        timer.addActionListener(e -> {
            if (!window.isDisplayable()) {
                timer.stop();
                finishDispose();
                return;
            }
            double elapsed = (System.nanoTime() - startNanos) / 1_000_000.0;
            float t = (float) Math.min(1.0, elapsed / EXIT_MS);
            float eased = t * t;
            window.setLocation(startX, Math.round(startY - 4f * eased));
            setOpacitySafe(Math.max(0f, startOpacity * (1f - eased)));
            if (t >= 1f) {
                timer.stop();
                finishDispose();
            }
        });
        animTimer = timer;
        timer.start();
    }

    public void closeImmediately() {
        closing = true;
        removeDismissListeners();
        if (animTimer != null) {
            animTimer.stop();
            animTimer = null;
        }
        finishDispose();
    }

    private void finishDispose() {
        window.dispose();
        if (active == this) {
            active = null;
        }
    }

    private void setOpacitySafe(float opacity) {
        try {
            window.setOpacity(Math.max(0f, Math.min(1f, opacity)));
        } catch (UnsupportedOperationException | IllegalComponentStateException ignored) {
            // Fallback tanpa translusensi bila GPU/display tidak mendukung
        }
    }

    private float getOpacitySafe() {
        try {
            return window.getOpacity();
        } catch (UnsupportedOperationException | IllegalComponentStateException ex) {
            return 1f;
        }
    }
}
