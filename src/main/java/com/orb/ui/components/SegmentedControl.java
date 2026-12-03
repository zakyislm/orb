package com.orb.ui.components;

import com.orb.ui.theme.OrbTheme;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;

/**
 * Anggota 1: switcher pill tema Light (sun) / Dark (moon-star) tanpa teks
 * dengan animasi thumb meluncur 60fps yang halus.
 */
public class SegmentedControl extends JComponent {
    private static final int WIDTH = 60;
    private static final int HEIGHT = 30;
    private static final int PAD = 3;
    private static final double ANIM_MS = 180.0;

    private final boolean dark;
    private boolean darkSelected;
    private boolean hovered;
    private float thumbProgress;
    private float animStartProgress;
    private long animStartNanos;
    private final Timer animTimer;
    private Consumer<Boolean> onSelectionChanged;

    public SegmentedControl(boolean initialDarkSelected, boolean dark) {
        this.dark = dark;
        this.darkSelected = initialDarkSelected;
        this.thumbProgress = initialDarkSelected ? 1f : 0f;

        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Dimension size = new Dimension(WIDTH, HEIGHT);
        setPreferredSize(size);
        setMinimumSize(size);
        setMaximumSize(size);
        updateTooltip();

        this.animTimer = new Timer(16, e -> stepAnimation());
        this.animTimer.setCoalesce(true);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovered = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = false;
                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (isEnabled() && contains(e.getPoint())) {
                    selectDark(!darkSelected);
                }
            }
        });
    }

    public boolean isDarkSelected() {
        return darkSelected;
    }

    public void setDarkSelected(boolean darkSelected) {
        if (this.darkSelected == darkSelected) {
            return;
        }
        this.darkSelected = darkSelected;
        updateTooltip();
        animateTo(darkSelected ? 1f : 0f);
    }

    public void setOnSelectionChanged(Consumer<Boolean> listener) {
        this.onSelectionChanged = listener;
    }

    private void selectDark(boolean chooseDark) {
        if (this.darkSelected == chooseDark) {
            return;
        }
        setDarkSelected(chooseDark);
        if (onSelectionChanged != null) {
            onSelectionChanged.accept(chooseDark);
        }
    }

    private void updateTooltip() {
        setToolTipText(darkSelected ? "Dark" : "Light");
    }

    private void animateTo(float target) {
        this.animStartProgress = this.thumbProgress;
        this.animStartNanos = System.nanoTime();
        if (!animTimer.isRunning()) {
            animTimer.start();
        }
    }

    private void stepAnimation() {
        float target = darkSelected ? 1f : 0f;
        double elapsed = (System.nanoTime() - animStartNanos) / 1_000_000.0;
        float t = (float) Math.min(1.0, elapsed / ANIM_MS);
        float eased = 1f - (float) Math.pow(1f - t, 3);
        thumbProgress = animStartProgress + (target - animStartProgress) * eased;
        if (t >= 1f) {
            thumbProgress = target;
            animTimer.stop();
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        RoundRectangle2D track = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, h - 1f, h - 1f);
        g2.setColor(hovered ? OrbTheme.activeFill(dark) : OrbTheme.hoverFill(dark));
        g2.fill(track);
        g2.setColor(OrbTheme.divider(dark));
        g2.setStroke(new BasicStroke(1f));
        g2.draw(track);

        int thumbSize = h - (PAD * 2);
        float travel = w - (PAD * 2) - thumbSize;
        float thumbX = PAD + (travel * thumbProgress);

        g2.setColor(OrbTheme.primaryButtonBg(dark));
        g2.fill(new Ellipse2D.Float(thumbX, PAD, thumbSize, thumbSize));

        int iconSize = OrbTheme.ICON_XS;
        Color sunTint = thumbProgress < 0.5f ? OrbTheme.primaryButtonFg(dark) : OrbTheme.textMuted(dark);
        Color moonTint = thumbProgress >= 0.5f ? OrbTheme.primaryButtonFg(dark) : OrbTheme.textMuted(dark);

        Icon sunIcon = UIKit.icon("sun", iconSize, sunTint);
        Icon moonIcon = UIKit.icon("moon-star", iconSize, moonTint);

        int sunX = PAD + (thumbSize - iconSize) / 2;
        int moonX = (w - PAD - thumbSize) + (thumbSize - iconSize) / 2;
        int iconY = (h - iconSize) / 2;

        if (sunIcon != null) {
            sunIcon.paintIcon(this, g2, sunX, iconY);
        }
        if (moonIcon != null) {
            moonIcon.paintIcon(this, g2, moonX, iconY);
        }

        g2.dispose();
    }
}
