package com.orb.ui.components;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import com.formdev.flatlaf.fonts.inter.FlatInterFont;
import com.orb.ui.theme.OrbTheme;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Anggota 1: kumpulan factory font Segoe UI, loader ikon Lucide SVG, dan komponen dasar
 * solid monochrome (tombol Primary/Secondary/Ghost/Icon, card, dan input field).
 */
public final class UIKit {
    private static final String ICON_BASE_PATH = "icons/lucide/";

    private UIKit() {
    }

    private static Font uiFont(boolean semiBold, float size) {
        String family = semiBold ? FlatInterFont.FAMILY_SEMIBOLD : FlatInterFont.FAMILY;
        Font font = new Font(family, Font.PLAIN, Math.round(size));
        if (!"Dialog".equalsIgnoreCase(font.getFamily())) {
            return font.deriveFont(size);
        }
        String fallback = semiBold ? "Segoe UI Semibold" : "Segoe UI";
        return new Font(fallback, Font.PLAIN, Math.round(size)).deriveFont(size);
    }

    public static Font headingFont() {
        return uiFont(true, 15f);
    }

    public static Font sectionFont() {
        return uiFont(true, 13f);
    }

    public static Font labelFont() {
        return uiFont(true, 12f);
    }

    public static Font dockLabelFont() {
        return uiFont(true, 11.5f);
    }

    public static Font bodyFont() {
        return uiFont(false, 13f);
    }

    public static Font captionFont() {
        return uiFont(false, 11f);
    }

    public static Font monoFont() {
        return new Font("Consolas", Font.PLAIN, 12);
    }

    public static Font emojiFont() {
        return new Font("Segoe UI Emoji", Font.PLAIN, 17);
    }

    public static Font symbolFont() {
        return new Font("Segoe UI Symbol", Font.PLAIN, 15);
    }

    public static Font kaomojiFont() {
        return uiFont(false, 12f);
    }

    /**
     * Universal glyph font resolver: memilih font pertama dalam rantai fallback Windows
     * yang benar-benar memiliki seluruh glyph pada teks (canDisplayUpTo == -1) agar
     * tidak pernah muncul kotak tofu (▯).
     */
    public static Font resolveSymbolFont(String text, Font preferred) {
        Font[] chain = new Font[]{
                preferred,
                new Font("Segoe UI Symbol", Font.PLAIN, preferred.getSize()),
                new Font("Segoe UI", Font.PLAIN, preferred.getSize()),
                new Font("Cambria Math", Font.PLAIN, preferred.getSize()),
                new Font("Segoe UI Emoji", Font.PLAIN, preferred.getSize()),
                new Font(Font.SANS_SERIF, Font.PLAIN, preferred.getSize())
        };
        for (Font candidate : chain) {
            if (candidate != null && candidate.canDisplayUpTo(text) == -1) {
                return candidate;
            }
        }
        return preferred;
    }

    private static List<Image> cachedAppIcons;

    /**
     * Memuat daftar ikon aplikasi Orb multi-ukuran (16, 24, 32, 48, 64, 128, 256 px)
     * untuk taskbar, Alt+Tab, dan seluruh jendela modal.
     */
    public static List<Image> appIcons() {
        if (cachedAppIcons != null) {
            return cachedAppIcons;
        }
        URL url = UIKit.class.getClassLoader().getResource("icons/orb-icon.png");
        if (url == null) {
            cachedAppIcons = Collections.emptyList();
            return cachedAppIcons;
        }
        try {
            BufferedImage base = ImageIO.read(url);
            if (base == null) {
                cachedAppIcons = Collections.emptyList();
                return cachedAppIcons;
            }
            int[] sizes = {16, 24, 32, 48, 64, 128, 256};
            List<Image> list = new ArrayList<>(sizes.length);
            for (int s : sizes) {
                if (s == base.getWidth() && s == base.getHeight()) {
                    list.add(base);
                } else {
                    BufferedImage scaled = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g2 = scaled.createGraphics();
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.drawImage(base, 0, 0, s, s, null);
                    g2.dispose();
                    list.add(scaled);
                }
            }
            cachedAppIcons = Collections.unmodifiableList(list);
        } catch (IOException ex) {
            cachedAppIcons = Collections.emptyList();
        }
        return cachedAppIcons;
    }

    /**
     * Memuat ikon Lucide SVG dari resources/icons/lucide/ dan mewarnai stroke sesuai tema.
     */
    public static Icon icon(String iconName, int size, Color tintColor) {
        String safeName = (iconName == null || iconName.isBlank()) ? "sparkles" : iconName.trim();
        String resourcePath = ICON_BASE_PATH + safeName + ".svg";
        URL url = UIKit.class.getClassLoader().getResource(resourcePath);
        if (url == null) {
            url = UIKit.class.getClassLoader().getResource(ICON_BASE_PATH + "sparkles.svg");
        }
        if (url == null) {
            return null;
        }
        FlatSVGIcon svg = new FlatSVGIcon(url).derive(size, size);
        if (tintColor != null) {
            svg.setColorFilter(new FlatSVGIcon.ColorFilter(c -> tintColor));
        }
        return svg;
    }

    public static JButton createPrimaryButton(String text, boolean dark) {
        return new SolidButton(text, SolidButton.Style.PRIMARY, dark);
    }

    public static JButton createSecondaryButton(String text, boolean dark) {
        return new SolidButton(text, SolidButton.Style.SECONDARY, dark);
    }

    public static JButton createGhostButton(String text, boolean dark) {
        return new SolidButton(text, SolidButton.Style.GHOST, dark);
    }

    public static JButton createIconButton(String iconName, int iconSize, int buttonSize, boolean dark, boolean mutedDefault) {
        return new IconOnlyButton(iconName, iconSize, buttonSize, dark, mutedDefault, false);
    }

    public static JButton createDangerIconButton(String iconName, int iconSize, int buttonSize, boolean dark) {
        return new IconOnlyButton(iconName, iconSize, buttonSize, dark, true, true);
    }

    public static JLabel createSectionLabel(String text, boolean dark) {
        JLabel label = new JLabel(text);
        label.setFont(sectionFont());
        label.setForeground(OrbTheme.textPrimary(dark));
        return label;
    }

    public static JLabel createBodyLabel(String text, boolean dark) {
        JLabel label = new JLabel(text);
        label.setFont(bodyFont());
        label.setForeground(OrbTheme.textPrimary(dark));
        return label;
    }

    public static JLabel createMutedLabel(String text, boolean dark) {
        JLabel label = new JLabel(text);
        label.setFont(captionFont());
        label.setForeground(OrbTheme.textMuted(dark));
        return label;
    }

    /**
     * Panel kotak solid dengan sudut membulat dan border 1px yang rapi.
     */
    public static class RoundedPanel extends JPanel {
        private final int radius;
        private Color fillColor;
        private Color borderColor;
        private boolean dashedBorder;

        public RoundedPanel(int radius, Color fillColor, Color borderColor) {
            this.radius = radius;
            this.fillColor = fillColor;
            this.borderColor = borderColor;
            setOpaque(false);
        }

        public void setFillColor(Color fillColor) {
            this.fillColor = fillColor;
            repaint();
        }

        public void setBorderColor(Color borderColor) {
            this.borderColor = borderColor;
            repaint();
        }

        public void setDashedBorder(boolean dashedBorder) {
            this.dashedBorder = dashedBorder;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, radius * 2f, radius * 2f);
            if (fillColor != null) {
                g2.setColor(fillColor);
                g2.fill(shape);
            }
            if (borderColor != null) {
                g2.setColor(borderColor);
                if (dashedBorder) {
                    g2.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0f, new float[]{5f, 5f}, 0f));
                } else {
                    g2.setStroke(new BasicStroke(1f));
                }
                g2.draw(shape);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Input teks solid dengan border fokus, state error merah, dan placeholder bersih.
     */
    public static class RoundedTextField extends JTextField {
        private final boolean dark;
        private final String placeholder;
        private boolean focused;
        private boolean error;

        public RoundedTextField(String placeholder, boolean dark) {
            this.placeholder = placeholder;
            this.dark = dark;
            setOpaque(false);
            setFont(bodyFont());
            setForeground(OrbTheme.textPrimary(dark));
            setCaretColor(OrbTheme.textPrimary(dark));
            setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            setPreferredSize(new Dimension(60, 34));
            setMinimumSize(new Dimension(48, 34));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));

            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    focused = true;
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    focused = false;
                    repaint();
                }
            });
        }

        public void setError(boolean error) {
            this.error = error;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, OrbTheme.RADIUS_SM * 2f, OrbTheme.RADIUS_SM * 2f);
            g2.setColor(OrbTheme.surfaceInput(dark));
            g2.fill(shape);

            Color stroke = error ? OrbTheme.danger(dark)
                    : (focused ? OrbTheme.focusRing(dark) : OrbTheme.divider(dark));
            g2.setColor(stroke);
            g2.setStroke(new BasicStroke(focused || error ? 1.5f : 1f));
            g2.draw(shape);
            g2.dispose();

            super.paintComponent(g);

            if (getText().isEmpty() && placeholder != null && !placeholder.isEmpty()) {
                Graphics2D gp = (Graphics2D) g.create();
                gp.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                gp.setFont(getFont());
                gp.setColor(OrbTheme.textMuted(dark));
                Insets ins = getInsets();
                int y = (getHeight() + gp.getFontMetrics().getAscent() - gp.getFontMetrics().getDescent()) / 2;
                gp.drawString(placeholder, ins.left, y);
                gp.dispose();
            }
        }
    }

    /**
     * Tombol solid 1 kata (tinggi 32px, radius 8px) dengan varian Primary, Secondary, dan Ghost.
     */
    private static final class SolidButton extends JButton {
        enum Style { PRIMARY, SECONDARY, GHOST }

        private final Style style;
        private final boolean dark;
        private boolean hovered;
        private boolean pressed;

        SolidButton(String text, Style style, boolean dark) {
            super(text);
            this.style = style;
            this.dark = dark;
            setFont(labelFont());
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 14));
            setForeground(style == Style.PRIMARY ? OrbTheme.primaryButtonFg(dark) : OrbTheme.textPrimary(dark));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    pressed = false;
                    repaint();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    pressed = true;
                    repaint();
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    pressed = false;
                    repaint();
                }
            });
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(Math.max(60, d.width), 32);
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
            int w = getWidth();
            int h = getHeight();
            RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, OrbTheme.RADIUS_SM * 2f, OrbTheme.RADIUS_SM * 2f);

            Color bg = null;
            Color border = null;
            if (style == Style.PRIMARY) {
                bg = hovered || pressed ? OrbTheme.primaryButtonHover(dark) : OrbTheme.primaryButtonBg(dark);
            } else if (style == Style.SECONDARY) {
                bg = pressed ? OrbTheme.activeFill(dark) : (hovered ? OrbTheme.hoverFill(dark) : OrbTheme.surfaceCard(dark));
                border = OrbTheme.divider(dark);
            } else {
                bg = pressed ? OrbTheme.activeFill(dark) : (hovered ? OrbTheme.hoverFill(dark) : null);
            }

            if (bg != null) {
                g2.setColor(bg);
                g2.fill(shape);
            }
            if (border != null) {
                g2.setColor(border);
                g2.setStroke(new BasicStroke(1f));
                g2.draw(shape);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Tombol ikon 28x28 tanpa bingkai tetap, halus saat idle dan tampil bersih saat hover.
     */
    private static final class IconOnlyButton extends JButton {
        private final String iconName;
        private final int iconSize;
        private final int buttonSize;
        private final boolean dark;
        private final boolean mutedDefault;
        private final boolean dangerHover;
        private boolean hovered;

        IconOnlyButton(String iconName, int iconSize, int buttonSize, boolean dark, boolean mutedDefault, boolean dangerHover) {
            this.iconName = iconName;
            this.iconSize = iconSize;
            this.buttonSize = buttonSize;
            this.dark = dark;
            this.mutedDefault = mutedDefault;
            this.dangerHover = dangerHover;

            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(buttonSize, buttonSize));
            setMinimumSize(new Dimension(buttonSize, buttonSize));
            setMaximumSize(new Dimension(buttonSize, buttonSize));
            refreshIcon();

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    refreshIcon();
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    refreshIcon();
                    repaint();
                }
            });
        }

        @Override
        public void setSelected(boolean selected) {
            super.setSelected(selected);
            refreshIcon();
            repaint();
        }

        private void refreshIcon() {
            Color tint;
            if (isSelected()) {
                tint = OrbTheme.primaryButtonFg(dark);
            } else if (hovered && dangerHover) {
                tint = OrbTheme.danger(dark);
            } else if (hovered || !mutedDefault) {
                tint = OrbTheme.textPrimary(dark);
            } else {
                tint = OrbTheme.textMuted(dark);
            }
            setIcon(UIKit.icon(iconName, iconSize, tint));
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (isSelected() || hovered) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(isSelected() ? OrbTheme.primaryButtonBg(dark) : OrbTheme.hoverFill(dark));
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), OrbTheme.RADIUS_SM * 2f, OrbTheme.RADIUS_SM * 2f));
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }
}
