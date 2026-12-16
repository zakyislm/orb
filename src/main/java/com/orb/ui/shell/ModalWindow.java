package com.orb.ui.shell;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.util.SystemInfo;
import com.orb.ui.components.ModalHeader;
import com.orb.ui.components.UIKit;
import com.orb.ui.theme.OrbTheme;
import com.orb.ui.theme.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.KeyEvent;

/**
 * Anggota 1: jendela modal solid 100% opaque dengan sudut membulat anti-aliased & bayangan
 * native Windows 11 DWM (via FlatLaf FULL_WINDOW_CONTENT) serta transisi masuk/keluar
 * 60fps tanpa kedip.
 */
public class ModalWindow extends JDialog {
    private static final double ENTER_MS = 180.0;
    private static final double EXIT_MS = 120.0;
    private static final int SLIDE_PX = 12;

    private final ModalHeader header;
    private final boolean dark;
    private final JPanel shell;
    private float revealProgress = 1f;
    private Timer motionTimer;
    private boolean closing;

    public ModalWindow(String iconName, String title, JPanel contentPanel, int width) {
        this(iconName, title, contentPanel, width, false);
    }

    public ModalWindow(String iconName, String title, JPanel contentPanel, int width, boolean modal) {
        super((Frame) null, "", modal);
        this.dark = ThemeManager.isDarkMode();

        setAlwaysOnTop(true);
        setIconImages(UIKit.appIcons());
        setBackground(OrbTheme.surfaceModal(dark));
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);

        if (SystemInfo.isWindows_11_orLater) {
            // Sudut membulat GPU-antialiased + drop shadow native Windows 11 + ClearType 100% tajam
            getRootPane().putClientProperty(FlatClientProperties.USE_WINDOW_DECORATIONS, true);
            getRootPane().putClientProperty(FlatClientProperties.FULL_WINDOW_CONTENT, true);
            getRootPane().putClientProperty(FlatClientProperties.TITLE_BAR_SHOW_TITLE, false);
            getRootPane().putClientProperty(FlatClientProperties.TITLE_BAR_SHOW_ICON, false);
            getRootPane().putClientProperty(FlatClientProperties.TITLE_BAR_SHOW_CLOSE, false);
            getRootPane().putClientProperty(FlatClientProperties.TITLE_BAR_SHOW_MAXIMIZE, false);
            getRootPane().putClientProperty(FlatClientProperties.TITLE_BAR_SHOW_ICONIFFY, false);
            getRootPane().putClientProperty(FlatClientProperties.TITLE_BAR_HEIGHT, 0);
        } else {
            setUndecorated(true);
        }

        this.shell = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                g.setColor(OrbTheme.surfaceModal(dark));
                g.fillRect(0, 0, getWidth(), getHeight());
            }

            @Override
            public void paint(Graphics g) {
                super.paint(g);
                if (revealProgress < 0.995f) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    float veilAlpha = Math.max(0f, Math.min(1f, 1f - revealProgress));
                    Color base = OrbTheme.surfaceModal(dark);
                    g2.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), Math.round(255f * veilAlpha)));
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    g2.dispose();
                }
            }
        };
        shell.setOpaque(true);
        shell.setBackground(OrbTheme.surfaceModal(dark));
        shell.setBorder(SystemInfo.isWindows_11_orLater
                ? BorderFactory.createEmptyBorder()
                : BorderFactory.createLineBorder(OrbTheme.borderModal(dark), 1));

        this.header = new ModalHeader(iconName, title, dark, this::dispose);
        shell.add(header, BorderLayout.NORTH);
        shell.add(contentPanel, BorderLayout.CENTER);

        setContentPane(shell);

        getRootPane().registerKeyboardAction(
                e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW
        );

        pack();
        hideFlatLafTitlePane();
        int finalH = Math.max(getHeight(), 180);
        setSize(new Dimension(width, finalH));
        setLocationRelativeTo(null);
    }

    /**
     * Memastikan FlatTitlePane bawaan FlatLaf tetap tersembunyi (bahkan setelah hide/show
     * saat Capture) sehingga tidak pernah muncul judul atau tombol X ganda, sambil tetap
     * mempertahankan sudut membulat & bayangan native Windows 11 DWM.
     */
    private void hideFlatLafTitlePane() {
        for (java.awt.Component c : getLayeredPane().getComponents()) {
            if (c.getClass().getSimpleName().contains("TitlePane")) {
                c.setVisible(false);
                c.setPreferredSize(new Dimension(0, 0));
            }
        }
    }

    private void stopMotionTimer() {
        if (motionTimer != null) {
            motionTimer.stop();
            motionTimer = null;
        }
    }

    @Override
    public void setVisible(boolean visible) {
        stopMotionTimer();
        if (!visible) {
            super.setVisible(false);
            return;
        }
        if (isModal()) {
            hideFlatLafTitlePane();
            revealProgress = 1f;
            super.setVisible(true);
            return;
        }

        closing = false;
        Point target = getLocation();
        revealProgress = 0.05f;
        hideFlatLafTitlePane();
        super.setLocation(target.x, target.y + SLIDE_PX);
        super.setVisible(true);
        hideFlatLafTitlePane();

        long startNanos = System.nanoTime();
        Timer timer = new Timer(16, null);
        timer.setCoalesce(true);
        timer.addActionListener(e -> {
            if (!isVisible() || closing) {
                timer.stop();
                return;
            }
            double elapsed = (System.nanoTime() - startNanos) / 1_000_000.0;
            float t = (float) Math.min(1.0, elapsed / ENTER_MS);
            float eased = 1f - (float) Math.pow(1f - t, 3);
            revealProgress = 0.15f + 0.85f * eased;
            int curY = Math.round(target.y + SLIDE_PX * (1f - eased));
            super.setLocation(target.x, curY);
            shell.repaint();
            if (t >= 1f) {
                revealProgress = 1f;
                super.setLocation(target.x, target.y);
                shell.repaint();
                timer.stop();
                motionTimer = null;
            }
        });
        motionTimer = timer;
        timer.start();
    }

    @Override
    public void setLocation(int x, int y) {
        stopMotionTimer();
        revealProgress = 1f;
        super.setLocation(x, y);
    }

    @Override
    public void dispose() {
        if (isModal() || !isVisible() || closing) {
            disposeImmediately();
            return;
        }
        closing = true;
        stopMotionTimer();

        Point start = getLocation();
        int endY = start.y + 8;
        float startReveal = revealProgress;
        long startNanos = System.nanoTime();

        Timer timer = new Timer(16, null);
        timer.setCoalesce(true);
        timer.addActionListener(e -> {
            if (!isDisplayable()) {
                timer.stop();
                return;
            }
            double elapsed = (System.nanoTime() - startNanos) / 1_000_000.0;
            float t = (float) Math.min(1.0, elapsed / EXIT_MS);
            float eased = t * t;
            revealProgress = Math.max(0f, startReveal * (1f - eased));
            int curY = Math.round(start.y + (endY - start.y) * eased);
            super.setLocation(start.x, curY);
            shell.repaint();
            if (t >= 1f) {
                timer.stop();
                motionTimer = null;
                super.dispose();
            }
        });
        motionTimer = timer;
        timer.start();
    }

    public void disposeImmediately() {
        closing = true;
        stopMotionTimer();
        revealProgress = 1f;
        super.dispose();
    }

    public ModalHeader getModalHeader() {
        return header;
    }
}
