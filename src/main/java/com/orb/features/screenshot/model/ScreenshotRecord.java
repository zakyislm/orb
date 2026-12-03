package com.orb.features.screenshot.model;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Class Model data utk menyimpan hasil tangkapan layar beserta metadata-nya.
 * Dgn menerapkan enkapsulasi penuh dengan validasi input pada constructor dan kontrol akses melalui getter/setter.
 */

public class ScreenshotRecord {
    // attributes
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final String id;
    private final String modeName;
    private final BufferedImage image;
    private final LocalDateTime capturedAt;
    private Path savedPath;

    // constructor
    public ScreenshotRecord(String modeName, BufferedImage image) {
        if (modeName == null || modeName.isBlank()) {
            throw new IllegalArgumentException("Capture mode name cannot be null/blank!!");
        }
        if (image == null) {
            throw new IllegalArgumentException("The captured image cannot be null/blank!!.");
        }

        this.id = UUID.randomUUID().toString();
        this.modeName = modeName.trim();
        this.image = image;
        this.capturedAt = LocalDateTime.now();
    }

    // getters & setter
    public String getId() {
        return id;
    }

    public String getModeName() {
        return modeName;
    }

    public BufferedImage getImage() {
        return image;
    }

    public LocalDateTime getCapturedAt() {
        return capturedAt;
    }

    public Path getSavedPath() {
        return savedPath;
    }

    public void setSavedPath(Path savedPath) {
        if (savedPath != null) {
            this.savedPath = savedPath;
        }
    }

    // helpers
    public String getResolutionLabel() {
        if (image == null) {
            return "0 x 0";
        }
        return String.format("%d x %d", image.getWidth(), image.getHeight());
    }

    @Override
    public String toString() {
        return String.format("[%s] %s (%s)", modeName, getResolutionLabel(), capturedAt.format(TIME_FORMAT));
    }
}
