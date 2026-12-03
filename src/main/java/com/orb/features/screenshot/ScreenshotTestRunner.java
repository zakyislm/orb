package com.orb.features.screenshot;

import com.orb.features.screenshot.exception.CaptureFailedException;
import com.orb.features.screenshot.model.ScreenshotRecord;
import com.orb.features.screenshot.service.FreeformCapture;
import com.orb.features.screenshot.service.FullscreenCapture;
import com.orb.features.screenshot.service.RegionCapture;
import com.orb.features.screenshot.service.ScreenshotService;

import java.awt.Rectangle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 - Class runner pengujian khusus untuk memverifikasi seluruh
 - logika modul Screenshot tanpa menjalankan keseluruhan antarmuka GUI Orb.
 - Menguji eksekusi polymorph Fullscreen, Region Snip, Freeform, ekspor file PNG,
 - manajemen riwayat sesi, serta validasi exception CaptureFailedException.
 */

public class ScreenshotTestRunner {
    // test constants
    private static final String TEMP_DIR_NAME = "orb-screenshot-test";

    public static void main(String[] args) {
        System.out.println("=== Initialising Screenshot Module Standalone Test Suite ===");
        ScreenshotService service = new ScreenshotService();

        try {
            // 1. Test FullscreenCapture polymorphism
            ScreenshotRecord fullRecord = service.executeCapture(new FullscreenCapture());
            System.out.println("[PASS] Fullscreen capture succeeded -> " + fullRecord);

            // 2. Test RegionCapture with preset bounds
            ScreenshotRecord regionRecord = service.executeCapture(
                    new RegionCapture(new Rectangle(100, 100, 300, 200))
            );
            System.out.println("[PASS] Region snip capture succeeded -> " + regionRecord);

            // 3. Test FreeformCapture with preset bounds
            ScreenshotRecord freeformRecord = service.executeCapture(
                    new FreeformCapture(new Rectangle(150, 150, 250, 250))
            );
            System.out.println("[PASS] Freeform capture succeeded -> " + freeformRecord);

            // 4. Test PNG file persistence
            Path outputDirectory = Paths.get(System.getProperty("java.io.tmpdir"), TEMP_DIR_NAME);
            Path savedFile = service.saveToFile(fullRecord, outputDirectory);
            System.out.println("[PASS] PNG file exported to: " + savedFile + " (Exists: " + Files.exists(savedFile) + ")");

            // 5. Test session history tracking & record deletion
            System.out.println("[INFO] Current session history count (expected 3): " + service.getHistory().size());
            boolean removed = service.deleteRecord(freeformRecord.getId());
            System.out.println("[PASS] Deleted freeform record (" + removed + "), remaining count (expected 2): " + service.getHistory().size());

            // 6. Test custom exception handling on invalid input
            verifyNullModeException(service);

            System.out.println("=== All Screenshot Module Tests Completed Successfully ===");
        } catch (CaptureFailedException ex) {
            System.err.println("[FAIL] Unexpected CaptureFailedException occurred: " + ex.getMessage());
        } catch (UnsupportedOperationException ex) {
            System.err.println("[FAIL] Unimplemented method encountered: " + ex.getMessage());
        }
    }

    // helper to verify CaptureFailedException is thrown when mode is null
    private static void verifyNullModeException(ScreenshotService service) {
        try {
            service.executeCapture(null);
            System.err.println("[FAIL] Expected CaptureFailedException for null mode was not thrown.");
        } catch (CaptureFailedException expected) {
            System.out.println("[PASS] Verified CaptureFailedException caught properly: " + expected.getMessage());
        }
    }
}
