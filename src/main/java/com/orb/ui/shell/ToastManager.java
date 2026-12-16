package com.orb.ui.shell;

import com.orb.ui.components.UIKit;
import com.orb.ui.theme.OrbTheme;
import com.orb.ui.theme.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.IllegalComponentStateException;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.geom.RoundRectangle2D;

/**
 * Anggota 1: notifikasi toast solid opaque 304x56 dengan animasi masuk/keluar
 * slide + fade 60fps yang mulus tanpa kedip.
 */
public final class ToastManager {
    public enum Type {
        SUCCESS,
        WARNING,
        ERROR,
        INFO
    }

    private static final int AUTO_DISMISS_MS = 3200;
    private static final double ENTER_ANIM_MS = 200.0;
    private static final double EXIT_ANIM_MS = 160.0;
    private static final int SLIDE_OFFSET_PX = 14;

    private static JWindow activeToast;
    private static Timer activeAnimTimer;
    private static Timer activeDismissTimer;

    private ToastManager() {
    }

    public static void show(Type type, String title, String message) {
        Runnable task = () -> displayOnEdt(type, title, message);
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    private static void clearActiveToastImmediately() {
        if (activeAnimTimer != null) {
            activeAnimTimer.stop();
            activeAnimTimer = null;
        }
        if (activeDismissTimer != null) {
            activeDismissTimer.stop();
            activeDismissTimer = null;
        }
        if (activeToast != null) {
            activeToast.dispose();
            activeToast = null;
        }
    }

    private static void displayOnEdt(Type type, String title, String message) {
        clearActiveToastImmediately();

        boolean dark = ThemeManager.isDarkMode();
        JWindow toast = new JWindow();
        toast.setAlwaysOnTop(true);
        toast.setFocusableWindowState(false);
        toast.setBackground(OrbTheme.surfaceModal(dark));

        JPanel root = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                g.setColor(OrbTheme.surfaceModal(dark));
                g.fillRect(0, 0, getWidth(), getHeight());
            }

            @Override
            protected void paintChildren(Graphics g) {
                super.paintChildren(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(OrbTheme.borderModal(dark));
                g2.setStroke(new BasicStroke(1f));
                g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, OrbTheme.RADIUS_MD * 2f, OrbTheme.RADIUS_MD * 2f));
                g2.dispose();
            }
        };
        root.setOpaque(true);
        root.setBackground(OrbTheme.surfaceModal(dark));
        root.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 8));

        JPanel iconWrap = new JPanel(new BorderLayout());
        iconWrap.setOpaque(false);
        iconWrap.setBorder(BorderFactory.createEmptyBorder(1, 0, 0, 10));
        iconWrap.add(new JLabel(UIKit.icon(iconFor(type), OrbTheme.ICON_MD, colorFor(type, dark))), BorderLayout.NORTH);

        JPanel textCol = new JPanel();
        textCol.setOpaque(false);
        textCol.setLayout(new BoxLayout(textCol, BoxLayout.Y_AXIS));

        JLabel titleLbl = new JLabel(title != null ? title : "");
        titleLbl.setFont(UIKit.sectionFont());
        titleLbl.setForeground(OrbTheme.textPrimary(dark));

        JLabel msgLbl = new JLabel(message != null ? message : "");
        msgLbl.setFont(UIKit.captionFont());
        msgLbl.setForeground(OrbTheme.textMuted(dark));

        textCol.add(titleLbl);
        textCol.add(Box.createVerticalStrut(2));
        textCol.add(msgLbl);

        GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration();
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int targetX = screen.width - insets.right - OrbTheme.TOAST_WIDTH - 16;
        int targetY = screen.height - insets.bottom - OrbTheme.TOAST_HEIGHT - 16;

        JPanel closeWrap = new JPanel(new BorderLayout());
        closeWrap.setOpaque(false);
        JButton closeBtn = UIKit.createIconButton("x", OrbTheme.ICON_XS, 22, dark, true);
        closeBtn.addActionListener(e -> animateOutAndDispose(toast, targetX, targetY));
        closeWrap.add(closeBtn, BorderLayout.NORTH);

        root.add(iconWrap, BorderLayout.WEST);
        root.add(textCol, BorderLayout.CENTER);
        root.add(closeWrap, BorderLayout.EAST);

        toast.setContentPane(root);
        toast.setSize(new Dimension(OrbTheme.TOAST_WIDTH, OrbTheme.TOAST_HEIGHT));
        toast.setShape(new RoundRectangle2D.Double(
                0, 0, OrbTheme.TOAST_WIDTH, OrbTheme.TOAST_HEIGHT, OrbTheme.RADIUS_MD * 2.0, OrbTheme.RADIUS_MD * 2.0));

        setWindowOpacitySafe(toast, 0f);
        toast.setLocation(targetX, targetY + SLIDE_OFFSET_PX);
        toast.setVisible(true);
        activeToast = toast;

        long startNanos = System.nanoTime();
        Timer enterTimer = new Timer(16, null);
        enterTimer.setCoalesce(true);
        enterTimer.addActionListener(e -> {
            if (activeToast != toast || !toast.isDisplayable()) {
                enterTimer.stop();
                return;
            }
            double elapsed = (System.nanoTime() - startNanos) / 1_000_000.0;
            float t = (float) Math.min(1.0, elapsed / ENTER_ANIM_MS);
            float eased = 1f - (float) Math.pow(1f - t, 3);
            int curY = Math.round(targetY + SLIDE_OFFSET_PX * (1f - eased));
            toast.setLocation(targetX, curY);
            setWindowOpacitySafe(toast, eased);
            if (t >= 1f) {
                toast.setLocation(targetX, targetY);
                setWindowOpacitySafe(toast, 1f);
                enterTimer.stop();
            }
        });
        activeAnimTimer = enterTimer;
        enterTimer.start();

        Timer dismissTimer = new Timer(AUTO_DISMISS_MS, e -> animateOutAndDispose(toast, targetX, targetY));
        dismissTimer.setRepeats(false);
        activeDismissTimer = dismissTimer;
        dismissTimer.start();
    }

    private static void animateOutAndDispose(JWindow toast, int baseX, int baseY) {
        if (toast == null || !toast.isDisplayable()) {
            return;
        }
        if (activeDismissTimer != null) {
            activeDismissTimer.stop();
            activeDismissTimer = null;
        }
        if (activeAnimTimer != null) {
            activeAnimTimer.stop();
            activeAnimTimer = null;
        }

        float startOpacity = getWindowOpacitySafe(toast);
        int startY = toast.getY();
        int endY = baseY + 10;
        long startNanos = System.nanoTime();

        Timer exitTimer = new Timer(16, null);
        exitTimer.setCoalesce(true);
        exitTimer.addActionListener(e -> {
            if (!toast.isDisplayable()) {
                exitTimer.stop();
                return;
            }
            double elapsed = (System.nanoTime() - startNanos) / 1_000_000.0;
            float t = (float) Math.min(1.0, elapsed / EXIT_ANIM_MS);
            float eased = t * t;
            int curY = Math.round(startY + (endY - startY) * eased);
            toast.setLocation(baseX, curY);
            setWindowOpacitySafe(toast, Math.max(0f, startOpacity * (1f - eased)));
            if (t >= 1f) {
                exitTimer.stop();
                toast.dispose();
                if (activeToast == toast) {
                    activeToast = null;
                    activeAnimTimer = null;
                }
            }
        });
        activeAnimTimer = exitTimer;
        exitTimer.start();
    }

    private static void setWindowOpacitySafe(JWindow window, float opacity) {
        try {
            window.setOpacity(Math.max(0f, Math.min(1f, opacity)));
        } catch (UnsupportedOperationException | IllegalComponentStateException ignored) {
            // Abaikan pada perangkat grafis yang tidak mendukung translusensi per-window
        }
    }

    private static float getWindowOpacitySafe(JWindow window) {
        try {
            return window.getOpacity();
        } catch (UnsupportedOperationException | IllegalComponentStateException ex) {
            return 1f;
        }
    }

    private static String iconFor(Type type) {
        return switch (type) {
            case SUCCESS -> "circle-check";
            case WARNING -> "alert-circle";
            case ERROR -> "circle-x";
            case INFO -> "clipboard";
        };
    }

    private static Color colorFor(Type type, boolean dark) {
        return switch (type) {
            case SUCCESS -> OrbTheme.success(dark);
            case WARNING -> OrbTheme.warning(dark);
            case ERROR -> OrbTheme.danger(dark);
            case INFO -> OrbTheme.textPrimary(dark);
        };
    }
}
