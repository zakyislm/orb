package com.orb.features.clipboard.model;

import java.awt.Image;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.util.Locale;

/**
 * Anggota 3 (Modul Clipboard) - File 4 dari 9: ImageClipboardEntry.java
 *
 * Peran file ini:
 * Subclass dari ClipboardEntry khusus untuk gambar yang disalin ke clipboard Windows.
 *
 * Langkah pengerjaan di file ini:
 * 1. Constructor ImageClipboardEntry(Image image):
 *    - Tambahkan validasi: jika image == null, lempar IllegalArgumentException.
 * 2. Method getPreviewText():
 *    - Periksa format teks ringkasan ukuran gambar, misalnya "Gambar 800x600 px".
 * 3. Method toTransferable() dan matchesQuery(String keyword):
 *    - Sudah terisi sebagai dasar, boleh kamu sesuaikan kata kunci pencariannya jika perlu.
 *
 * Setelah file ini selesai, lanjut buka: model/SymbolCatalog.java
 */

public class ImageClipboardEntry extends ClipboardEntry {
    private final Image image;

    public ImageClipboardEntry(Image image) {
        super();
        if (image == null) {
            throw new IllegalArgumentException("Gambar clipboard tidak boleh null.");
        }
        this.image = image;
    }

    public Image getImage() {
        return image;
    }

    @Override
    public String getTypeLabel() {
        return "Image";
    }

    @Override
    public String getPreviewText() {
        return "Gambar " + image.getWidth(null) + "x" + image.getHeight(null) + " px";
    }

    @Override
    public Transferable toTransferable() {
        return new Transferable() {
            @Override
            public DataFlavor[] getTransferDataFlavors() {
                return new DataFlavor[]{DataFlavor.imageFlavor};
            }

            @Override
            public boolean isDataFlavorSupported(DataFlavor flavor) {
                return DataFlavor.imageFlavor.equals(flavor);
            }

            @Override
            public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
                if (!isDataFlavorSupported(flavor)) {
                    throw new UnsupportedFlavorException(flavor);
                }
                return image;
            }
        };
    }

    @Override
    public boolean matchesQuery(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        String normalized = keyword.toLowerCase(Locale.ROOT);
        return "image".contains(normalized) || "gambar".contains(normalized);
    }
}
