package com.orb.features.screenshot.service;

import com.orb.core.utils.ScreenSelectionOverlay;
import com.orb.features.screenshot.exception.CaptureFailedException;

import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

/**
 - Subclass dari CaptureMode utk menangani mode SS bebas (Freeform).
 - Memanfaatkan ScreenSelectionOverlay utk mengambil area pilihan user dan mengeksekusi
 - tangkapan layar resolusi penuh melalui helper class induk.
 */

public class FreeformCapture extends CaptureMode {
    // attributes
    private final Rectangle presetArea;

    // constructors
    public FreeformCapture() {
        this(null);
    }

    public FreeformCapture(Rectangle presetArea) {
        this.presetArea = (presetArea != null) ? new Rectangle(presetArea) : null;
    }

    // mode identifier
    @Override
    public String getModeName() {
        return "Freeform";
    }

    // capture execution
    @Override
    public BufferedImage capture() throws CaptureFailedException {
        if (presetArea != null) {
            return captureScreenArea(new Rectangle(presetArea));
        }

        Polygon lassoPolygon = ScreenSelectionOverlay.selectFreehandPath().orElseThrow(
                () -> new CaptureFailedException("Freeform lasso capture was cancelled by the user.")
        );

        Rectangle bounds = lassoPolygon.getBounds();
        BufferedImage rawCapture = captureScreenArea(bounds);
        return applyFreehandMask(rawCapture, lassoPolygon, bounds);
    }

    // private helper to clip captured image to the freehand lasso polygon (HiDPI-aware)
    private BufferedImage applyFreehandMask(BufferedImage source, Polygon polygon, Rectangle bounds) {
        Polygon localPolygon = new Polygon(polygon.xpoints, polygon.ypoints, polygon.npoints);
        localPolygon.translate(-bounds.x, -bounds.y);

        double scaleX = (double) source.getWidth() / bounds.width;
        double scaleY = (double) source.getHeight() / bounds.height;
        Shape scaledLasso = AffineTransform.getScaleInstance(scaleX, scaleY)
                .createTransformedShape(localPolygon);

        BufferedImage maskedImage = new BufferedImage(
                source.getWidth(),
                source.getHeight(),
                BufferedImage.TYPE_INT_ARGB
        );
        Graphics2D g2 = maskedImage.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setClip(scaledLasso);
        g2.drawImage(source, 0, 0, null);
        g2.dispose();

        return maskedImage;
    }
}