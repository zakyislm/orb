package com.orb.features.screenshot.service;

import com.orb.features.screenshot.exception.CaptureFailedException;
import com.orb.features.screenshot.model.ScreenshotRecord;

import javax.imageio.ImageIO;
import java.awt.HeadlessException;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 - Service class utama yang mengelola seluruh logika dari modul Screenshot.
 - Menangani eksekusi capture secara polymorphism via CaptureMode, pencatatan riwayat
 - sesi dgn ArrayList, ekspor file PNG ke storage lokal, serta copy
 - gambar ke clipboard sistem Windows.
 */

public class ScreenshotService {
    // constants & attributes
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final String FILE_PREFIX = "orb-shot-";
    private static final String IMAGE_FORMAT = "png";

    private final List<ScreenshotRecord> history = new ArrayList<>();

    // core capture operation (runtime polymorphism)
    public ScreenshotRecord executeCapture(CaptureMode mode) throws CaptureFailedException {
        if (mode == null) {
            throw new CaptureFailedException("Capture mode must not be null.");
        }

        BufferedImage capturedImage = mode.capture();
        if (capturedImage == null) {
            throw new CaptureFailedException("Captured screen image returned empty.");
        }

        ScreenshotRecord record = new ScreenshotRecord(mode.getModeName(), capturedImage);
        history.add(0, record);
        return record;
    }

    // persistence to local PNG file
    public Path saveToFile(ScreenshotRecord record, Path folder) throws CaptureFailedException {
        validateRecord(record);
        if (folder == null) {
            throw new CaptureFailedException("Destination directory path must not be null.");
        }

        try {
            Files.createDirectories(folder);
            Path targetFile = resolveTargetFilePath(folder);

            boolean isWritten = ImageIO.write(record.getImage(), IMAGE_FORMAT, targetFile.toFile());
            if (!isWritten) {
                throw new CaptureFailedException("No suitable image writer found to export PNG file.");
            }

            record.setSavedPath(targetFile);
            return targetFile;
        } catch (IOException ex) {
            throw new CaptureFailedException("Failed to write screenshot file to directory: " + folder, ex);
        }
    }

    // persistence to an explicit user-chosen PNG file path (Save As)
    public Path saveToExactFile(ScreenshotRecord record, Path targetFile) throws CaptureFailedException {
        validateRecord(record);
        if (targetFile == null) {
            throw new CaptureFailedException("Destination file path must not be null.");
        }

        String fileName = targetFile.getFileName() != null ? targetFile.getFileName().toString() : "";
        Path normalizedFile = fileName.toLowerCase().endsWith("." + IMAGE_FORMAT)
                ? targetFile
                : targetFile.resolveSibling(fileName + "." + IMAGE_FORMAT);

        try {
            Path parent = normalizedFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            boolean isWritten = ImageIO.write(record.getImage(), IMAGE_FORMAT, normalizedFile.toFile());
            if (!isWritten) {
                throw new CaptureFailedException("No suitable image writer found to export PNG file.");
            }
            record.setSavedPath(normalizedFile);
            return normalizedFile;
        } catch (IOException ex) {
            throw new CaptureFailedException("Failed to write screenshot file: " + normalizedFile, ex);
        }
    }

    // system clipboard integration
    public void copyToClipboard(ScreenshotRecord record) throws CaptureFailedException {
        validateRecord(record);

        try {
            Transferable imageTransferable = new ImageTransferable(record.getImage());
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(imageTransferable, null);
        } catch (IllegalStateException | HeadlessException ex) {
            throw new CaptureFailedException("System clipboard is currently unavailable or locked by another application.", ex);
        }
    }

    // history management
    public List<ScreenshotRecord> getHistory() {
        return Collections.unmodifiableList(history);
    }

    public boolean deleteRecord(String id) {
        if (id == null || id.isBlank()) {
            return false;
        }
        return history.removeIf(item -> item.getId().equals(id));
    }

    // private helpers
    private void validateRecord(ScreenshotRecord record) throws CaptureFailedException {
        if (record == null || record.getImage() == null) {
            throw new CaptureFailedException("Screenshot record and its image data must not be null.");
        }
    }

    private Path resolveTargetFilePath(Path folder) {
        String timestamp = LocalDateTime.now().format(FILE_TIME);
        Path candidate = folder.resolve(FILE_PREFIX + timestamp + "." + IMAGE_FORMAT);

        int suffix = 1;
        while (Files.exists(candidate)) {
            candidate = folder.resolve(FILE_PREFIX + timestamp + "-" + suffix + "." + IMAGE_FORMAT);
            suffix++;
        }
        return candidate;
    }

    // encapsulated Transferable implementation for system clipboard
    private static final class ImageTransferable implements Transferable {
        private final BufferedImage image;

        private ImageTransferable(BufferedImage image) {
            this.image = image;
        }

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
    }
}
