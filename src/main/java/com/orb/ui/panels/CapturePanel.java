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
import com.orb.ui.components.FloatingPopover;
import com.orb.ui.components.NativeFilePicker;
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
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Anggota 1 & 2: panel Capture solid (Ready state dengan dropdown Fullscreen / Rectangle / Freeform,
 * serta Preview & Markup state dengan alat Brush, Highlight, inline Text, Undo,
 * zoom/pan tersembunyi (Ctrl+Scroll, Shift+Scroll, Ctrl+Drag), Copy (Ctrl+C), Save (Ctrl+S),
 * dan Save As (Ctrl+Shift+S) pada resolusi penuh tanpa border kartu UI).
 */
public class CapturePanel extends JPanel {
    private enum Tool { NONE, BRUSH, HIGHLIGHT, TEXT }

    /**
     * Seluruh titik markup disimpan pada koordinat piksel asli gambar (image space)
     * agar tetap presisi 1:1 saat di-zoom, di-pan, maupun diekspor pada resolusi penuh.
     */
    private static final class MarkupItem {
        final Tool tool;
        final Color color;
        final float strokeWidthInImagePx;
        final List<Point2D.Double> points = new ArrayList<>();
        String text;

        MarkupItem(Tool tool, Color color, float strokeWidthInImagePx) {
            this.tool = tool;
            this.color = color;
            this.strokeWidthInImagePx = strokeWidthInImagePx;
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
    private JButton brushBtn;
    private JButton hiBtn;
    private JButton textBtn;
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
                if (isTypingInTextField()) {
                    return;
                }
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
                    handleQuickSave(activeCanvas);
                }
            }
        });

        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK), "capture.saveAs");
        actionMap.put("capture.saveAs", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (activeCanvas != null && activeRecord != null) {
                    handleSaveAs(activeCanvas);
                }
            }
        });

        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK), "capture.undo");
        actionMap.put("capture.undo", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (isTypingInTextField()) {
                    return;
                }
                if (activeCanvas != null && !markups.isEmpty()) {
                    markups.remove(markups.size() - 1);
                    activeCanvas.repaint();
                }
            }
        });

        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_0, InputEvent.CTRL_DOWN_MASK), "capture.resetZoom");
        actionMap.put("capture.resetZoom", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (activeCanvas != null) {
                    activeCanvas.resetZoom();
                }
            }
        });
    }

    private boolean isTypingInTextField() {
        Component focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        return focusOwner instanceof JTextComponent;
    }

    private void showReadyView() {
        this.activeCanvas = null;
        this.brushBtn = null;
        this.hiBtn = null;
        this.textBtn = null;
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
        resizeOwnerModal(360, false);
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

        this.brushBtn = UIKit.createIconButton("brush", OrbTheme.ICON_SM, 28, dark, false);
        brushBtn.setToolTipText("Brush");
        brushBtn.addActionListener(e -> selectTool(Tool.BRUSH));

        this.hiBtn = UIKit.createIconButton("highlighter", OrbTheme.ICON_SM, 28, dark, false);
        hiBtn.setToolTipText("Highlight");
        hiBtn.addActionListener(e -> selectTool(Tool.HIGHLIGHT));

        this.textBtn = UIKit.createIconButton("type", OrbTheme.ICON_SM, 28, dark, false);
        textBtn.setToolTipText("Text");
        textBtn.addActionListener(e -> selectTool(Tool.TEXT));

        JButton undoBtn = UIKit.createIconButton("rotate-ccw", OrbTheme.ICON_SM, 28, dark, true);
        undoBtn.setToolTipText("Undo");
        undoBtn.addActionListener(e -> {
            canvas.commitInlineText();
            if (!markups.isEmpty()) {
                markups.remove(markups.size() - 1);
                canvas.repaint();
            }
        });

        JButton copyBtn = UIKit.createIconButton("copy", OrbTheme.ICON_SM, 28, dark, false);
        copyBtn.setToolTipText("Copy");
        copyBtn.addActionListener(e -> handleCopyAnnotated(canvas));

        JButton saveMenuBtn = createSaveDropdownButton(canvas);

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
        toolbar.add(saveMenuBtn);

        selectTool(activeTool == Tool.NONE ? Tool.BRUSH : activeTool);

        body.add(canvas);
        body.add(Box.createVerticalStrut(OrbTheme.SPACE_MD));
        body.add(toolbar);

        host.add(body, BorderLayout.CENTER);
        int modalWidth = canvas.getPreferredSize().width + (OrbTheme.SPACE_LG * 2);
        resizeOwnerModal(modalWidth, true);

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

    private void selectTool(Tool tool) {
        if (activeCanvas != null) {
            activeCanvas.commitInlineText();
        }
        this.activeTool = tool;
        if (brushBtn != null) {
            brushBtn.setSelected(tool == Tool.BRUSH);
        }
        if (hiBtn != null) {
            hiBtn.setSelected(tool == Tool.HIGHLIGHT);
        }
        if (textBtn != null) {
            textBtn.setSelected(tool == Tool.TEXT);
        }
        if (activeCanvas != null) {
            activeCanvas.restoreToolCursor();
        }
    }

    private JButton createSaveDropdownButton(MarkupCanvas canvas) {
        JButton btn = new JButton() {
            private boolean hovered;

            {
                setOpaque(false);
                setContentAreaFilled(false);
                setBorderPainted(false);
                setFocusPainted(false);
                setToolTipText("Save");
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
                setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 5));
                Dimension size = new Dimension(42, 28);
                setPreferredSize(size);
                setMinimumSize(size);
                setMaximumSize(size);

                add(new JLabel(UIKit.icon("save", OrbTheme.ICON_SM, OrbTheme.textPrimary(dark))));
                add(Box.createHorizontalStrut(3));
                add(new JLabel(UIKit.icon("chevron-down", 12, OrbTheme.textMuted(dark))));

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
        btn.addActionListener(e -> showSaveMenu(btn, canvas));
        return btn;
    }

    private void showSaveMenu(JComponent anchor, MarkupCanvas canvas) {
        JPanel listPanel = new JPanel();
        listPanel.setOpaque(false);
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));

        final FloatingPopover[] holder = new FloatingPopover[1];
        listPanel.add(createSaveMenuRow("save", "Save", () -> {
            if (holder[0] != null) {
                holder[0].closeImmediately();
            }
            handleQuickSave(canvas);
        }));
        listPanel.add(Box.createVerticalStrut(2));
        listPanel.add(createSaveMenuRow("save-plus", "Save As", () -> {
            if (holder[0] != null) {
                holder[0].closeImmediately();
            }
            handleSaveAs(canvas);
        }));

        holder[0] = FloatingPopover.show(anchor, listPanel, dark, true, 6);
    }

    private JComponent createSaveMenuRow(String iconName, String label, Runnable onClick) {
        JPanel row = new JPanel(new BorderLayout(8, 0)) {
            private boolean rowHover;

            {
                setOpaque(false);
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                Dimension size = new Dimension(112, 30);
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
                if (rowHover) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(OrbTheme.hoverFill(dark));
                    g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), OrbTheme.RADIUS_SM * 2f, OrbTheme.RADIUS_SM * 2f));
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.add(new JLabel(UIKit.icon(iconName, OrbTheme.ICON_XS, OrbTheme.textPrimary(dark))));
        left.add(Box.createHorizontalStrut(8));
        JLabel lbl = new JLabel(label);
        lbl.setFont(UIKit.labelFont());
        lbl.setForeground(OrbTheme.textPrimary(dark));
        left.add(lbl);
        row.add(left, BorderLayout.WEST);
        return row;
    }

    private void handleCopyAnnotated(MarkupCanvas canvas) {
        if (activeRecord == null) {
            return;
        }
        canvas.commitInlineText();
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

    private void handleQuickSave(MarkupCanvas canvas) {
        if (activeRecord == null) {
            return;
        }
        canvas.commitInlineText();
        Path targetFolder = resolveInitialSaveDirectory();
        try {
            ScreenshotRecord annotated = new ScreenshotRecord(activeRecord.getModeName(), canvas.renderComposite());
            Path saved = service.saveToFile(annotated, targetFolder);
            NotificationHelper.showSuccess(this, "Screenshot Saved", saved.getFileName().toString());
        } catch (CaptureFailedException ex) {
            NotificationHelper.showError(this, "Save Failed", ex.getMessage());
        } catch (UnsupportedOperationException ex) {
            NotificationHelper.showWarning(this, "Service Pending", ex.getMessage());
        }
    }

    private void handleSaveAs(MarkupCanvas canvas) {
        if (activeRecord == null) {
            return;
        }
        canvas.commitInlineText();
        Path initialDir = lastSaveDirectory != null ? lastSaveDirectory : resolveInitialSaveDirectory();
        try {
            Files.createDirectories(initialDir);
        } catch (IOException ex) {
            System.err.println("[Capture] Unable to prepare initial save folder: " + ex.getMessage());
        }

        String suggestedName = "orb-shot-"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
                + ".png";
        File chosenFile = NativeFilePicker.saveFile(
                this,
                "Save Screenshot As",
                initialDir,
                suggestedName,
                "PNG Image (*.png)|*.png|All Files (*.*)|*.*",
                "png"
        );
        if (chosenFile == null) {
            return;
        }

        Path targetPath = chosenFile.toPath();
        if (targetPath.getParent() != null) {
            this.lastSaveDirectory = targetPath.getParent();
        }

        try {
            ScreenshotRecord annotated = new ScreenshotRecord(activeRecord.getModeName(), canvas.renderComposite());
            Path saved = service.saveToExactFile(annotated, targetPath);
            NotificationHelper.showSuccess(this, "Screenshot Saved", saved.getFileName().toString());
        } catch (CaptureFailedException ex) {
            NotificationHelper.showError(this, "Save Failed", ex.getMessage());
        } catch (UnsupportedOperationException ex) {
            NotificationHelper.showWarning(this, "Service Pending", ex.getMessage());
        }
    }

    private void resizeOwnerModal(int innerWidth, boolean centerOnScreen) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        if (owner == null) {
            return;
        }
        owner.pack();
        int targetW = Math.max(innerWidth, owner.getPreferredSize().width);
        int targetH = owner.getPreferredSize().height;
        owner.setSize(targetW, targetH);

        GraphicsConfiguration gc = owner.getGraphicsConfiguration();
        Rectangle bounds = gc != null ? gc.getBounds() : new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
        Insets insets = gc != null ? Toolkit.getDefaultToolkit().getScreenInsets(gc) : new Insets(0, 0, 0, 0);
        int usableX = bounds.x + insets.left;
        int usableY = bounds.y + insets.top;
        int usableW = bounds.width - insets.left - insets.right;
        int usableH = bounds.height - insets.top - insets.bottom;

        int x = centerOnScreen
                ? usableX + (usableW - targetW) / 2
                : Math.max(usableX + 12, Math.min(owner.getX(), usableX + usableW - targetW - 12));
        int y = centerOnScreen
                ? usableY + (usableH - targetH) / 2
                : Math.max(usableY + 12, Math.min(owner.getY(), usableY + usableH - targetH - 12));
        owner.setLocation(x, y);
    }

    /**
     * Kanvas markup interaktif dengan pratinjau proporsional, inline text editor langsung di kanvas,
     * zoom/pan tersembunyi di dalam viewport (ter-clip rapi tanpa overflow modal),
     * dan ekspor resolusi asli 1:1 tanpa border kartu UI.
     */
    private final class MarkupCanvas extends JPanel {
        private static final double MIN_ZOOM = 1.0;
        private static final double MAX_ZOOM = 5.0;
        private static final double ZOOM_STEP = 1.16;
        private static final double SCROLL_PAN_STEP = 48.0;

        private final BufferedImage baseImage;
        private final int imgW;
        private final int imgH;
        private final double fitScale;

        private double zoom = 1.0;
        private double panX = 0.0;
        private double panY = 0.0;

        private boolean panning;
        private Point lastPanPoint;

        private MarkupItem currentStroke;
        private JTextField inlineField;
        private Point2D.Double inlineImageAnchor;
        private boolean finalizingInline;

        MarkupCanvas(BufferedImage baseImage) {
            this.baseImage = baseImage;
            setOpaque(false);
            setLayout(null);
            setFocusable(true);

            Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
            int maxW = Math.min(820, (int) Math.round(screen.width * 0.72));
            int maxH = Math.min(500, (int) Math.round(screen.height * 0.60));

            this.imgW = baseImage != null ? Math.max(1, baseImage.getWidth()) : 640;
            this.imgH = baseImage != null ? Math.max(1, baseImage.getHeight()) : 380;
            this.fitScale = Math.min(1.0, Math.min((double) maxW / imgW, (double) maxH / imgH));

            int drawW = Math.max(1, (int) Math.round(imgW * fitScale));
            int drawH = Math.max(1, (int) Math.round(imgH * fitScale));
            int canvasW = Math.max(420, drawW);
            int canvasH = Math.max(240, drawH);

            Dimension canvasSize = new Dimension(canvasW, canvasH);
            setPreferredSize(canvasSize);
            setMinimumSize(canvasSize);
            setMaximumSize(canvasSize);
            setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));

            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (e.isControlDown() && zoom > MIN_ZOOM) {
                        commitInlineText();
                        panning = true;
                        lastPanPoint = e.getPoint();
                        setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                        return;
                    }
                    if (activeTool == Tool.TEXT) {
                        commitInlineText();
                        openInlineTextEditor(e.getPoint());
                        return;
                    }
                    commitInlineText();
                    if (activeTool == Tool.BRUSH || activeTool == Tool.HIGHLIGHT) {
                        Color c = activeTool == Tool.HIGHLIGHT
                                ? new Color(250, 204, 21, 115)
                                : OrbTheme.danger(dark);
                        float strokeAt1x = activeTool == Tool.HIGHLIGHT ? 16f : 2.5f;
                        float strokeInImagePx = (float) (strokeAt1x / fitScale);
                        currentStroke = new MarkupItem(activeTool, c, strokeInImagePx);
                        currentStroke.points.add(viewToImage(e.getPoint()));
                        markups.add(currentStroke);
                        repaint();
                    }
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (panning && lastPanPoint != null) {
                        int dx = e.getX() - lastPanPoint.x;
                        int dy = e.getY() - lastPanPoint.y;
                        lastPanPoint = e.getPoint();
                        panX += dx;
                        panY += dy;
                        clampPan();
                        repaint();
                        return;
                    }
                    if (currentStroke != null) {
                        currentStroke.points.add(viewToImage(e.getPoint()));
                        repaint();
                    }
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (panning) {
                        panning = false;
                        lastPanPoint = null;
                        restoreToolCursor();
                    }
                    currentStroke = null;
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);

            addMouseWheelListener(e -> {
                double rotation = e.getPreciseWheelRotation();
                if (rotation == 0.0) {
                    return;
                }
                if (e.isControlDown()) {
                    commitInlineText();
                    double factor = Math.pow(ZOOM_STEP, -rotation);
                    applyZoomAt(zoom * factor, e.getPoint());
                    e.consume();
                } else if (e.isShiftDown() && zoom > MIN_ZOOM) {
                    commitInlineText();
                    // Scroll up -> geser tampilan ke kiri (panX naik), scroll down -> geser ke kanan (panX turun)
                    panX -= rotation * SCROLL_PAN_STEP;
                    clampPan();
                    repaint();
                    e.consume();
                } else if (zoom > MIN_ZOOM) {
                    commitInlineText();
                    panY -= rotation * SCROLL_PAN_STEP;
                    clampPan();
                    repaint();
                    e.consume();
                }
            });
        }

        void restoreToolCursor() {
            setCursor(Cursor.getPredefinedCursor(
                    activeTool == Tool.TEXT ? Cursor.TEXT_CURSOR : Cursor.CROSSHAIR_CURSOR));
        }

        void resetZoom() {
            commitInlineText();
            zoom = MIN_ZOOM;
            panX = 0.0;
            panY = 0.0;
            repaint();
        }

        private double effectiveScale() {
            return fitScale * zoom;
        }

        private double imageOriginX() {
            double scaledW = imgW * effectiveScale();
            return (getWidth() - scaledW) / 2.0 + panX;
        }

        private double imageOriginY() {
            double scaledH = imgH * effectiveScale();
            return (getHeight() - scaledH) / 2.0 + panY;
        }

        private Point2D.Double viewToImage(Point viewPt) {
            double scale = effectiveScale();
            return new Point2D.Double(
                    (viewPt.x - imageOriginX()) / scale,
                    (viewPt.y - imageOriginY()) / scale);
        }

        private void applyZoomAt(double targetZoom, Point focusViewPt) {
            double clampedZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, targetZoom));
            if (Math.abs(clampedZoom - zoom) < 0.001) {
                return;
            }
            Point2D.Double imgBefore = viewToImage(focusViewPt);
            this.zoom = clampedZoom;

            double newScale = effectiveScale();
            double scaledW = imgW * newScale;
            double scaledH = imgH * newScale;
            double baseOriginX = (getWidth() - scaledW) / 2.0;
            double baseOriginY = (getHeight() - scaledH) / 2.0;

            // Jaga titik gambar di bawah kursor tetap di posisi kursor saat zoom in/out
            this.panX = focusViewPt.x - (imgBefore.x * newScale) - baseOriginX;
            this.panY = focusViewPt.y - (imgBefore.y * newScale) - baseOriginY;
            clampPan();
            repaint();
        }

        private void clampPan() {
            double scaledW = imgW * effectiveScale();
            double scaledH = imgH * effectiveScale();
            double maxPanX = Math.max(0.0, (scaledW - getWidth()) / 2.0);
            double maxPanY = Math.max(0.0, (scaledH - getHeight()) / 2.0);

            if (zoom <= MIN_ZOOM) {
                panX = 0.0;
                panY = 0.0;
                return;
            }
            panX = Math.max(-maxPanX, Math.min(maxPanX, panX));
            panY = Math.max(-maxPanY, Math.min(maxPanY, panY));
        }

        private void openInlineTextEditor(Point clickPoint) {
            int fieldH = 26;
            int minW = 88;
            int x = Math.max(8, Math.min(clickPoint.x, Math.max(8, getWidth() - minW - 8)));
            int y = Math.max(8, Math.min(clickPoint.y - (fieldH / 2), Math.max(8, getHeight() - fieldH - 8)));

            JTextField field = new JTextField() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    RoundRectangle2D shape = new RoundRectangle2D.Float(
                            0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, 12f, 12f);
                    g2.setColor(OrbTheme.surfaceModal(dark));
                    g2.fill(shape);
                    g2.setColor(OrbTheme.danger(dark));
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.draw(shape);
                    g2.dispose();
                    super.paintComponent(g);
                }
            };
            field.setOpaque(false);
            field.setFont(UIKit.labelFont());
            field.setForeground(OrbTheme.textPrimary(dark));
            field.setCaretColor(OrbTheme.textPrimary(dark));
            field.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
            field.setBounds(x, y, minW, fieldH);

            Runnable updateWidth = () -> {
                FontMetrics fm = field.getFontMetrics(field.getFont());
                int textW = fm.stringWidth(field.getText());
                int maxAllowedW = Math.max(minW, getWidth() - field.getX() - 8);
                int nextW = Math.max(minW, Math.min(maxAllowedW, textW + 24));
                field.setSize(nextW, fieldH);
                field.revalidate();
                repaint();
            };

            field.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    updateWidth.run();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    updateWidth.run();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    updateWidth.run();
                }
            });

            field.addKeyListener(new KeyAdapter() {
                @Override
                public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                        e.consume();
                        commitInlineText();
                    } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                        e.consume();
                        cancelInlineText();
                    }
                }
            });

            field.addFocusListener(new FocusAdapter() {
                @Override
                public void focusLost(FocusEvent e) {
                    commitInlineText();
                }
            });

            this.inlineField = field;
            this.inlineImageAnchor = viewToImage(new Point(x, y + 18));
            add(field);
            revalidate();
            repaint();
            SwingUtilities.invokeLater(field::requestFocusInWindow);
        }

        void commitInlineText() {
            if (inlineField == null || finalizingInline) {
                return;
            }
            finalizingInline = true;
            try {
                String text = inlineField.getText();
                Point2D.Double anchor = inlineImageAnchor;
                remove(inlineField);
                inlineField = null;
                inlineImageAnchor = null;

                if (text != null && !text.isBlank() && anchor != null) {
                    MarkupItem item = new MarkupItem(Tool.TEXT, OrbTheme.danger(dark), 1f);
                    item.points.add(anchor);
                    item.text = text.trim();
                    markups.add(item);
                }
                revalidate();
                repaint();
                requestFocusInWindow();
            } finally {
                finalizingInline = false;
            }
        }

        void cancelInlineText() {
            if (inlineField == null || finalizingInline) {
                return;
            }
            finalizingInline = true;
            try {
                remove(inlineField);
                inlineField = null;
                inlineImageAnchor = null;
                revalidate();
                repaint();
                requestFocusInWindow();
            } finally {
                finalizingInline = false;
            }
        }

        BufferedImage renderComposite() {
            BufferedImage out = new BufferedImage(imgW, imgH, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = out.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            if (baseImage != null) {
                g2.drawImage(baseImage, 0, 0, imgW, imgH, null);
            }

            renderMarkups(g2, 0.0, 0.0, 1.0);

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

            double scale = effectiveScale();
            double ox = imageOriginX();
            double oy = imageOriginY();
            int drawW = Math.max(1, (int) Math.round(imgW * scale));
            int drawH = Math.max(1, (int) Math.round(imgH * scale));

            if (baseImage != null) {
                g2.drawImage(baseImage, (int) Math.round(ox), (int) Math.round(oy), drawW, drawH, null);
            }

            renderMarkups(g2, ox, oy, scale);

            if (zoom > MIN_ZOOM) {
                paintZoomScrollIndicators(g2, w, h, ox, oy, drawW, drawH);
            }

            g2.setClip(null);
            g2.setColor(OrbTheme.divider(dark));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, OrbTheme.RADIUS_MD * 2f, OrbTheme.RADIUS_MD * 2f));
            g2.dispose();
        }

        private void paintZoomScrollIndicators(Graphics2D g2, int w, int h, double ox, double oy, int drawW, int drawH) {
            Color thumbColor = OrbTheme.withAlpha(OrbTheme.textMuted(dark), 0.45f);
            g2.setColor(thumbColor);

            if (drawW > w) {
                int trackPad = 10;
                int trackW = w - (trackPad * 2);
                int thumbW = Math.max(28, (int) Math.round(trackW * ((double) w / drawW)));
                double progress = (-ox) / Math.max(1.0, drawW - w);
                int thumbX = trackPad + (int) Math.round(progress * (trackW - thumbW));
                g2.fill(new RoundRectangle2D.Float(thumbX, h - 6f, thumbW, 3f, 3f, 3f));
            }
            if (drawH > h) {
                int trackPad = 10;
                int trackH = h - (trackPad * 2);
                int thumbH = Math.max(28, (int) Math.round(trackH * ((double) h / drawH)));
                double progress = (-oy) / Math.max(1.0, drawH - h);
                int thumbY = trackPad + (int) Math.round(progress * (trackH - thumbH));
                g2.fill(new RoundRectangle2D.Float(w - 6f, thumbY, 3f, thumbH, 3f, 3f));
            }
        }

        private void renderMarkups(Graphics2D g2, double originX, double originY, double scale) {
            // Skala relatif terhadap tampilan 1.0x agar teks & stroke konsisten di preview maupun ekspor
            double uiScale = scale / fitScale;

            for (MarkupItem m : markups) {
                g2.setColor(m.color);
                if (m.tool == Tool.TEXT && !m.points.isEmpty() && m.text != null) {
                    Point2D.Double pt = m.points.get(0);
                    float sx = (float) (originX + pt.x * scale);
                    float sy = (float) (originY + pt.y * scale);

                    Font baseFont = UIKit.labelFont();
                    Font scaledFont = baseFont.deriveFont((float) (baseFont.getSize2D() * uiScale));
                    g2.setFont(scaledFont);

                    float padX = (float) (8 * uiScale);
                    float boxTop = (float) (sy - 18 * uiScale);
                    float boxH = (float) (26 * uiScale);
                    float boxW = g2.getFontMetrics().stringWidth(m.text) + (padX * 2f);
                    float arc = (float) (12 * uiScale);

                    g2.setColor(OrbTheme.surfaceModal(dark));
                    g2.fill(new RoundRectangle2D.Float(sx, boxTop, boxW, boxH, arc, arc));
                    g2.setColor(OrbTheme.danger(dark));
                    g2.setStroke(new BasicStroke((float) Math.max(1.5, 1.5 * uiScale)));
                    g2.draw(new RoundRectangle2D.Float(sx, boxTop, boxW, boxH, arc, arc));
                    g2.setColor(OrbTheme.textPrimary(dark));
                    g2.drawString(m.text, sx + padX, (float) (sy - uiScale));
                } else if (m.points.size() > 1) {
                    int cap = m.tool == Tool.HIGHLIGHT ? BasicStroke.CAP_BUTT : BasicStroke.CAP_ROUND;
                    g2.setStroke(new BasicStroke((float) (m.strokeWidthInImagePx * scale), cap, BasicStroke.JOIN_ROUND));
                    Path2D path = new Path2D.Float();
                    Point2D.Double p0 = m.points.get(0);
                    path.moveTo(originX + p0.x * scale, originY + p0.y * scale);
                    for (int i = 1; i < m.points.size(); i++) {
                        Point2D.Double p = m.points.get(i);
                        path.lineTo(originX + p.x * scale, originY + p.y * scale);
                    }
                    g2.draw(path);
                }
            }
        }
    }
}
