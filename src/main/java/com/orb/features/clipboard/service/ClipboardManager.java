package com.orb.features.clipboard.service;

import com.orb.core.contracts.Clearable;
import com.orb.features.clipboard.exception.ClipboardAccessException;
import com.orb.features.clipboard.model.ClipboardEntry;
import com.orb.features.clipboard.model.TextClipboardEntry;

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/**
 * Anggota 3 (Modul Clipboard) - File 6 dari 9: ClipboardManager.java
 *
 * Peran file ini:
 * Service utama yang menampung seluruh logika bisnis modul Clipboard (SRP) sekaligus
 * mengimplementasikan interface Clearable (ISP). Riwayat disimpan di dalam ArrayDeque
 * agar item terbaru berada di posisi paling depan.
 * Semua import (Toolkit, StringSelection, ArrayDeque, Iterator) sudah siap di atas.
 *
 * Langkah pengerjaan di file ini:
 * 1. addEntry(ClipboardEntry entry):
 *    - Validasi entry != null (jika null, lempar IllegalArgumentException).
 *    - Masukkan entry ke depan antrean memakai history.addFirst(entry).
 *    - Selama history.size() > maxHistory, hapus item paling lama dari belakang
 *      (history.removeLast(), atau nilai tambah: pakai history.descendingIterator()
 *      untuk menghapus item paling lama yang status isPinned()-nya false).
 * 2. search(String keyword):
 *    - Buat List<ClipboardEntry> result = new ArrayList<>().
 *    - Loop setiap entry di history, panggil entry.matchesQuery(keyword) (polymorphism).
 *    - Tambahkan yang cocok ke result, lalu kembalikan Collections.unmodifiableList(result).
 * 3. togglePin(String id):
 *    - Cari entry berdasarkan id lalu balik status pinned-nya (entry.setPinned(!entry.isPinned())).
 * 4. copyBackToSystem(ClipboardEntry entry):
 *    - Validasi entry != null (jika null, lempar ClipboardAccessException).
 *    - Panggil Toolkit.getDefaultToolkit().getSystemClipboard().setContents(entry.toTransferable(), null).
 *    - Tangkap IllegalStateException lalu bungkus menjadi ClipboardAccessException.
 * 5. copyRawTextToSystem(String symbolText):
 *    - Helper praktis untuk tab Emoji/Simbol: validasi teks tidak kosong, lalu kirim
 *      new StringSelection(symbolText) ke clipboard sistem (tangkap IllegalStateException
 *      dan lempar ClipboardAccessException).
 * 6. clearAll():
 *    - Hapus isi history (boleh hapus semua, atau hanya hapus item yang tidak di-pin).
 *
 * Setelah file ini selesai, lanjut buka dan jalankan: ClipboardTestRunner.java
 */

public class ClipboardManager implements Clearable {
    private final Deque<ClipboardEntry> history = new ArrayDeque<>();
    private int maxHistory;

    public ClipboardManager(int maxHistory) {
        setMaxHistory(maxHistory);
    }

    public int getMaxHistory() {
        return maxHistory;
    }

    public void setMaxHistory(int maxHistory) {
        if (maxHistory < 1) {
            throw new IllegalArgumentException("Nilai maxHistory minimal 1.");
        }
        this.maxHistory = maxHistory;
    }

    public void addEntry(ClipboardEntry entry) {
        if (entry == null) {
            throw new IllegalArgumentException("Entry clipboard tidak boleh null.");
        }
        history.addFirst(entry);
        while (history.size() > maxHistory) {
            boolean removed = false;
            Iterator<ClipboardEntry> it = history.descendingIterator();
            while (it.hasNext()) {
                if (!it.next().isPinned()) {
                    it.remove();
                    removed = true;
                    break;
                }
            }
            if (!removed) {
                break;
            }
        }
    }

    public List<ClipboardEntry> search(String keyword) {
        List<ClipboardEntry> result = new ArrayList<>();
        for (ClipboardEntry entry : history) {
            if (entry.matchesQuery(keyword)) {
                result.add(entry);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public boolean togglePin(String id) {
        if (id == null || id.isBlank()) {
            return false;
        }
        for (ClipboardEntry entry : history) {
            if (entry.getId().equals(id)) {
                entry.setPinned(!entry.isPinned());
                return true;
            }
        }
        return false;
    }

    public void copyBackToSystem(ClipboardEntry entry) throws ClipboardAccessException {
        if (entry == null) {
            throw new ClipboardAccessException("Item clipboard tidak boleh null.");
        }
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(entry.toTransferable(), null);
        } catch (IllegalStateException ex) {
            throw new ClipboardAccessException("Clipboard sistem sedang sibuk atau tidak dapat diakses.", ex);
        }
    }

    public void copyRawTextToSystem(String text) throws ClipboardAccessException {
        if (text == null || text.isBlank()) {
            throw new ClipboardAccessException("Teks atau simbol tidak boleh kosong.");
        }
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
        } catch (IllegalStateException ex) {
            throw new ClipboardAccessException("Clipboard sistem sedang sibuk atau tidak dapat diakses.", ex);
        }
    }

    public boolean removeEntry(String id) {
        if (id == null || id.isBlank()) {
            return false;
        }
        return history.removeIf(item -> item.getId().equals(id));
    }

    public boolean updateTextEntry(String id, String newText) {
        if (id == null || id.isBlank()) {
            return false;
        }
        for (ClipboardEntry entry : history) {
            if (entry.getId().equals(id) && entry instanceof TextClipboardEntry textEntry) {
                textEntry.setText(newText);
                return true;
            }
        }
        return false;
    }

    public List<ClipboardEntry> getFavorites() {
        List<ClipboardEntry> favs = new ArrayList<>();
        for (ClipboardEntry entry : history) {
            if (entry.isPinned()) {
                favs.add(entry);
            }
        }
        return Collections.unmodifiableList(favs);
    }

    public List<ClipboardEntry> getHistory() {
        return Collections.unmodifiableList(new ArrayList<>(history));
    }

    @Override
    public void clearAll() {
        history.clear();
    }

    @Override
    public int getItemCount() {
        return history.size();
    }
}