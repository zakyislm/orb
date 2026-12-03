package com.orb.ui.panels;

import com.orb.core.settings.AppSettings;
import com.orb.core.utils.NotificationHelper;
import com.orb.features.screenshot.exception.CaptureFailedException;
import com.orb.features.screenshot.model.ScreenshotRecord;
import com.orb.features.screenshot.service.CaptureMode;
import com.orb.features.screenshot.service.FreeformCapture;
import com.orb.features.screenshot.service.FullscreenCapture;
import com.orb.features.screenshot.service.RegionCapture;
import com.orb.features.screenshot.service.ScreenshotService;
import com.orb.ui.components.SelectButton;
import com.orb.ui.components.UIKit;
import com.orb.ui.theme.OrbTheme;
import com.orb.ui.theme.ThemeManager;

import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Anggota 1 & 2: panel Capture solid (Ready state dengan dropdown Fullscreen / Rectangle / Freeform,
 * serta Preview & Markup state dengan alat Brush, PDF-style Text Highlight, Text note, Undo,
 * Copy (Ctrl+C), dan Save As (Ctrl+S) pada resolusi penuh tanpa border kartu UI).
 */
public class CapturePanel extends JPanel {
    private enum Tool { NONE, BRUSH, HIGHLIGHT, TEXT }

    private static final class MarkupItem {
        final Tool tool;
        final Color color;
        final float strokeWidth;
        final List<Point> points = new ArrayList<>();
        String text;

        MarkupItem(Tool tool, Color color, float strokeWidth) {
            this.tool = tool;
            this.color = color;
            this.strokeWidth = strokeWidth;
        }
    }

    private final ScreenshotService service;
    private final AppSettings settings;
    private final boolean dark;

    private final JPanel host;
    private final SelectButton modeSelect;
    private ScreenshotRecord activeRecord;
    private MarkupCanvas activeCanvas;
    private Path lastSaveDirectory;
    private Tool activeTool = Tool.BRUSH;
    private final List<MarkupItem> markups = new ArrayList<>();

    public CapturePanel(ScreenshotService service, AppSettings settings) {
        this.service = service;
        this.settings = settings;
        this.dark = ThemeManager.isDarkMode();
        this.lastSaveDirectory = resolveInitialSaveDirectory();

        setOpaque(false);
        setLayout(new BorderLayout());

        List<SelectButton.Option> modes = List.of(
                new SelectButton.Option("fullscreen", "Fullscreen", "fullscreen"),
                new SelectButton.Option("rectangle", "Rectangle", "square-dashed"),
                new SelectButton.Option("freeform", "Freeform", "lasso")
        );
        this.modeSelect = new SelectButton(modes, modes.get(0), dark);

        this.host = new JPanel(new BorderLayout());
        this.host.setOpaque(false);
        add(host, BorderLayout.CENTER);

        registerKeyboardShortcuts();
        showReadyView();
    }

    private Path resolveInitialSaveDirectory() {
        if (settings != null && settings.getScreenshotFolderPath() != null) {
            return settings.getScreenshotFolderPath();
        }
        return Path.of(System.getProperty("user.home"), "Pictures", "OrbScreenshots");
    }

    private void registerKeyboardShortcuts() {
        InputMap inputMap = getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = getActionMap();

        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_C, InputEvent.CTRL_DOWN_MASK), "capture.copy");
        actionMap.put("capture.copy", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (activeCanvas != null && activeRecord != null) {
                    handleCopyAnnotated(activeCanvas);
                }
            }
        });

        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK), "capture.save");
        actionMap.put("capture.save", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (activeCanvas != null && activeRecord != null) {
                    handleSaveAnnotated(activeCanvas);
                }
            }
        });
    }

    private void showReadyView() {
        this.activeCanvas = null;
        host.removeAll();
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(
                OrbTheme.SPACE_LG, OrbTheme.SPACE_LG, OrbTheme.SPACE_LG, OrbTheme.SPACE_LG));

        UIKit.RoundedPanel dashed = new UIKit.RoundedPanel(
                OrbTheme.RADIUS_MD, OrbTheme.surfaceCard(dark), OrbTheme.divider(dark));
        dashed.setDashedBorder(true);
        dashed.setLayout(new BoxLayout(dashed, BoxLayout.Y_AXIS));
        dashed.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        dashed.setPreferredSize(new Dimension(328, 176));
        dashed.setMaximumSize(new Dimension(Integer.MAX_VALUE, 176));
        dashed.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel icon = new JLabel(UIKit.icon("scan-square", 28, OrbTheme.textMuted(dark)));
        icon.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel hint = UIKit.createMutedLabel("Choose a mode and capture your screen", dark);
        hint.setAlignmentX(Component.CENTER_ALIGNMENT);

        dashed.add(Box.createVerticalGlue());
        dashed.add(icon);
        dashed.add(Box.createVerticalStrut(10));
        dashed.add(hint);
        dashed.add(Box.createVerticalGlue());

        JPanel controls = new JPanel();
        controls.setOpaque(false);
        controls.setLayout(new BoxLayout(controls, BoxLayout.X_AXIS));
        controls.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton captureBtn = UIKit.createPrimaryButton("Capture", dark);
        captureBtn.addActionListener(e -> triggerCapture());

        controls.add(modeSelect);
        controls.add(Box.createHorizontalStrut(OrbTheme.SPACE_SM));
        controls.add(captureBtn);

        body.add(dashed);
        body.add(Box.createVerticalStrut(OrbTheme.SPACE_MD));
        body.add(controls);

        host.add(body, BorderLayout.CENTER);
        resizeOwnerModal(360);
        host.revalidate();
        host.repaint();
    }

    private void triggerCapture() {
        CaptureMode mode = switch (modeSelect.getSelectedOption().id()) {
            case "rectangle" -> new RegionCapture();
            case "freeform" -> new FreeformCapture();
            default -> new FullscreenCapture();
        };

        Window owner = SwingUtilities.getWindowAncestor(this);
        if (owner != null) {
            owner.setVisible(false);
        }

        SwingUtilities.invokeLater(() -> {
            try {
                ScreenshotRecord record = service.executeCapture(mode);
                this.activeRecord = record;
                this.markups.clear();
                showPreviewAndMarkupView();
                NotificationHelper.showSuccess(this, "Screenshot Captured", record.getResolutionLabel() + " px");
            } catch (CaptureFailedException ex) {
                NotificationHelper.showError(this, "Capture Failed", ex.getMessage());
            } catch (UnsupportedOperationException ex) {
                NotificationHelper.showWarning(this, "Service Pending", ex.getMessage());
            } finally {
                if (owner != null) {
                    owner.setVisible(true);
                    owner.toFront();
                }
            }
        });
    }

    private void showPreviewAndMarkupView() {
        host.removeAll();
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(
                OrbTheme.SPACE_LG, OrbTheme.SPACE_LG, OrbTheme.SPACE_LG, OrbTheme.SPACE_LG));

        MarkupCanvas canvas = new MarkupCanvas(activeRecord.getImage());
        canvas.setAlignmentX(Component.CENTER_ALIGNMENT);
        this.activeCanvas = canvas;

        UIKit.RoundedPanel toolbar = new UIKit.RoundedPanel(
                OrbTheme.RADIUS_MD, OrbTheme.surfaceCard(dark), OrbTheme.divider(dark));
        toolbar.setLayout(new BoxLayout(toolbar, BoxLayout.X_AXIS));
        toolbar.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        toolbar.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton brushBtn = UIKit.createIconButton("brush", OrbTheme.ICON_SM, 28, dark, false);
        brushBtn.setToolTipText("Brush");
        brushBtn.addActionListener(e -> activeTool = Tool.BRUSH);

        JButton hiBtn = UIKit.createIconButton("highlighter", OrbTheme.ICON_SM, 28, dark, false);
        hiBtn.setToolTipText("Highlight");
        hiBtn.addActionListener(e -> activeTool = Tool.HIGHLIGHT);

        JButton textBtn = UIKit.createIconButton("type", OrbTheme.ICON_SM, 28, dark, false);
        textBtn.setToolTipText("Text");
        textBtn.addActionListener(e -> activeTool = Tool.TEXT);

        JButton undoBtn = UIKit.createIconButton("rotate-ccw", OrbTheme.ICON_SM, 28, dark, true);
        undoBtn.setToolTipText("Undo");
        undoBtn.addActionListener(e -> {
            if (!markups.isEmpty()) {
                markups.remove(markups.size() - 1);
                canvas.repaint();
            }
        });

        JButton copyBtn = UIKit.createIconButton("copy", OrbTheme.ICON_SM, 28, dark, false);
        copyBtn.setToolTipText("Copy (Ctrl+C)");
        copyBtn.addActionListener(e -> handleCopyAnnotated(canvas));

        JButton saveBtn = UIKit.createIconButton("save", OrbTheme.ICON_SM, 28, dark, false);
        saveBtn.setToolTipText("Save As (Ctrl+S)");
        saveBtn.addActionListener(e -> handleSaveAnnotated(canvas));

        toolbar.add(brushBtn);
        toolbar.add(Box.createHorizontalStrut(4));
        toolbar.add(hiBtn);
        toolbar.add(Box.createHorizontalStrut(4));
        toolbar.add(textBtn);
        toolbar.add(Box.createHorizontalStrut(6));
        toolbar.add(undoBtn);
        toolbar.add(Box.createHorizontalStrut(8));
        toolbar.add(copyBtn);
        toolbar.add(Box.createHorizontalStrut(4));
        toolbar.add(saveBtn);

        body.add(canvas);
        body.add(Box.createVerticalStrut(OrbTheme.SPACE_MD));
        body.add(toolbar);

        host.add(body, BorderLayout.CENTER);
        resizeOwnerModal(500);

        SwingUtilities.invokeLater(() -> {
            Window owner = SwingUtilities.getWindowAncestor(this);
            if (owner != null) {
                owner.toFront();
                owner.requestFocus();
            }
            canvas.requestFocusInWindow();
        });

        host.revalidate();
        host.repaint();
    }

    private void handleCopyAnnotated(MarkupCanvas canvas) {
        if (activeRecord == null) {
            return;
        }
        try {
            ScreenshotRecord annotated = new ScreenshotRecord(activeRecord.getModeName(), canvas.renderComposite());
            service.copyToClipboard(annotated);
            NotificationHelper.showInfo(this, "Copied to Clipboard", annotated.getResolutionLabel() + " px ready to paste");
        } catch (CaptureFailedException ex) {
            NotificationHelper.showError(this, "Copy Failed", ex.getMessage());
        } catch (UnsupportedOperationException ex) {
            NotificationHelper.showWarning(this, "Service Pending", ex.getMessage());
        }
    }

    private void handleSaveAnnotated(MarkupCanvas canvas) {
        if (activeRecord == null) {
            return;
        }
        try {
            Files.createDirectories(lastSaveDirectory);
        } catch (IOException ignored) {
            // Fallback tetap menggunakan direktori default jika pembuatan awal gagal
        }

        JFileChooser folderChooser = new JFileChooser(lastSaveDirectory.toFile());
        folderChooser.setDialogTitle("Choose Screenshot Destination Folder");
        folderChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        folderChooser.setAcceptAllFileFilterUsed(false);
        folderChooser.setSelectedFile(lastSaveDirectory.toFile());

        int decision = folderChooser.showSaveDialog(this);
        if (decision != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File chosenDir = folderChooser.getSelectedFile() != null
                ? folderChooser.getSelectedFile()
                : folderChooser.getCurrentDirectory();
        Path targetFolder = (chosenDir != null) ? chosenDir.toPath() : lastSaveDirectory;
        this.lastSaveDirectory = targetFolder;

        try {
            ScreenshotRecord annotated = new ScreenshotRecord(activeRecord.getModeName(), canvas.renderComposite());
            Path saved = service.saveToFile(annotated, targetFolder);
            NotificationHelper.showSuccess(this, "Screenshot Saved", saved.toString());
        } catch (CaptureFailedException ex) {
            NotificationHelper.showError(this, "Save Failed", ex.getMessage());
        } catch (UnsupportedOperationException ex) {
            NotificationHelper.showWarning(this, "Service Pending", ex.getMessage());
        }
    }

    private void resizeOwnerModal(int innerWidth) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        if (owner != null) {
            owner.pack();
            owner.setSize(innerWidth, owner.getHeight());
        }
    }

    /**
     * Kanvas markup interaktif dengan pratinjau kartu UI dan ekspor resolusi asli 1:1 tanpa border.
     */
    private final class MarkupCanvas extends JPanel {
        private final BufferedImage baseImage;
        private MarkupItem currentStroke;

        MarkupCanvas(BufferedImage baseImage) {
            this.baseImage = baseImage;
            setOpaque(false);
            setFocusable(true);
            setPreferredSize(new Dimension(468, 220));
            setMaximumSize(new Dimension(468, 220));
            setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));

            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (activeTool == Tool.TEXT) {
                        String note = JOptionPane.showInputDialog(MarkupCanvas.this, "Annotation text:", "Add Text", JOptionPane.PLAIN_MESSAGE);
                        if (note != null && !note.isBlank()) {
                            MarkupItem item = new MarkupItem(Tool.TEXT, OrbTheme.danger(dark), 1f);
                            item.points.add(e.getPoint());
                            item.text = note.trim();
                            markups.add(item);
                            repaint();
                        }
                        return;
                    }
                    if (activeTool == Tool.BRUSH || activeTool == Tool.HIGHLIGHT) {
                        Color c = activeTool == Tool.HIGHLIGHT
                                ? new Color(250, 204, 21, 115)
                                : OrbTheme.danger(dark);
                        float stroke = activeTool == Tool.HIGHLIGHT ? 14f : 2.5f;
                        currentStroke = new MarkupItem(activeTool, c, stroke);
                        currentStroke.points.add(e.getPoint());
                        markups.add(currentStroke);
                        repaint();
                    }
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (currentStroke != null) {
                        currentStroke.points.add(e.getPoint());
                        repaint();
                    }
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    currentStroke = null;
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        BufferedImage renderComposite() {
            int previewW = Math.max(1, getWidth());
            int previewH = Math.max(1, getHeight());
            int fullW = baseImage != null ? baseImage.getWidth() : previewW;
            int fullH = baseImage != null ? baseImage.getHeight() : previewH;

            BufferedImage out = new BufferedImage(fullW, fullH, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = out.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            if (baseImage != null) {
                g2.drawImage(baseImage, 0, 0, fullW, fullH, null);
            }

            double scaleX = (double) fullW / previewW;
            double scaleY = (double) fullH / previewH;
            renderMarkups(g2, scaleX, scaleY);

            g2.dispose();
            return out;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            int w = getWidth();
            int h = getHeight();

            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            RoundRectangle2D clip = new RoundRectangle2D.Float(0, 0, w, h, OrbTheme.RADIUS_MD * 2f, OrbTheme.RADIUS_MD * 2f);
            g2.setClip(clip);
            g2.setColor(OrbTheme.surfaceCard(dark));
            g2.fill(clip);

            if (baseImage != null) {
                g2.drawImage(baseImage, 0, 0, w, h, null);
            }

            renderMarkups(g2, 1.0, 1.0);

            g2.setClip(null);
            g2.setColor(OrbTheme.divider(dark));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, OrbTheme.RADIUS_MD * 2f, OrbTheme.RADIUS_MD * 2f));
            g2.dispose();
        }

        private void renderMarkups(Graphics2D g2, double scaleX, double scaleY) {
            double strokeScale = (scaleX + scaleY) / 2.0;

            for (MarkupItem m : markups) {
                g2.setColor(m.color);
                if (m.tool == Tool.TEXT && !m.points.isEmpty() && m.text != null) {
                    Point pt = m.points.get(0);
                    float sx = (float) (pt.x * scaleX);
                    float sy = (float) (pt.y * scaleY);

                    Font baseFont = UIKit.labelFont();
                    Font scaledFont = baseFont.deriveFont((float) (baseFont.getSize2D() * strokeScale));
                    g2.setFont(scaledFont);

                    float padX = (float) (6 * strokeScale);
                    float boxTop = (float) (sy - 16 * strokeScale);
                    float boxH = (float) (22 * strokeScale);
                    float boxW = g2.getFontMetrics().stringWidth(m.text) + (padX * 2f);
                    float arc = (float) (12 * strokeScale);

                    g2.setColor(OrbTheme.surfaceModal(dark));
                    g2.fill(new RoundRectangle2D.Float(sx, boxTop, boxW, boxH, arc, arc));
                    g2.setColor(OrbTheme.borderModal(dark));
                    g2.setStroke(new BasicStroke((float) Math.max(1.0, strokeScale)));
                    g2.draw(new RoundRectangle2D.Float(sx, boxTop, boxW, boxH, arc, arc));
                    g2.setColor(OrbTheme.textPrimary(dark));
                    g2.drawString(m.text, sx + padX, (float) (sy - strokeScale));
                } else if (m.points.size() > 1) {
                    int cap = m.tool == Tool.HIGHLIGHT ? BasicStroke.CAP_BUTT : BasicStroke.CAP_ROUND;
                    g2.setStroke(new BasicStroke((float) (m.strokeWidth * strokeScale), cap, BasicStroke.JOIN_ROUND));
                    Path2D path = new Path2D.Float();
                    Point p0 = m.points.get(0);
                    path.moveTo(p0.x * scaleX, p0.y * scaleY);
                    for (int i = 1; i < m.points.size(); i++) {
                        Point p = m.points.get(i);
                        path.lineTo(p.x * scaleX, p.y * scaleY);
                    }
                    g2.draw(path);
                }
            }
        }
    }
}