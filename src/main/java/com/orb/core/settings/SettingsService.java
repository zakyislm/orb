package com.orb.core.settings;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.orb.core.contracts.FeatureModule;
import com.orb.core.contracts.Persistable;
import com.orb.core.exception.SettingsStorageException;
import com.orb.core.utils.WindowsStartupHelper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Anggota 1: service validasi, pembaruan, reset, dan persistensi settings.json (Gson).
 *
 * Seluruh validasi input dan penyimpanan ditempatkan di layer service ini sehingga
 * SettingsPanel tidak berisi logika bisnis di dalam event handler (aturan soal 3b).
 */
public class SettingsService implements Persistable {
    private static final Path DEFAULT_APP_DIR = Paths.get(System.getProperty("user.home"), ".orb");

    private final Path settingsFile;
    private final Gson gson;
    private AppSettings currentSettings;

    public SettingsService() {
        this(DEFAULT_APP_DIR.resolve("settings.json"));
    }

    public SettingsService(Path settingsFile) {
        this.settingsFile = settingsFile;
        this.gson = new GsonBuilder().setPrettyPrinting().create();
        this.currentSettings = AppSettings.createDefault();
    }

    public static Path getAppDataDirectory() {
        return DEFAULT_APP_DIR;
    }

    public AppSettings getSettings() {
        return currentSettings;
    }

    public void updateAndSave(
            boolean darkMode,
            boolean snapToEdge,
            boolean startWithWindows,
            boolean runAsAdmin,
            int orbSize,
            int idleOpacityPercent,
            String screenshotFolder,
            String clipboardMaxHistoryText,
            String dropperMaxFilesText,
            String dropperMaxSizeMbText,
            Map<FeatureModule, Boolean> featureStates
    ) throws SettingsStorageException {
        int parsedClipboardMax = parsePositiveInt(clipboardMaxHistoryText, "Clipboard history limit");
        int parsedDropperFiles = parsePositiveInt(dropperMaxFilesText, "Dropper max files");
        int parsedDropperSizeMb = parsePositiveInt(dropperMaxSizeMbText, "Dropper max size (MB)");
        float opacity = idleOpacityPercent / 100f;

        // Validasi dulu di objek kandidat agar state aktif tidak rusak jika ada input tidak valid.
        AppSettings candidate = AppSettings.createDefault();
        candidate.setDarkMode(darkMode);
        candidate.setSnapToEdge(snapToEdge);
        candidate.setStartWithWindows(startWithWindows);
        candidate.setRunAsAdmin(runAsAdmin);
        candidate.setOrbSize(orbSize);
        candidate.setIdleOpacity(opacity);
        candidate.setScreenshotFolder(screenshotFolder);
        candidate.setClipboardMaxHistory(parsedClipboardMax);
        candidate.setDropperMaxFiles(parsedDropperFiles);
        candidate.setDropperMaxSizeMb(parsedDropperSizeMb);

        boolean startupChanged = currentSettings.isStartWithWindows() != candidate.isStartWithWindows()
                || currentSettings.isRunAsAdmin() != candidate.isRunAsAdmin();

        currentSettings.setDarkMode(candidate.isDarkMode());
        currentSettings.setSnapToEdge(candidate.isSnapToEdge());
        currentSettings.setStartWithWindows(candidate.isStartWithWindows());
        currentSettings.setRunAsAdmin(candidate.isRunAsAdmin());
        currentSettings.setOrbSize(candidate.getOrbSize());
        currentSettings.setIdleOpacity(candidate.getIdleOpacity());
        currentSettings.setScreenshotFolder(candidate.getScreenshotFolder());
        currentSettings.setClipboardMaxHistory(candidate.getClipboardMaxHistory());
        currentSettings.setDropperMaxFiles(candidate.getDropperMaxFiles());
        currentSettings.setDropperMaxSizeMb(candidate.getDropperMaxSizeMb());

        if (featureStates != null) {
            for (Map.Entry<FeatureModule, Boolean> entry : featureStates.entrySet()) {
                boolean enabled = Boolean.TRUE.equals(entry.getValue());
                entry.getKey().setEnabled(enabled);
                currentSettings.setFeatureEnabled(entry.getKey().getId(), enabled);
            }
        }

        if (startupChanged) {
            WindowsStartupHelper.configureStartup(
                    currentSettings.isStartWithWindows(),
                    currentSettings.isRunAsAdmin()
            );
        }
        save();
    }

    public void resetAndSave(Iterable<FeatureModule> modules) throws SettingsStorageException {
        currentSettings.resetToDefault();
        if (modules != null) {
            for (FeatureModule module : modules) {
                module.setEnabled(true);
                currentSettings.setFeatureEnabled(module.getId(), true);
            }
        }
        WindowsStartupHelper.configureStartup(false, false);
        save();
    }

    private int parsePositiveInt(String rawText, String fieldLabel) {
        if (rawText == null || rawText.isBlank()) {
            throw new IllegalArgumentException(fieldLabel + " cannot be empty.");
        }
        try {
            return Integer.parseInt(rawText.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldLabel + " must be a valid whole number.");
        }
    }

    @Override
    public void save() throws SettingsStorageException {
        try {
            Path parent = settingsFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            String json = gson.toJson(currentSettings);
            Files.writeString(settingsFile, json, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new SettingsStorageException("Failed to save settings to " + settingsFile, ex);
        }
    }

    @Override
    public void load() throws SettingsStorageException {
        if (!Files.exists(settingsFile)) {
            currentSettings = AppSettings.createDefault();
            currentSettings.setStartWithWindows(WindowsStartupHelper.isRegistered());
            currentSettings.setRunAsAdmin(WindowsStartupHelper.isAdminTaskRegistered() || WindowsStartupHelper.isRunningAsAdmin());
            return;
        }
        try {
            String json = Files.readString(settingsFile, StandardCharsets.UTF_8);
            AppSettings loaded = gson.fromJson(json, AppSettings.class);
            currentSettings = loaded != null ? loaded : AppSettings.createDefault();
            currentSettings.setStartWithWindows(WindowsStartupHelper.isRegistered());
            if (WindowsStartupHelper.isAdminTaskRegistered()) {
                currentSettings.setRunAsAdmin(true);
            }
        } catch (IOException | JsonSyntaxException ex) {
            throw new SettingsStorageException("Failed to read settings from " + settingsFile, ex);
        }
    }
}
