package com.orb.features.dropper.service;

import com.orb.core.contracts.Clearable;
import com.orb.core.contracts.Persistable;
import com.orb.core.exception.OrbException;
import com.orb.core.settings.SettingsService;
import com.orb.features.dropper.exception.DropperLimitExceededException;
import com.orb.features.dropper.exception.FileTooLargeException;
import com.orb.features.dropper.model.DocumentDropperItem;
import com.orb.features.dropper.model.DropperItem;
import com.orb.features.dropper.model.GenericDropperItem;
import com.orb.features.dropper.model.ImageDropperItem;

import java.awt.Desktop;
import java.awt.HeadlessException;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Anggota 4 (Modul Dropper) - File 7 dari 10: DropperService.java
 *
 * Peran file ini:
 * Service utama yang menampung seluruh logika bisnis Dropper (SRP) sekaligus
 * mengimplementasikan dua interface: Clearable dan Persistable (ISP).
 * Semua import untuk salin file, hapus file, buka file Windows (Desktop), dan baca
 * folder (Files, Stream) sudah disiapkan lengkap di atas.
 *
 * Langkah pengerjaan di file ini:
 * 1. addFile(File sourceFile):
 *    - Validasi: jika sourceFile == null, !sourceFile.exists(), atau !sourceFile.isFile(),
 *      lempar new OrbException("File tidak valid atau bukan file biasa.").
 *    - Cek kapasitas: jika items.size() >= maxItems, lempar new DropperLimitExceededException(maxItems).
 *    - Cek ukuran: jika sourceFile.length() > maxFileSizeBytes, lempar new FileTooLargeException(...).
 *    - Buat folder storageFolder dengan Files.createDirectories(storageFolder).
 *    - Tentukan targetPath = storageFolder.resolve(sourceFile.getName()), lalu salin dengan
 *      Files.copy(sourceFile.toPath(), targetPath, StandardCopyOption.REPLACE_EXISTING).
 *    - Buat objek subclass lewat createDropperItem(sourceFile.getName(), targetPath, sourceFile.length()).
 *    - Tambahkan ke list items, panggil save(), lalu kembalikan objek DropperItem tersebut.
 *    - Tangkap IOException lalu bungkus menjadi OrbException.
 * 2. openItem(String id):
 *    - Cari item memakai helper findById(id). Jika tidak ketemu, lempar OrbException.
 *    - Buka file dengan aplikasi bawaan Windows memakai Desktop.getDesktop().open(item.getStoredPath().toFile()).
 *    - Tangkap IOException lalu bungkus menjadi OrbException.
 * 3. exportItem(String id, Path destinationFile):
 *    - Cari item berdasarkan id dan validasi destinationFile != null.
 *    - Salin file dari item.getStoredPath() ke destinationFile memakai Files.copy(..., REPLACE_EXISTING).
 *    - Tangkap IOException lalu bungkus menjadi OrbException.
 * 4. removeItem(String id):
 *    - Cari item berdasarkan id. Jika ada, hapus file fisiknya memakai Files.deleteIfExists(item.getStoredPath()),
 *      lalu hapus dari list items dan kembalikan true.
 * 5. clearAll():
 *    - Hapus setiap file fisik milik item di items dengan Files.deleteIfExists(...), lalu panggil items.clear().
 * 6. load():
 *    - Jika Files.exists(storageFolder), baca seluruh file biasa di dalamnya memakai
 *      try (Stream<Path> stream = Files.list(storageFolder)) lalu masukkan ke items memakai
 *      createDropperItem(...) sampai batas maxItems agar isi keranjang tetap ada setelah restart.
 *
 * Setelah file ini selesai, lanjut buka dan jalankan: DropperTestRunner.java
 */
public class DropperService implements Clearable, Persistable {
    private static final Set<String> IMAGE_EXTENSIONS = new HashSet<>(Set.of("png", "jpg", "jpeg", "gif", "webp"));
    private static final Set<String> DOC_EXTENSIONS = new HashSet<>(Set.of("pdf", "doc", "docx", "txt", "xlsx", "pptx"));

    private final List<DropperItem> items = new ArrayList<>();
    private final Path storageFolder;
    private final int maxItems;
    private final long maxFileSizeBytes;

    public DropperService(int maxItems, long maxFileSizeBytes) {
        this(SettingsService.getAppDataDirectory().resolve("dropper"), maxItems, maxFileSizeBytes);
    }

    public DropperService(Path storageFolder, int maxItems, long maxFileSizeBytes) {
        if (storageFolder == null) {
            throw new IllegalArgumentException("Dropper storage folder cannot be null.");
        }
        if (maxItems < 1) {
            throw new IllegalArgumentException("Maximum Dropper capacity must be at least 1 file.");
        }
        if (maxFileSizeBytes < 1) {
            throw new IllegalArgumentException("Dropper file size limit must be greater than 0 bytes.");
        }
        this.storageFolder = storageFolder;
        this.maxItems = maxItems;
        this.maxFileSizeBytes = maxFileSizeBytes;
    }

    public DropperItem addFile(File sourceFile) throws OrbException {
        if (sourceFile == null || !sourceFile.exists() || !sourceFile.isFile()) {
            throw new OrbException("Invalid file or not a regular file.");
        }
        if (items.size() >= maxItems) {
            throw new DropperLimitExceededException(maxItems);
        }
        long fileSize = sourceFile.length();
        if (fileSize > maxFileSizeBytes) {
            throw new FileTooLargeException(sourceFile.getName(), fileSize, maxFileSizeBytes);
        }

        try {
            Files.createDirectories(storageFolder);
            Path targetPath = storageFolder.resolve(sourceFile.getName());
            Files.copy(sourceFile.toPath(), targetPath, StandardCopyOption.REPLACE_EXISTING);
            items.removeIf(existing -> existing.getStoredPath().equals(targetPath));

            DropperItem newItem = createDropperItem(sourceFile.getName(), targetPath, fileSize);
            items.add(newItem);
            save();
            return newItem;
        } catch (IOException ex) {
            throw new OrbException("Failed to save file '" + sourceFile.getName() + "' to Dropper: " + ex.getMessage(), ex);
        }
    }

    protected DropperItem createDropperItem(String fileName, Path storedPath, long sizeBytes) {
        String ext = extractExtension(fileName);
        if (IMAGE_EXTENSIONS.contains(ext)) {
            return new ImageDropperItem(fileName, storedPath, sizeBytes);
        }
        if (DOC_EXTENSIONS.contains(ext)) {
            return new DocumentDropperItem(fileName, storedPath, sizeBytes);
        }
        return new GenericDropperItem(fileName, storedPath, sizeBytes);
    }

    public void openItem(String id) throws OrbException {
        DropperItem item = requireItem(id);
        ensureStoredFileExists(item);
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            throw new OrbException("System does not support opening files directly.");
        }
        try {
            Desktop.getDesktop().open(item.getStoredPath().toFile());
        } catch (IOException | SecurityException | IllegalArgumentException ex) {
            throw new OrbException("Failed to open file '" + item.getFileName() + "': " + ex.getMessage(), ex);
        }
    }

    public void copyItemToClipboard(String id) throws OrbException {
        DropperItem item = requireItem(id);
        ensureStoredFileExists(item);
        try {
            Transferable transferable = new FileTransferable(List.of(item.getStoredPath().toFile()));
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(transferable, null);
        } catch (IllegalStateException | HeadlessException ex) {
            throw new OrbException("Failed to copy file '" + item.getFileName() + "' to clipboard: " + ex.getMessage(), ex);
        }
    }

    public void exportItem(String id, Path destinationFile) throws OrbException {
        if (destinationFile == null) {
            throw new OrbException("Export destination location cannot be null.");
        }
        DropperItem item = requireItem(id);
        ensureStoredFileExists(item);
        try {
            Path parent = destinationFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.copy(item.getStoredPath(), destinationFile, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new OrbException("Failed to export file '" + item.getFileName() + "': " + ex.getMessage(), ex);
        }
    }

    public boolean removeItem(String id) throws OrbException {
        Optional<DropperItem> target = findById(id);
        if (target.isEmpty()) {
            return false;
        }
        DropperItem item = target.get();
        try {
            Files.deleteIfExists(item.getStoredPath());
            items.remove(item);
            save();
            return true;
        } catch (IOException ex) {
            throw new OrbException("Failed to remove file '" + item.getFileName() + "': " + ex.getMessage(), ex);
        }
    }

    public List<DropperItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public int getMaxItems() {
        return maxItems;
    }

    @Override
    public void clearAll() {
        for (DropperItem item : items) {
            try {
                Files.deleteIfExists(item.getStoredPath());
            } catch (IOException ex) {
                System.err.println("[Dropper] Failed to remove file " + item.getStoredPath() + ": " + ex.getMessage());
            }
        }
        items.clear();
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    @Override
    public void save() throws OrbException {
        // File sudah tersalin langsung di storageFolder sehingga load() cukup membaca folder tersebut.
    }

    @Override
    public void load() throws OrbException {
        items.clear();
        if (!Files.exists(storageFolder) || !Files.isDirectory(storageFolder)) {
            return;
        }
        try (Stream<Path> stream = Files.list(storageFolder)) {
            List<Path> storedFiles = stream
                    .filter(Files::isRegularFile)
                    .sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase()))
                    .limit(maxItems)
                    .toList();
            for (Path file : storedFiles) {
                items.add(createDropperItem(file.getFileName().toString(), file, Files.size(file)));
            }
        } catch (IOException ex) {
            throw new OrbException("Failed to load Dropper files from storage folder: " + ex.getMessage(), ex);
        }
    }

    private DropperItem requireItem(String id) throws OrbException {
        return findById(id)
                .orElseThrow(() -> new OrbException("Dropper item with the specified ID was not found."));
    }

    private void ensureStoredFileExists(DropperItem item) throws OrbException {
        if (Files.notExists(item.getStoredPath())) {
            throw new OrbException("File '" + item.getFileName() + "' is no longer found in storage.");
        }
    }

    private static final class FileTransferable implements Transferable {
        private final List<File> files;

        private FileTransferable(List<File> files) {
            this.files = List.copyOf(files);
        }

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[] { DataFlavor.javaFileListFlavor };
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.javaFileListFlavor.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return files;
        }
    }

    protected Optional<DropperItem> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        for (DropperItem item : items) {
            if (item.getId().equals(id)) {
                return Optional.of(item);
            }
        }
        return Optional.empty();
    }

    private String extractExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase();
    }
}
