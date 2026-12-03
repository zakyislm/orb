package com.orb.ui.components;

import com.orb.ui.theme.OrbTheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.function.Consumer;

/**
 * Anggota 1: tombol dropdown selector Capture (ikon mode + label + ikon Lucide chevron-down)
 * beserta popover animasi mulus tanpa kedip (Fullscreen, Rectangle, Freeform).
 */
public class SelectButton extends JButton {
    public record Option(String id, String label, String iconName) {
    }

    private final boolean dark;
    private final List<Option> options;
    private Option selected;
    private boolean hovered;
    private Consumer<Option> onChange;

    private final JLabel leftIconLabel;
    private final JLabel textLabel;

    public SelectButton(List<Option> options, Option initial, boolean dark) {
        this.options = options;
        this.selected = initial;
        this.dark = dark;

        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
        setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 8));

        this.leftIconLabel = new JLabel();
        this.textLabel = new JLabel();
        this.textLabel.setFont(UIKit.labelFont());
        this.textLabel.setForeground(OrbTheme.textPrimary(dark));
        JLabel chevronLabel = new JLabel(UIKit.icon("chevron-down", OrbTheme.ICON_XS, OrbTheme.textMuted(dark)));

        add(leftIconLabel);
        add(Box.createHorizontalStrut(6));
        add(textLabel);
        add(Box.createHorizontalGlue());
        add(chevronLabel);

        applyOption(initial);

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
        });
        addActionListener(e -> openMenu());
    }

    public Option getSelectedOption() {
        return selected;
    }

    public void setOnChange(Consumer<Option> onChange) {
        this.onChange = onChange;
    }

    private void applyOption(Option option) {
        this.selected = option;
        leftIconLabel.setIcon(UIKit.icon(option.iconName(), OrbTheme.ICON_XS, OrbTheme.textPrimary(dark)));
        textLabel.setText(option.label());
        revalidate();
        repaint();
    }

    private void openMenu() {
        JPanel listPanel = new JPanel();
        listPanel.setOpaque(false);
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));

        final FloatingPopover[] holder = new FloatingPopover[1];
        for (int i = 0; i < options.size(); i++) {
            Option opt = options.get(i);
            boolean isActive = opt.id().equals(selected.id());
            listPanel.add(createOptionRow(opt, isActive, () -> {
                if (holder[0] != null) {
                    holder[0].dismiss();
                }
                applyOption(opt);
                if (onChange != null) {
                    onChange.accept(opt);
                }
            }));
            if (i < options.size() - 1) {
                listPanel.add(Box.createVerticalStrut(2));
            }
        }
        holder[0] = FloatingPopover.show(this, listPanel, dark, false, 4);
    }

    private JComponent createOptionRow(Option opt, boolean active, Runnable onClick) {
        JPanel row = new JPanel(new BorderLayout(8, 0)) {
            private boolean rowHover;

            {
                setOpaque(false);
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                Dimension size = new Dimension(128, 30);
                setPreferredSize(size);
                setMinimumSize(size);
                setMaximumSize(size);

                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        rowHover = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        rowHover = false;
                        repaint();
                    }

                    @Override
                    public void mouseClicked(MouseEvent e) {
                        onClick.run();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                if (active || rowHover) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(active ? OrbTheme.activeFill(dark) : OrbTheme.hoverFill(dark));
                    g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), OrbTheme.RADIUS_SM * 2f, OrbTheme.RADIUS_SM * 2f));
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.add(new JLabel(UIKit.icon(opt.iconName(), OrbTheme.ICON_XS, OrbTheme.textPrimary(dark))));
        left.add(Box.createHorizontalStrut(8));
        JLabel lbl = new JLabel(opt.label());
        lbl.setFont(UIKit.labelFont());
        lbl.setForeground(OrbTheme.textPrimary(dark));
        left.add(lbl);
        row.add(left, BorderLayout.WEST);

        if (active) {
            row.add(new JLabel(UIKit.icon("check", OrbTheme.ICON_XS, OrbTheme.textPrimary(dark))), BorderLayout.EAST);
        }
        return row;
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(136, 32);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, OrbTheme.RADIUS_SM * 2f, OrbTheme.RADIUS_SM * 2f);
        g2.setColor(hovered ? OrbTheme.hoverFill(dark) : OrbTheme.surfaceCard(dark));
        g2.fill(shape);
        g2.setColor(OrbTheme.divider(dark));
        g2.setStroke(new BasicStroke(1f));
        g2.draw(shape);
        g2.dispose();
        super.paintComponent(g);
    }
}
