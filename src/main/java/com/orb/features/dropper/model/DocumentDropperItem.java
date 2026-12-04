package com.orb.features.dropper.model;

import java.nio.file.Path;

/**
 * Anggota 4 (Modul Dropper) - File 5 dari 10: DocumentDropperItem.java
 *
 * Peran file ini:
 * Subclass DropperItem khusus untuk file dokumen (.pdf, .doc, .docx, .txt, .xlsx, .pptx).
 *
 * Langkah pengerjaan di file ini:
 * File ini sudah selesai sebagai subclass kedua DropperItem. Perhatikan bagaimana
 * getCategoryLabel() dan getIconBadge() dioverride berbeda dari ImageDropperItem.
 *
 * Setelah mengecek file ini, lanjut buka: model/GenericDropperItem.java
 */
public class DocumentDropperItem extends DropperItem {
    public DocumentDropperItem(String fileName, Path storedPath, long fileSizeBytes) {
        super(fileName, storedPath, fileSizeBytes);
    }

    @Override
    public String getCategoryLabel() {
        return "Document";
    }

    @Override
    public String getIconBadge() {
        return "[Doc]";
    }
}
