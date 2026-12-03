package com.orb.ui.components;

import com.orb.ui.theme.OrbTheme;

import javax.swing.JComponent;
import javax.swing.Timer;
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
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Anggota 1: saklar toggle pill monokrom 36x20 dengan animasi meluncur 60fps.
 */
public class ToggleSwitch extends JComponent {
    private static final double ANIM_MS = 150.0;

    private final boolean dark;
    private boolean selected;
    private float knobProgress;
    private float animStartProgress;
    private long animStartNanos;
    private final Timer animTimer;
    private final List<Consumer<Boolean>> listeners = new ArrayList<>();

    public ToggleSwitch(boolean initialSelected, boolean dark) {
        this.selected = initialSelected;
        this.dark = dark;
        this.knobProgress = initialSelected ? 1f : 0f;

        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Dimension size = new Dimension(36, 20);
        setPreferredSize(size);
        setMinimumSize(size);
        setMaximumSize(size);

        this.animTimer = new Timer(16, e -> stepAnimation());
        this.animTimer.setCoalesce(true);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                if (isEnabled() && contains(e.getPoint())) {
                    setSelected(!selected);
                }
            }
        });
    }

    public boolean isSelected() {
        return selected;
    }

    public void setSelected(boolean selected) {
        if (this.selected == selected) {
            return;
        }
        this.selected = selected;
        this.animStartProgress = this.knobProgress;
        this.animStartNanos = System.nanoTime();
        if (!animTimer.isRunning()) {
            animTimer.start();
        }
        for (Consumer<Boolean> listener : listeners) {
            listener.accept(selected);
        }
    }

    public void addChangeListener(Consumer<Boolean> listener) {
        listeners.add(listener);
    }

    private void stepAnimation() {
        float target = selected ? 1f : 0f;
        double elapsed = (System.nanoTime() - animStartNanos) / 1_000_000.0;
        float t = (float) Math.min(1.0, elapsed / ANIM_MS);
        float eased = 1f - (float) Math.pow(1f - t, 3);
        knobProgress = animStartProgress + (target - animStartProgress) * eased;
        if (t >= 1f) {
            knobProgress = target;
            animTimer.stop();
        }
        repaint();
    }

    private static Color blend(Color a, Color b, float t) {
        float c = Math.max(0f, Math.min(1f, t));
        int r = Math.round(a.getRed() + (b.getRed() - a.getRed()) * c);
        int g = Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * c);
        int bl = Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * c);
        return new Color(r, g, bl);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        Color track = blend(OrbTheme.activeFill(dark), OrbTheme.primaryButtonBg(dark), knobProgress);
        Color knob = blend(OrbTheme.surfaceCard(dark), OrbTheme.primaryButtonFg(dark), knobProgress);

        g2.setColor(track);
        g2.fill(new RoundRectangle2D.Float(0, 0, w, h, h, h));

        int knobSize = h - 4;
        float knobX = 2f + (w - knobSize - 4f) * knobProgress;
        g2.setColor(knob);
        g2.fill(new Ellipse2D.Float(knobX, 2f, knobSize, knobSize));
        g2.dispose();
    }
}
