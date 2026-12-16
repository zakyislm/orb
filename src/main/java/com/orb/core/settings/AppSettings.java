package com.orb.core.settings;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Anggota 1: model konfigurasi aplikasi Orb.
 *
 * Menerapkan enkapsulasi (field private + validasi rentang di setiap setter) untuk
 * Appearance (theme, size, idle opacity, snap), Storage (folder screenshot, batas history
 * & Dropper), serta Utility (status aktif per fitur di Pill Dock).
 */
public class AppSettings {
    public static final int MIN_ORB_SIZE = 36;
    public static final int MAX_ORB_SIZE = 72;

    private boolean darkMode = true;
    private int orbSize = 56;
    private float idleOpacity = 0.65f;
    private boolean snapToEdge = false;
    private boolean startWithWindows = false;
    private boolean runAsAdmin = false;

    private String screenshotFolder = Paths.get(System.getProperty("user.home"), "Pictures", "OrbScreenshots").toString();
    private int clipboardMaxHistory = 10;
    private int dropperMaxFiles = 5;
    private int dropperMaxSizeMb = 5;

    private Map<String, Boolean> enabledFeatures = new LinkedHashMap<>();

    public static AppSettings createDefault() {
        return new AppSettings();
    }

    public boolean isDarkMode() {
        return darkMode;
    }

    public void setDarkMode(boolean darkMode) {
        this.darkMode = darkMode;
    }

    public int getOrbSize() {
        return orbSize;
    }

    public void setOrbSize(int orbSize) {
        if (orbSize < MIN_ORB_SIZE || orbSize > MAX_ORB_SIZE) {
            throw new IllegalArgumentException(
                    "Orb size must be between " + MIN_ORB_SIZE + " and " + MAX_ORB_SIZE + " px.");
        }
        this.orbSize = orbSize;
    }

    public float getIdleOpacity() {
        return idleOpacity;
    }

    public void setIdleOpacity(float idleOpacity) {
        if (idleOpacity < 0.30f || idleOpacity > 1.0f) {
            throw new IllegalArgumentException("Idle opacity must be between 30% and 100%.");
        }
        this.idleOpacity = idleOpacity;
    }

    public boolean isSnapToEdge() {
        return snapToEdge;
    }

    public void setSnapToEdge(boolean snapToEdge) {
        this.snapToEdge = snapToEdge;
    }

    public boolean isStartWithWindows() {
        return startWithWindows;
    }

    public void setStartWithWindows(boolean startWithWindows) {
        this.startWithWindows = startWithWindows;
    }

    public boolean isRunAsAdmin() {
        return runAsAdmin;
    }

    public void setRunAsAdmin(boolean runAsAdmin) {
        this.runAsAdmin = runAsAdmin;
    }

    public String getScreenshotFolder() {
        return screenshotFolder;
    }

    public Path getScreenshotFolderPath() {
        return Paths.get(screenshotFolder);
    }

    public void setScreenshotFolder(String screenshotFolder) {
        if (screenshotFolder == null || screenshotFolder.isBlank()) {
            throw new IllegalArgumentException("Screenshot folder path cannot be empty.");
        }
        this.screenshotFolder = screenshotFolder.trim();
    }

    public int getClipboardMaxHistory() {
        return clipboardMaxHistory;
    }

    public void setClipboardMaxHistory(int clipboardMaxHistory) {
        if (clipboardMaxHistory < 1 || clipboardMaxHistory > 50) {
            throw new IllegalArgumentException("Clipboard history limit must be between 1 and 50.");
        }
        this.clipboardMaxHistory = clipboardMaxHistory;
    }

    public int getDropperMaxFiles() {
        return dropperMaxFiles;
    }

    public void setDropperMaxFiles(int dropperMaxFiles) {
        if (dropperMaxFiles < 1 || dropperMaxFiles > 20) {
            throw new IllegalArgumentException("Dropper max files must be between 1 and 20.");
        }
        this.dropperMaxFiles = dropperMaxFiles;
    }

    public int getDropperMaxSizeMb() {
        return dropperMaxSizeMb;
    }

    public long getDropperMaxSizeBytes() {
        return dropperMaxSizeMb * 1024L * 1024L;
    }

    public void setDropperMaxSizeMb(int dropperMaxSizeMb) {
        if (dropperMaxSizeMb < 1 || dropperMaxSizeMb > 100) {
            throw new IllegalArgumentException("Dropper max file size must be between 1 and 100 MB.");
        }
        this.dropperMaxSizeMb = dropperMaxSizeMb;
    }

    public boolean isFeatureEnabled(String featureId) {
        if (enabledFeatures == null) {
            enabledFeatures = new LinkedHashMap<>();
        }
        return enabledFeatures.getOrDefault(featureId, true);
    }

    public void setFeatureEnabled(String featureId, boolean enabled) {
        if (enabledFeatures == null) {
            enabledFeatures = new LinkedHashMap<>();
        }
        enabledFeatures.put(featureId, enabled);
    }

    public Map<String, Boolean> getEnabledFeatures() {
        if (enabledFeatures == null) {
            enabledFeatures = new LinkedHashMap<>();
        }
        return Collections.unmodifiableMap(enabledFeatures);
    }

    public void resetToDefault() {
        AppSettings defaults = createDefault();
        this.darkMode = defaults.darkMode;
        this.orbSize = defaults.orbSize;
        this.idleOpacity = defaults.idleOpacity;
        this.snapToEdge = defaults.snapToEdge;
        this.startWithWindows = defaults.startWithWindows;
        this.runAsAdmin = defaults.runAsAdmin;
        this.screenshotFolder = defaults.screenshotFolder;
        this.clipboardMaxHistory = defaults.clipboardMaxHistory;
        this.dropperMaxFiles = defaults.dropperMaxFiles;
        this.dropperMaxSizeMb = defaults.dropperMaxSizeMb;
        if (this.enabledFeatures == null) {
            this.enabledFeatures = new LinkedHashMap<>();
        } else {
            this.enabledFeatures.clear();
        }
    }
}
