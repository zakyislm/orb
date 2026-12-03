package com.orb.features.screenshot.service;

import com.orb.features.screenshot.exception.CaptureFailedException;

import java.awt.Dimension;
import java.awt.HeadlessException;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;

/**
 - Subclass dari CaptureMode utk menangkap seluruh layar monitor utama (Fullscreen).
 - Mengambil dimensi resolusi layar aktif melalui Toolkit dan mengeksekusi tangkapan layar
 - beresolusi penuh menggunakan helper captureScreenArea dari class induk.
 */

public class FullscreenCapture extends CaptureMode {
    @Override
    public String getModeName() {
        return "Fullscreen";
    }

    @Override
    public BufferedImage capture() throws CaptureFailedException {
        try {
            Dimension screenDimension = Toolkit.getDefaultToolkit().getScreenSize();
            Rectangle fullScreenArea = new Rectangle(0, 0, screenDimension.width, screenDimension.height);
            return captureScreenArea(fullScreenArea);
        } catch (HeadlessException ex) {
            throw new CaptureFailedException("Unable to detect primary display dimensions in a headless environment.", ex);
        }
    }
}
