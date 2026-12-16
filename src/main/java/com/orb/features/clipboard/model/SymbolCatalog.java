package com.orb.features.clipboard.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Anggota 3 (Modul Clipboard) - File 5 dari 9: SymbolCatalog.java
 *
 * Peran file ini:
 * Menyimpan katalog emoji, simbol unicode (panah, matematika, mata uang), dan kaomoji
 * memakai Collection LinkedHashMap<String, List<String>>.
 *
 * Langkah pengerjaan di file ini:
 * 1. Pada constructor SymbolCatalog():
 *    - Lengkapi daftar kategori dan isinya (boleh tambah kategori seperti "Matematika"
 *      atau "Mata uang" dengan simbol yang jarang ada di keyboard biasa).
 * 2. Getter getCategories() dan getSymbolsByCategory(...) sudah melindungi collection
 *    internal agar tidak bisa diubah sembarangan dari luar class.
 *
 * Setelah file ini selesai, lanjut buka: service/ClipboardManager.java
 */

public class SymbolCatalog {
    private final Map<String, List<String>> categories = new LinkedHashMap<>();

    public SymbolCatalog() {
        categories.put("Emojis", List.of(
                "😀", "😂", "😍", "🥳", "😎", "🤔", "👍", "🙏", "🔥", "🎉", "❤️", "✨", "🚀", "💡", "✅", "⚡"
        ));
        categories.put("Arrows & Math", List.of(
                "→", "←", "↑", "↓", "↔", "⇒", "✓", "✗", "×", "÷", "±", "°", "∞", "•", "≈", "≠", "≤", "≥"
        ));
        categories.put("Currency", List.of(
                "Rp", "$", "€", "£", "¥", "₩", "₿", "¢"
        ));
        categories.put("Kaomoji", List.of(
                "¯\\_(ツ)_/¯", "(•_•)", "(づ｡◕‿‿◕｡)づ", "(╯°□°)╯︵ ┻━┻", "(¬_¬)", "(ᵔᴥᵔ)", "(•‿•)", "(ಥ﹏ಥ)"
        ));
    }

    public Set<String> getCategories() {
        return Collections.unmodifiableSet(categories.keySet());
    }

    public List<String> getSymbolsByCategory(String category) {
        return categories.getOrDefault(category, Collections.emptyList());
    }
}
