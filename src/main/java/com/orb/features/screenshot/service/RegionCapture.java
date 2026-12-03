package com.orb.features.screenshot.service;

import com.orb.core.utils.ScreenSelectionOverlay;
import com.orb.features.screenshot.exception.CaptureFailedException;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Optional;

/**
 - Subclass dari CaptureMode utk menangkap area persegi tertentu (Region Snip) pilihan user.
 - Mendukung area preset via constructor overloading maupun seleksi interaktif melalui
 - ScreenSelectionOverlay sebelum mengeksekusi tangkapan layar resolusi penuh.
 */

public class RegionCapture extends CaptureMode {
    private final Rectangle presetArea;

    public RegionCapture() {
        this(null);
    }

    public RegionCapture(Rectangle presetArea) {
        this.presetArea = (presetArea != null) ? new Rectangle(presetArea) : null;
    }

    public Optional<Rectangle> getPresetArea() {
        return Optional.ofNullable(presetArea).map(Rectangle::new);
    }

    @Override
    public String getModeName() {
        return "Region Snip";
    }

    @Override
    public BufferedImage capture() throws CaptureFailedException {
        Optional<Rectangle> selection = (presetArea != null)
                ? Optional.of(new Rectangle(presetArea))
                : ScreenSelectionOverlay.selectArea();

        Rectangle targetRegion = selection.orElseThrow(
                () -> new CaptureFailedException("Region selection was cancelled by the user.")
        );
        return captureScreenArea(targetRegion);
    }
}
