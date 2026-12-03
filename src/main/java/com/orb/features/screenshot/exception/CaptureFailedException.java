package com.orb.features.screenshot.exception;

import com.orb.core.exception.OrbException;

/**
 * Exception ini khusus untuk menangani seluruh error pada modul Screenshot,
 * cth. kegagalan inisialisasi Robot, pembatalan ss area oleh pengguna,
 * kesalahan penyimpanan file, maupun error saat akses clipboard sistem.
 */

public class CaptureFailedException extends OrbException {
    private static final long serialVersionUID = 1L;
    private static final String DEFAULT_MESSAGE = "The screenshot operation failed to execute.";

    // constructor
    public CaptureFailedException(String message) {
        super(normalizeMessage(message));
    }

    // constructor with root cause
    public CaptureFailedException(String message, Throwable cause) {
        super(normalizeMessage(message), cause);
    }

    // helper method for make sure the except. msg isnt blank/nullkosong
    private static String normalizeMessage(String message) {
        if (message == null || message.isBlank()) {
            return DEFAULT_MESSAGE;
        }
        return message;
    }
}
