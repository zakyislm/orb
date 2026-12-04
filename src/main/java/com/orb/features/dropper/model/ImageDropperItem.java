package com.orb.features.dropper.model;

import java.nio.file.Path;

/**
 * Anggota 4 (Modul Dropper) - File 4 dari 10: ImageDropperItem.java
 *
 * Peran file ini:
 * Subclass DropperItem khusus untuk file gambar (.png, .jpg, .jpeg, .gif, .webp).
 *
 * Langkah pengerjaan di file ini:
 * File ini sudah selesai sebagai subclass pertama DropperItem. Kamu bisa mengecek
 * implementasi @Override getCategoryLabel() dan getIconBadge() di bawah ini, atau
 * menambahkan method khusus gambar jika diperlukan nanti.
 *
 * Setelah mengecek file ini, lanjut buka: model/DocumentDropperItem.java
 */
public class ImageDropperItem extends DropperItem {
    public ImageDropperItem(String fileName, Path storedPath, long fileSizeBytes) {
        super(fileName, storedPath, fileSizeBytes);
    }

    @Override
    public String getCategoryLabel() {
        return "Image";
    }

    @Override
    public String getIconBadge() {
        return "[Img]";
    }
}
