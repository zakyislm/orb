package com.orb.features.dropper.model;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Anggota 4 (Modul Dropper) - File 3 dari 10: DropperItem.java
 *
 * Peran file ini:
 * Abstract class induk untuk seluruh file yang disimpan sementara di Dropper.
 * Tiga subclass (ImageDropperItem, DocumentDropperItem, GenericDropperItem) mewarisi
 * class ini dan mengisi label kategori serta badge masing-masing (inheritance dan polymorphism).
 *
 * Langkah pengerjaan di file ini:
 * 1. Pada constructor DropperItem(String fileName, Path storedPath, long fileSizeBytes):
 *    - Validasi fileName tidak boleh null atau kosong (fileName.isBlank()).
 *    - Validasi storedPath tidak boleh null.
 *    - Validasi fileSizeBytes tidak boleh kurang dari 0.
 *    - Jika ada yang melanggar, lempar IllegalArgumentException dengan pesan yang jelas.
 * 2. Pelajari method getFormattedSize() dan toString() yang sudah disediakan agar tahu
 *    bagaimana item otomatis tampil rapi di JList pada tahap 2 nanti.
 *
 * Setelah file ini selesai, lanjut buka: model/ImageDropperItem.java
 */
public abstract class DropperItem {
    private final String id;
    private final String fileName;
    private final Path storedPath;
    private final long fileSizeBytes;
    private final LocalDateTime addedAt;

    protected DropperItem(String fileName, Path storedPath, long fileSizeBytes) {
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("Dropper file name cannot be null or blank.");
        }
        if (storedPath == null) {
            throw new IllegalArgumentException("Dropper file storage path cannot be null.");
        }
        if (fileSizeBytes < 0) {
            throw new IllegalArgumentException("Invalid dropper file size.");
        }
        this.id = UUID.randomUUID().toString();
        this.fileName = fileName;
        this.storedPath = storedPath;
        this.fileSizeBytes = fileSizeBytes;
        this.addedAt = LocalDateTime.now();
    }

    public String getId() {
        return id;
    }

    public String getFileName() {
        return fileName;
    }

    public Path getStoredPath() {
        return storedPath;
    }

    public long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public LocalDateTime getAddedAt() {
        return addedAt;
    }

    public String getFormattedSize() {
        if (fileSizeBytes < 1024) {
            return fileSizeBytes + " B";
        }
        if (fileSizeBytes < 1024 * 1024) {
            return String.format("%.1f KB", fileSizeBytes / 1024.0);
        }
        return String.format("%.2f MB", fileSizeBytes / (1024.0 * 1024.0));
    }

    public abstract String getCategoryLabel();

    public abstract String getIconBadge();

    @Override
    public String toString() {
        return getIconBadge() + " " + fileName + " (" + getFormattedSize() + ", " + getCategoryLabel() + ")";
    }
}
