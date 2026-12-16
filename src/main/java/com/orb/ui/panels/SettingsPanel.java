package com.orb.ui.panels;

import com.orb.core.contracts.FeatureModule;
import com.orb.core.exception.SettingsStorageException;
import com.orb.core.registry.FeatureRegistry;
import com.orb.core.settings.AppSettings;
import com.orb.core.settings.SettingsService;
import com.orb.core.utils.NotificationHelper;
import com.orb.core.utils.WindowsStartupHelper;
import com.orb.ui.components.CustomScrollPane;
import com.orb.ui.components.NativeFilePicker;
import com.orb.ui.components.OrbSlider;
import com.orb.ui.components.SegmentedControl;
import com.orb.ui.components.ToggleSwitch;
import com.orb.ui.components.UIKit;
import com.orb.ui.theme.OrbTheme;
import com.orb.ui.theme.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Anggota 1: panel Settings solid dengan 3 card (Appearance, Storage, Utility),
 * custom thin scrollbar 4px, validasi input inline, dan handler tipis (aturan soal 3b).
 */
public class SettingsPanel extends JPanel {
    private final SettingsService settingsService;
    private final FeatureRegistry registry;
    private final Runnable onApplied;
    private final boolean dark;

    private final SegmentedControl themeControl;
    private final OrbSlider sizeSlider;
    private final JLabel sizeValueLabel;
    private final OrbSlider opacitySlider;
    private final JLabel opacityValueLabel;
    private final ToggleSwitch snapToggle;
    private final ToggleSwitch startupToggle;
    private final ToggleSwitch adminToggle;

    private final UIKit.RoundedTextField folderField;
    private final UIKit.RoundedTextField historyField;
    private final UIKit.RoundedTextField dropperFilesField;
    private final UIKit.RoundedTextField dropperSizeField;
    private final JLabel errorLabel;

    private final Map<FeatureModule, ToggleSwitch> moduleToggles = new LinkedHashMap<>();

    public SettingsPanel(SettingsService settingsService, FeatureRegistry registry, Runnable onApplied) {
        this.settingsService = settingsService;
        this.registry = registry;
        this.onApplied = onApplied;
        this.dark = ThemeManager.isDarkMode();

        AppSettings s = settingsService.getSettings();

        setOpaque(false);
        setLayout(new BorderLayout());

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(BorderFactory.createEmptyBorder(
                OrbTheme.SPACE_LG, OrbTheme.SPACE_LG, OrbTheme.SPACE_LG, 10));

        // 1. Card: Appearance
        this.themeControl = new SegmentedControl(s.isDarkMode(), dark);
        this.sizeSlider = new OrbSlider(AppSettings.MIN_ORB_SIZE, AppSettings.MAX_ORB_SIZE, s.getOrbSize(), dark);
        this.sizeValueLabel = UIKit.createMutedLabel(s.getOrbSize() + " px", dark);
        sizeSlider.addChangeListener(e -> sizeValueLabel.setText(sizeSlider.getValue() + " px"));

        int opPct = Math.round(s.getIdleOpacity() * 100f);
        this.opacitySlider = new OrbSlider(30, 100, opPct, dark);
        this.opacityValueLabel = UIKit.createMutedLabel(opPct + "%", dark);
        opacitySlider.addChangeListener(e -> opacityValueLabel.setText(opacitySlider.getValue() + "%"));

        this.snapToggle = new ToggleSwitch(s.isSnapToEdge(), dark);
        this.startupToggle = new ToggleSwitch(s.isStartWithWindows(), dark);
        this.adminToggle = new ToggleSwitch(s.isRunAsAdmin(), dark);

        UIKit.RoundedPanel appearanceCard = createCard("Appearance");
        appearanceCard.add(createRow("Theme", themeControl));
        appearanceCard.add(Box.createVerticalStrut(10));
        appearanceCard.add(createSliderBlock("Size", sizeValueLabel, sizeSlider));
        appearanceCard.add(Box.createVerticalStrut(10));
        appearanceCard.add(createSliderBlock("Idle opacity", opacityValueLabel, opacitySlider));
        appearanceCard.add(Box.createVerticalStrut(10));
        appearanceCard.add(createRow("Snap to edge", snapToggle));
        appearanceCard.add(Box.createVerticalStrut(10));
        appearanceCard.add(createRow("Start with Windows", startupToggle));
        appearanceCard.add(Box.createVerticalStrut(10));
        appearanceCard.add(createRow("Run as administrator", adminToggle));

        // 2. Card: Storage
        this.folderField = new UIKit.RoundedTextField("Pictures/OrbScreenshots", dark);
        folderField.setText(s.getScreenshotFolder());

        JButton browseFolderBtn = UIKit.createIconButton("folder-open", OrbTheme.ICON_SM, 32, dark, false);
        browseFolderBtn.setToolTipText("Choose folder");
        browseFolderBtn.addActionListener(e -> chooseFolder());

        JPanel folderRow = new JPanel(new BorderLayout(8, 0));
        folderRow.setOpaque(false);
        folderRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        folderRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        folderRow.add(folderField, BorderLayout.CENTER);
        folderRow.add(browseFolderBtn, BorderLayout.EAST);

        this.historyField = new UIKit.RoundedTextField("10", dark);
        historyField.setText(String.valueOf(s.getClipboardMaxHistory()));

        this.dropperFilesField = new UIKit.RoundedTextField("5", dark);
        dropperFilesField.setText(String.valueOf(s.getDropperMaxFiles()));

        this.dropperSizeField = new UIKit.RoundedTextField("5", dark);
        dropperSizeField.setText(String.valueOf(s.getDropperMaxSizeMb()));

        JPanel limitsGrid = new JPanel(new GridLayout(1, 3, 8, 0));
        limitsGrid.setOpaque(false);
        limitsGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        limitsGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
        limitsGrid.add(createMiniField("History", historyField));
        limitsGrid.add(createMiniField("Max files", dropperFilesField));
        limitsGrid.add(createMiniField("Max MB", dropperSizeField));

        this.errorLabel = new JLabel(" ");
        errorLabel.setFont(UIKit.captionFont());
        errorLabel.setForeground(OrbTheme.danger(dark));
        errorLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        errorLabel.setVisible(false);

        UIKit.RoundedPanel storageCard = createCard("Storage");
        storageCard.add(folderRow);
        storageCard.add(Box.createVerticalStrut(10));
        storageCard.add(limitsGrid);
        storageCard.add(Box.createVerticalStrut(4));
        storageCard.add(errorLabel);

        // 3. Card: Utility
        UIKit.RoundedPanel utilityCard = createCard("Utility");
        int count = 0;
        for (FeatureModule module : registry.getAllFeatures()) {
            ToggleSwitch toggle = new ToggleSwitch(module.isEnabled(), dark);
            moduleToggles.put(module, toggle);
            if (count > 0) {
                utilityCard.add(Box.createVerticalStrut(10));
            }
            utilityCard.add(createRow(module.getDisplayName(), toggle));
            count++;
        }

        content.add(appearanceCard);
        content.add(Box.createVerticalStrut(OrbTheme.SPACE_MD));
        content.add(storageCard);
        content.add(Box.createVerticalStrut(OrbTheme.SPACE_MD));
        content.add(utilityCard);

        CustomScrollPane scrollPane = new CustomScrollPane(content, dark);
        scrollPane.setPreferredSize(new Dimension(384, 384));
        add(scrollPane, BorderLayout.CENTER);

        // Footer: Reset | Save
        JPanel footer = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                g.setColor(OrbTheme.divider(dark));
                g.drawLine(0, 0, getWidth(), 0);
            }
        };
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createEmptyBorder(
                OrbTheme.SPACE_MD, OrbTheme.SPACE_LG, OrbTheme.SPACE_MD, OrbTheme.SPACE_LG));

        JButton resetBtn = UIKit.createSecondaryButton("Reset", dark);
        JButton saveBtn = UIKit.createPrimaryButton("Save", dark);

        resetBtn.addActionListener(e -> handleReset());
        saveBtn.addActionListener(e -> handleSave());

        footer.add(resetBtn, BorderLayout.WEST);
        footer.add(saveBtn, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
    }

    private UIKit.RoundedPanel createCard(String heading) {
        UIKit.RoundedPanel card = new UIKit.RoundedPanel(OrbTheme.RADIUS_MD, OrbTheme.surfaceCard(dark), OrbTheme.divider(dark));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel title = UIKit.createSectionLabel(heading, dark);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(title);
        card.add(Box.createVerticalStrut(10));
        return card;
    }

    private JPanel createRow(String labelText, Component control) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));

        JLabel lbl = UIKit.createBodyLabel(labelText, dark);
        row.add(lbl, BorderLayout.WEST);

        JPanel right = new JPanel(new BorderLayout());
        right.setOpaque(false);
        right.add(control, BorderLayout.CENTER);
        row.add(right, BorderLayout.EAST);
        return row;
    }

    private JPanel createSliderBlock(String labelText, JLabel valueLabel, OrbSlider slider) {
        JPanel block = new JPanel();
        block.setOpaque(false);
        block.setLayout(new BoxLayout(block, BoxLayout.Y_AXIS));
        block.setAlignmentX(Component.LEFT_ALIGNMENT);
        block.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(UIKit.createBodyLabel(labelText, dark), BorderLayout.WEST);
        top.add(valueLabel, BorderLayout.EAST);

        slider.setAlignmentX(Component.LEFT_ALIGNMENT);
        block.add(top);
        block.add(Box.createVerticalStrut(4));
        block.add(slider);
        return block;
    }

    private JPanel createMiniField(String caption, UIKit.RoundedTextField field) {
        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        JLabel lbl = UIKit.createMutedLabel(caption, dark);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.add(lbl);
        box.add(Box.createVerticalStrut(4));
        box.add(field);
        return box;
    }

    private void chooseFolder() {
        java.io.File chosen = NativeFilePicker.pickFolder(this, folderField.getText());
        if (chosen != null) {
            folderField.setText(chosen.getAbsolutePath());
        }
    }

    private void clearValidationState() {
        folderField.setError(false);
        historyField.setError(false);
        dropperFilesField.setError(false);
        dropperSizeField.setError(false);
        errorLabel.setVisible(false);
    }

    private void handleSave() {
        clearValidationState();
        Map<FeatureModule, Boolean> states = new LinkedHashMap<>();
        for (Map.Entry<FeatureModule, ToggleSwitch> entry : moduleToggles.entrySet()) {
            states.put(entry.getKey(), entry.getValue().isSelected());
        }

        try {
            boolean wantAdminNow = adminToggle.isSelected() && !WindowsStartupHelper.isRunningAsAdmin();
            settingsService.updateAndSave(
                    themeControl.isDarkSelected(),
                    snapToggle.isSelected(),
                    startupToggle.isSelected(),
                    adminToggle.isSelected(),
                    sizeSlider.getValue(),
                    opacitySlider.getValue(),
                    folderField.getText(),
                    historyField.getText(),
                    dropperFilesField.getText(),
                    dropperSizeField.getText(),
                    states
            );
            if (wantAdminNow && WindowsStartupHelper.relaunchAsAdminIfInstalled()) {
                System.exit(0);
                return;
            }
            NotificationHelper.showSuccess(this, "Settings Saved", "Preferences updated");
            if (onApplied != null) {
                onApplied.run();
            }
        } catch (IllegalArgumentException ex) {
            String msg = ex.getMessage() != null ? ex.getMessage() : "Invalid input.";
            String lower = msg.toLowerCase();
            if (lower.contains("folder")) {
                folderField.setError(true);
            } else if (lower.contains("history")) {
                historyField.setError(true);
            } else if (lower.contains("files")) {
                dropperFilesField.setError(true);
            } else if (lower.contains("size") || lower.contains("mb")) {
                dropperSizeField.setError(true);
            }
            errorLabel.setText(msg);
            errorLabel.setVisible(true);
            revalidate();
            repaint();
            NotificationHelper.showError(this, "Validation Error", msg);
        } catch (SettingsStorageException ex) {
            NotificationHelper.showError(this, "Save Failed", ex.getMessage());
        }
    }

    private void handleReset() {
        clearValidationState();
        try {
            settingsService.resetAndSave(registry.getAllFeatures());
            AppSettings s = settingsService.getSettings();
            themeControl.setDarkSelected(s.isDarkMode());
            sizeSlider.setValue(s.getOrbSize());
            opacitySlider.setValue(Math.round(s.getIdleOpacity() * 100f));
            snapToggle.setSelected(s.isSnapToEdge());
            startupToggle.setSelected(s.isStartWithWindows());
            adminToggle.setSelected(s.isRunAsAdmin());
            folderField.setText(s.getScreenshotFolder());
            historyField.setText(String.valueOf(s.getClipboardMaxHistory()));
            dropperFilesField.setText(String.valueOf(s.getDropperMaxFiles()));
            dropperSizeField.setText(String.valueOf(s.getDropperMaxSizeMb()));
            for (ToggleSwitch toggle : moduleToggles.values()) {
                toggle.setSelected(true);
            }
            NotificationHelper.showInfo(this, "Settings Reset", "Restored default values");
            if (onApplied != null) {
                onApplied.run();
            }
        } catch (SettingsStorageException ex) {
            NotificationHelper.showError(this, "Reset Failed", ex.getMessage());
        }
    }
}
