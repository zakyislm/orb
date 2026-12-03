package com.orb.features.screenshot;

import com.orb.core.contracts.AbstractFeatureModule;
import com.orb.core.settings.AppSettings;
import com.orb.features.screenshot.service.ScreenshotService;
import com.orb.ui.panels.CapturePanel;

import javax.swing.JPanel;

/**
 - Class entry point untuk modul Capture yang mewarisi AbstractFeatureModule.
 - Berfungsi utk mendaftarkan identitas fitur ke FeatureRegistry serta menghubungkan
 - instance ScreenshotService dengan lapisan interface CapturePanel.
 */

public class ScreenshotFeature extends AbstractFeatureModule {
    // constants & attributes
    private static final String FEATURE_ID = "screenshot";
    private static final String DISPLAY_NAME = "Capture";
    private static final String ICON_NAME = "scan-square";

    private final ScreenshotService service;

    // constructor
    public ScreenshotFeature(AppSettings settings) {
        super(FEATURE_ID, DISPLAY_NAME, ICON_NAME, settings);
        this.service = new ScreenshotService();
    }

    // feature module contract
    @Override
    public JPanel createContentPanel() {
        return new CapturePanel(service, getSettings());
    }

    // getter
    public ScreenshotService getService() {
        return service;
    }
}
