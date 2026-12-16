package com.orb.features.clipboard;

import com.orb.core.contracts.AbstractFeatureModule;
import com.orb.core.settings.AppSettings;
import com.orb.core.utils.ClipboardWatcher;
import com.orb.features.clipboard.model.ImageClipboardEntry;
import com.orb.features.clipboard.model.SymbolCatalog;
import com.orb.features.clipboard.model.TextClipboardEntry;
import com.orb.features.clipboard.service.ClipboardManager;
import com.orb.ui.panels.ClipboardPanel;

import javax.swing.JPanel;

/**
 * Anggota 3 (Modul Clipboard): pintu masuk modul Clipboard yang menghubungkan ClipboardManager
 * dan SymbolCatalog ke ClipboardPanel (di package com.orb.ui.panels).
 *
 * Langkah pengerjaan di file ini (setelah ClipboardManager.addEntry() selesai):
 * - Aktifkan ClipboardWatcher di method onAppStart() dengan interval 800 ms agar salinan Ctrl+C
 *   Windows otomatis masuk ke ClipboardManager.
 */

public class ClipboardFeature extends AbstractFeatureModule {
    private final ClipboardManager manager;
    private final SymbolCatalog symbolCatalog = new SymbolCatalog();
    private ClipboardWatcher watcher;

    public ClipboardFeature(AppSettings settings) {
        super("clipboard", "Clipboard", "clipboard", settings);
        int limit = settings != null ? settings.getClipboardMaxHistory() : 10;
        this.manager = new ClipboardManager(limit);
    }

    @Override
    public void onAppStart() {
        watcher = new ClipboardWatcher(
                800,
                text -> manager.addEntry(new TextClipboardEntry(text)),
                image -> manager.addEntry(new ImageClipboardEntry(image))
        );
        watcher.start();
    }

    @Override
    public void onAppShutdown() {
        if (watcher != null) {
            watcher.stop();
        }
    }

    @Override
    public JPanel createContentPanel() {
        return new ClipboardPanel(manager, symbolCatalog, getSettings(), watcher);
    }
}
