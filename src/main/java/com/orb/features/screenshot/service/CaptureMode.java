package com.orb.features.screenshot.service;

import com.orb.features.screenshot.exception.CaptureFailedException;

import java.awt.AWTException;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.image.BufferedImage;
import java.awt.image.MultiResolutionImage;
import java.util.List;

/**
 * Class Abstract induk untuk seluruh mode Screenshot (inheritance dan polymorphism
 * dengan pola Strategy Pattern).
 * Menyediakan metode abstrak untuk eksekusi capture serta helper protektif untuk inisialisasi Robot
 * dan validasi dimensi area tangkapan bagi seluruh kelas turunannya, serta pengambilan gambar resolusi native (HiDPI).
 */

public abstract class CaptureMode {
    // constants
    private static final int MODAL_HIDE_DELAY_MS = 250;

    // abstract contracts
    public abstract String getModeName();

    public abstract BufferedImage capture() throws CaptureFailedException;

    // protected helpers
    protected Robot createRobot() throws CaptureFailedException {
        try {
            return new Robot();
        } catch (AWTException | SecurityException ex) {
            throw new CaptureFailedException("Failed to initialise system Robot for screen capture.", ex);
        }
    }

    protected void validateArea(Rectangle area) throws CaptureFailedException {
        if (area == null || area.width <= 0 || area.height <= 0) {
            throw new CaptureFailedException("Screen capture area dimensions are invalid or empty.");
        }
    }

    protected BufferedImage captureScreenArea(Rectangle area) throws CaptureFailedException {
        validateArea(area);

        Robot robot = createRobot();
        robot.delay(MODAL_HIDE_DELAY_MS);

        MultiResolutionImage multiResImage = robot.createMultiResolutionScreenCapture(area);
        List<Image> variants = multiResImage.getResolutionVariants();
        Image highestResImage = variants.get(variants.size() - 1);

        if (highestResImage instanceof BufferedImage) {
            return (BufferedImage) highestResImage;
        }

        BufferedImage sharpCapture = new BufferedImage(
                highestResImage.getWidth(null),
                highestResImage.getHeight(null),
                BufferedImage.TYPE_INT_ARGB
        );
        Graphics2D graphics = sharpCapture.createGraphics();
        graphics.drawImage(highestResImage, 0, 0, null);
        graphics.dispose();
        return sharpCapture;
    }

    // object representation
    @Override
    public String toString() {
        return getModeName();
    }
}
