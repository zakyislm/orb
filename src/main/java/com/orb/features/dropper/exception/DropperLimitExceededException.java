package com.orb.features.dropper.exception;

import com.orb.core.exception.OrbException;

/**
 * Anggota 4 (Modul Dropper) - File 2 dari 10: DropperLimitExceededException.java
 *
 * Peran file ini:
 * Custom checked exception yang dilempar ketika jumlah file di keranjang Dropper
 * sudah mencapai batas maksimal.
 *
 * Langkah pengerjaan di file ini:
 * File ini sudah selesai dan siap langsung dilempar dari DropperService.addFile(...)
 * saat items.size() >= maxItems.
 *
 * Setelah membaca file ini, lanjut buka: model/DropperItem.java
 */
public class DropperLimitExceededException extends OrbException {
    public DropperLimitExceededException(int maxItems) {
        super("Dropper is full. Maximum capacity is " + maxItems + " files.");
    }
}
