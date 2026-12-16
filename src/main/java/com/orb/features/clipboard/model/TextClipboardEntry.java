package com.orb.features.clipboard.model;

import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.util.Locale;

/**
 * Anggota 3 (Modul Clipboard) - File 3 dari 9: TextClipboardEntry.java
 *
 * Peran file ini:
 * Subclass dari ClipboardEntry khusus untuk data teks hasil salinan pengguna.
 * Semua import yang diperlukan sudah disiapkan di atas.
 *
 * Langkah pengerjaan di file ini:
 * 1. Constructor TextClipboardEntry(String text):
 *    - Validasi text tidak boleh null dan tidak boleh kosong (text.isBlank()).
 *    - Jika kosong atau null, lempar IllegalArgumentException dengan pesan yang jelas.
 * 2. Method getPreviewText():
 *    - Ganti karakter baris baru (\r atau \n) menjadi spasi memakai text.replaceAll("\\s+", " ").trim().
 *    - Jika panjang teks lebih dari 60 karakter, potong dengan substring(0, 60) + "...".
 *    - Jika 60 karakter atau kurang, kembalikan langsung.
 * 3. Method matchesQuery(String keyword):
 *    - Jika keyword == null atau keyword.isBlank(), kembalikan true (tampilkan semua item).
 *    - Jika ada kata kunci, bandingkan case-insensitive memakai toLowerCase(Locale.ROOT).contains(...).
 *
 * Setelah file ini selesai, lanjut buka: model/ImageClipboardEntry.java
 */

public class TextClipboardEntry extends ClipboardEntry {
    private String text;

    public TextClipboardEntry(String text) {
        super();
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Teks clipboard tidak boleh null atau kosong.");
        }
        this.text = text;
    }

    public String getText() {
        return text;
    }

    public void setText(String newText) {
        if (newText == null || newText.isBlank()) {
            throw new IllegalArgumentException("Clipboard text cannot be empty.");
        }
        this.text = newText;
    }

    @Override
    public String getTypeLabel() {
        return "Text";
    }

    @Override
    public String getPreviewText() {
        String cleaned = text.replaceAll("\\s+", " ").trim();
        if (cleaned.length() > 60) {
            return cleaned.substring(0, 60) + "...";
        }
        return cleaned;
    }

    @Override
    public Transferable toTransferable() {
        return new StringSelection(text);
    }

    @Override
    public boolean matchesQuery(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        return text.toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT).trim());
    }
}
