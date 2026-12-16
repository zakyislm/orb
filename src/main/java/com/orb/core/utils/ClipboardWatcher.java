package com.orb.core.utils;

import javax.swing.Timer;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.image.BufferedImage;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Anggota 1: utilitas pemantau clipboard sistem secara berkala di latar belakang.
 *
 * Peran file ini:
 * - Memeriksa isi clipboard Windows memakai Swing Timer agar aman pada thread UI.
 * - Menggunakan pixel fingerprint untuk gambar agar tangkapan layar yang sama tidak
 *   pernah diduplikasi setiap interval polling.
 * - Mendukung penandaan teks/gambar yang disalin secara internal (misal saat auto-insert
 *   emoji/simbol/kaomoji) agar tidak mengotori riwayat Clipboard.
 */
public class ClipboardWatcher {
    private final Timer timer;
    private final Consumer<String> onTextCopied;
    private final Consumer<Image> onImageCopied;

    private String lastText;
    private String lastImageSignature;

    public ClipboardWatcher(int intervalMs, Consumer<String> onTextCopied, Consumer<Image> onImageCopied) {
        this.onTextCopied = onTextCopied;
        this.onImageCopied = onImageCopied;
        this.timer = new Timer(Math.max(300, intervalMs), e -> pollClipboard());
    }

    public void start() {
        if (!timer.isRunning()) {
            timer.start();
        }
    }

    public void stop() {
        if (timer.isRunning()) {
            timer.stop();
        }
    }

    /**
     * Menandai teks yang akan ditaruh ke clipboard oleh Orb sendiri agar polling berikutnya
     * tidak memasukkannya ulang ke riwayat Clipboard.
     */
    public void ignoreNextText(String text) {
        if (text != null) {
            this.lastText = text;
            this.lastImageSignature = null;
        }
    }

    /**
     * Menandai gambar yang akan ditaruh ke clipboard oleh Orb sendiri agar polling berikutnya
     * tidak menduplikasinya ke riwayat Clipboard.
     */
    public void ignoreNextImage(Image image) {
        if (image != null) {
            this.lastImageSignature = computeImageSignature(image);
            this.lastText = null;
        }
    }

    private void pollClipboard() {
        try {
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            Transferable contents = clipboard.getContents(null);
            if (contents == null) {
                return;
            }

            if (contents.isDataFlavorSupported(DataFlavor.stringFlavor)) {
                String text = (String) contents.getTransferData(DataFlavor.stringFlavor);
                if (text != null && !text.isBlank() && !Objects.equals(text, lastText)) {
                    lastText = text;
                    lastImageSignature = null;
                    if (onTextCopied != null) {
                        onTextCopied.accept(text);
                    }
                }
            } else if (contents.isDataFlavorSupported(DataFlavor.imageFlavor)) {
                Image image = (Image) contents.getTransferData(DataFlavor.imageFlavor);
                if (image != null) {
                    String signature = computeImageSignature(image);
                    if (signature != null && !Objects.equals(signature, lastImageSignature)) {
                        lastImageSignature = signature;
                        lastText = null;
                        if (onImageCopied != null) {
                            onImageCopied.accept(image);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            // Clipboard Windows kadang terkunci sesaat oleh aplikasi lain; dilewati sampai interval berikutnya.
        }
    }

    /**
     * Menghitung sidik jari cepat (dimensi + grid sampel 12x12 piksel) karena Windows
     * selalu membuat objek Image baru setiap kali clipboard dibaca.
     */
    private static String computeImageSignature(Image image) {
        BufferedImage buf = toBufferedImage(image);
        if (buf == null) {
            return null;
        }
        int w = buf.getWidth();
        int h = buf.getHeight();
        long hash = 1469598103934665603L;
        hash = (hash ^ w) * 1099511628211L;
        hash = (hash ^ h) * 1099511628211L;

        int samples = 12;
        for (int sy = 0; sy < samples; sy++) {
            int y = Math.min(h - 1, (sy * h) / samples);
            for (int sx = 0; sx < samples; sx++) {
                int x = Math.min(w - 1, (sx * w) / samples);
                int rgb = buf.getRGB(x, y);
                hash = (hash ^ rgb) * 1099511628211L;
            }
        }
        return w + "x" + h + ":" + Long.toHexString(hash);
    }

    private static BufferedImage toBufferedImage(Image image) {
        if (image instanceof BufferedImage bi) {
            return bi;
        }
        int w = image.getWidth(null);
        int h = image.getHeight(null);
        if (w <= 0 || h <= 0) {
            return null;
        }
        BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return bi;
    }
}
