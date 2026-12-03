package com.orb.ui.components;

import com.orb.ui.theme.OrbTheme;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * Anggota 1: popover menu vertikal khusus ikon (star/copy/pencil/eye/download/trash)
 * dengan animasi mulus tanpa kedip saat tombol titik tiga pada item Clipboard/Dropper diklik.
 */
public final class ItemActionMenu {
    public record ActionSpec(
            String iconName,
            String tooltip,
            boolean highlightGold,
            boolean dangerHover,
            Runnable action
    ) {
    }

    private ItemActionMenu() {
    }

    public static void showAt(JComponent anchor, boolean dark, List<ActionSpec> actions) {
        JPanel listPanel = new JPanel();
        listPanel.setOpaque(false);
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));

        final FloatingPopover[] holder = new FloatingPopover[1];
        for (int i = 0; i < actions.size(); i++) {
            ActionSpec spec = actions.get(i);
            listPanel.add(createActionButton(spec, dark, () -> {
                if (holder[0] != null) {
                    holder[0].closeImmediately();
                }
                if (spec.action() != null) {
                    spec.action().run();
                }
            }));
            if (i < actions.size() - 1) {
                listPanel.add(Box.createVerticalStrut(2));
            }
        }
        holder[0] = FloatingPopover.show(anchor, listPanel, dark, true, 4);
    }

    private static JButton createActionButton(ActionSpec spec, boolean dark, Runnable onClick) {
        return new JButton() {
            private boolean hovered;

            {
                setOpaque(false);
                setContentAreaFilled(false);
                setBorderPainted(false);
                setFocusPainted(false);
                setToolTipText(spec.tooltip());
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                Dimension size = new Dimension(30, 30);
                setPreferredSize(size);
                setMinimumSize(size);
                setMaximumSize(size);
                refreshIcon(false);

                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hovered = true;
                        refreshIcon(true);
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        hovered = false;
                        refreshIcon(false);
                        repaint();
                    }
                });
                addActionListener(e -> onClick.run());
            }

            private void refreshIcon(boolean isHovered) {
                Color tint;
                if (spec.dangerHover() && isHovered) {
                    tint = OrbTheme.danger(dark);
                } else if (spec.highlightGold()) {
                    tint = OrbTheme.favorite(dark);
                } else {
                    tint = OrbTheme.textPrimary(dark);
                }
                setIcon(UIKit.icon(spec.iconName(), OrbTheme.ICON_SM, tint));
            }

            @Override
            protected void paintComponent(Graphics g) {
                if (hovered) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(OrbTheme.hoverFill(dark));
                    g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), OrbTheme.RADIUS_SM * 2f, OrbTheme.RADIUS_SM * 2f));
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
    }
}
