package com.orb.features.dropper.exception;

import com.orb.core.exception.OrbException;

/**
 * Anggota 4 (Modul Dropper) - File 1 dari 10: FileTooLargeException.java
 *
 * Peran file ini:
 * Custom checked exception yang dilempar ketika ukuran file yang dimasukkan pengguna
 * melebihi batas maksimal yang diizinkan di Dropper.
 *
 * Langkah pengerjaan di file ini:
 * File ini sudah selesai dan siap langsung dipakai di DropperService.addFile(...).
 * Baca format pesan error di constructor di bawah ini agar kamu tahu parameter apa
 * saja yang perlu dikirim (nama file, ukuran asli dalam byte, dan batas maksimal byte).
 *
 * Setelah membaca file ini, lanjut buka: exception/DropperLimitExceededException.java
 */
public class FileTooLargeException extends OrbException {
    public FileTooLargeException(String fileName, long actualBytes, long maxBytes) {
        super("File '" + fileName + "' is to large ("
                + String.format("%.2f", actualBytes / (1024.0 * 1024.0))
                + " MB). Maximum Dropper file size is  "
                + String.format("%.2f", maxBytes / (1024.0 * 1024.0)) + " MB.");
    }
}
