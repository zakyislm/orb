package com.orb.features.clipboard.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Anggota 3 (Modul Clipboard) - File 5 dari 9: SymbolCatalog.java
 *
 * Menyimpan katalog emoji, simbol unicode (panah, matematika, mata uang, tanda baca),
 * dan kaomoji berkategori lengkap beserta pelacakan item Recent dan tag pencarian.
 */
public class SymbolCatalog {
    private static final int MAX_RECENTS = 14;

    private final Map<String, List<String>> categories = new LinkedHashMap<>();
    private final Map<String, List<String>> emojiGroups = new LinkedHashMap<>();
    private final Map<String, List<String>> symbolGroups = new LinkedHashMap<>();
    private final Map<String, List<String>> kaomojiGroups = new LinkedHashMap<>();
    private final Map<String, Deque<String>> recentsByTab = new HashMap<>();
    private final Map<String, String> searchTags = new HashMap<>();

    public SymbolCatalog() {
        emojiGroups.put("Smileys & People", List.of(
                "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂",
                "🙂", "🙃", "😉", "😊", "😇", "🥰", "😍", "🤩",
                "😘", "😗", "😚", "😙", "😋", "😛", "😜", "🤪",
                "😝", "🤑", "🤗", "🤭", "🤫", "🤔", "🤐", "🤨",
                "😐", "😑", "😶", "😏", "😒", "🙄", "😬", "😌",
                "😔", "😪", "🤤", "😴", "😷", "🤒", "🤕", "🤢",
                "🤮", "🤧", "🥵", "🥶", "🥴", "😵", "🤯", "🤠",
                "🥳", "😎", "🤓", "🧐", "😕", "😟", "🙁", "😮",
                "😯", "😲", "😳", "🥺", "😦", "😧", "😨", "😰",
                "😥", "😢", "😭", "😱", "😖", "😣", "😞", "😓",
                "😩", "😫", "😤", "😡", "😠", "🤬", "😈", "👿",
                "💀", "💩", "🤡", "👹", "👻", "👽", "👾", "🤖"
        ));
        emojiGroups.put("Gestures & Hearts", List.of(
                "👋", "🤚", "🖐️", "✋", "🖖", "👌", "✌️", "🤞",
                "🤟", "🤘", "🤙", "👈", "👉", "👆", "👇", "☝️",
                "👍", "👎", "✊", "👊", "🤛", "🤜", "👏", "🙌",
                "👐", "🤲", "🤝", "🙏", "✍️", "💅", "💪", "👀",
                "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍",
                "🤎", "💔", "❣️", "💕", "💞", "💓", "💗", "💖",
                "💘", "💝", "💟", "✨", "🔥", "💥", "💯", "💫"
        ));
        emojiGroups.put("Animals & Nature", List.of(
                "🐶", "🐱", "🐭", "🐹", "🐰", "🦊", "🐻", "🐼",
                "🐨", "🐯", "🦁", "🐮", "🐷", "🐸", "🐵", "🙈",
                "🙉", "🙊", "🐔", "🐧", "🐦", "🐤", "🦅", "🦉",
                "🐺", "🦄", "🐝", "🦋", "🐌", "🐞", "🐢", "🐍",
                "🐙", "🐠", "🐬", "🐳", "🦈", "🐊", "🦖", "🐉",
                "🌵", "🌲", "🌳", "🌴", "🌱", "🌿", "🍀", "🍁",
                "🌸", "🌺", "🌻", "🌹", "🌷", "☀️", "🌙", "⭐",
                "🌟", "☁️", "⛅", "⛈️", "🌈", "❄️", "💧", "🌊"
        ));
        emojiGroups.put("Food & Drink", List.of(
                "🍏", "🍎", "🍐", "🍊", "🍋", "🍌", "🍉", "🍇",
                "🍓", "🍒", "🍑", "🥭", "🍍", "🥥", "🥝", "🍅",
                "🥑", "🥦", "🌽", "🌶️", "🥕", "🥔", "🍞", "🥐",
                "🧀", "🥚", "🍳", "🥞", "🍗", "🍔", "🍟", "🍕",
                "🌭", "🥪", "🌮", "🌯", "🍜", "🍝", "🍣", "🍤",
                "🍙", "🍚", "🍛", "🍡", "🍦", "🍩", "🍪", "🎂",
                "🍰", "🍫", "🍬", "🍭", "☕", "🍵", "🥤", "🍺",
                "🍻", "🥂", "🍷", "🍹"
        ));
        emojiGroups.put("Activities & Travel", List.of(
                "⚽", "🏀", "🏈", "⚾", "🎾", "🏐", "🎱", "🏓",
                "🏸", "🥊", "🎯", "🎳", "🎮", "🕹️", "🎲", "♟️",
                "🎨", "🎬", "🎤", "🎧", "🎼", "🎹", "🎸", "🥁",
                "🏆", "🥇", "🥈", "🥉", "🏅", "🎖️", "🎉", "🎊",
                "🎈", "🎁", "🚗", "🚕", "🚌", "🚑", "🚓", "🚲",
                "🛵", "🚄", "✈️", "🚀", "🛸", "🚢", "⚓", "⛽",
                "🏠", "🏢", "🏫", "🏥", "🏖️", "🏝️", "🏔️", "🗺️"
        ));
        emojiGroups.put("Objects & Symbols", List.of(
                "⌚", "📱", "💻", "⌨️", "🖥️", "🖨️", "🖱️", "💾",
                "💿", "📷", "🎥", "📞", "📺", "📻", "⏰", "⏳",
                "🔋", "🔌", "💡", "🔦", "💸", "💵", "💳", "💎",
                "🔧", "🔨", "⚙️", "🔗", "📎", "📌", "📍", "✂️",
                "📝", "✏️", "📖", "📚", "📅", "📊", "📈", "📉",
                "📁", "📂", "🔒", "🔓", "🔑", "🔔", "📣", "💬",
                "💭", "🔍", "🔎", "✅", "❌", "⚠️", "🚫", "❓",
                "❗", "➕", "➖", "➗", "✖️", "♻️", "✔️", "☑️"
        ));

        symbolGroups.put("Arrows", List.of(
                "→", "←", "↑", "↓", "↔", "↕", "↗", "↘",
                "↙", "↖", "⇒", "⇐", "⇑", "⇓", "⇔", "⇕",
                "↩", "↪", "↺", "↻", "⇄", "⇅", "➔", "➜",
                "➡", "➤", "➥", "➦", "▶", "◀", "▲", "▼"
        ));
        symbolGroups.put("Math & Logic", List.of(
                "+", "−", "×", "÷", "±", "∓", "=", "≠",
                "≈", "≡", "≤", "≥", "≪", "≫", "∞", "√",
                "∑", "∏", "∫", "∂", "∇", "∝", "∴", "∵",
                "∀", "∃", "∈", "∉", "∩", "∪", "⊂", "⊃",
                "⊆", "⊇", "¬", "∧", "∨", "⊕", "⊗", "⊥",
                "∥", "∠", "°", "′", "″", "‰", "½", "¼"
        ));
        symbolGroups.put("Greek & Science", List.of(
                "α", "β", "γ", "δ", "ε", "ζ", "η", "θ",
                "ι", "κ", "λ", "μ", "ν", "ξ", "π", "ρ",
                "σ", "τ", "υ", "φ", "χ", "ψ", "ω", "Γ",
                "Δ", "Θ", "Λ", "Ξ", "Π", "Σ", "Φ", "Ψ",
                "Ω", "℃", "℉", "Å", "ℓ", "ℝ", "ℕ", "ℤ"
        ));
        symbolGroups.put("Currency", List.of(
                "$", "€", "£", "¥", "₩", "₿", "¢", "₹",
                "₽", "฿", "₫", "₱", "₦", "₴", "₪", "₡",
                "₵", "₸", "₺", "¤", "ƒ"
        ));
        symbolGroups.put("Punctuation & Shapes", List.of(
                "•", "·", "…", "—", "–", "§", "¶", "†",
                "‡", "©", "®", "™", "№", "¿", "¡", "«",
                "»", "“", "”", "‘", "’", "✓", "✔", "✗",
                "✘", "★", "☆", "✦", "✧", "◆", "◇", "■",
                "□", "▪", "▫", "●", "○", "◉", "◎", "△",
                "▽", "◁", "▷", "♠", "♥", "♦", "♣", "♤",
                "♡", "♢", "♧", "♪", "♫", "♩", "♬", "☀"
        ));

        kaomojiGroups.put("Happy & Cute", List.of(
                "^_^", "^o^", "^-^", "(*^_^*)",
                "\\(^o^)/", "(^_^)b", "\\(^_^)/", "^3^",
                "(*^o^*)", "(^_~)", "^_~", "UwU",
                "OwO", ":3", "=3", ":D",
                "xD", "XD", "=D", ":)",
                "=)", "<3", "o/", "\\o/"
        ));
        kaomojiGroups.put("Chill & Reactions", List.of(
                "(-_-)", "(-.-)", "(-_-) zzz", "~(-_-)~",
                "(¬_¬)", "\\_(o_o)_/", "¯\\_(o_o)_/¯", "B)",
                "8)", "(*_*)", "($_$)", "(@_@)",
                "(o_o)", "(O_O)", "(0_0)", "o_O",
                "O_o", "0_o", "(-_+)", "(B_B)"
        ));
        kaomojiGroups.put("Sad & Apologetic", List.of(
                "T_T", "(T_T)", "ToT", ";_;",
                ";-;", "(;_;)", ":'(", "=(",
                ":(", "</3", "(-_-')", "(-.-')",
                "(._.)", "._.", "v_v", "(u_u)",
                ">_<'", "(-_-;)"
        ));
        kaomojiGroups.put("Angry & Playful", List.of(
                ">_<", "(>_<)", ">:(", ">:[",
                ":@", "(-_-#)", "(>_>)", "(<_<)",
                ">_>", "<_<", ":P", "xP",
                ";P", "=P", ":O", ":S",
                ":/", ":\\", ":|", "(-_-\")"
        ));

        // Pertahankan peta kategori datar agar kontrak getCategories() & ClipboardTestRunner tetap kompatibel
        categories.put("Emojis", flattenGroups(emojiGroups));
        categories.put("Arrows & Math", flattenGroups(Map.of(
                "Arrows", symbolGroups.get("Arrows"),
                "Math & Logic", symbolGroups.get("Math & Logic"))));
        categories.put("Currency", symbolGroups.get("Currency"));
        categories.put("Punctuation & Shapes", symbolGroups.get("Punctuation & Shapes"));
        categories.put("Kaomoji", flattenGroups(kaomojiGroups));

        registerSearchTags();
    }

    private void registerSearchTags() {
        tag("😀😃😄😁😆😅😊🙂😇", "smile happy grin joy");
        tag("😂🤣", "laugh lol haha rofl cry");
        tag("😍🥰😘❤️🧡💛💚💙💜💖💕", "love heart crush kiss");
        tag("😎🤓🧐🤩🥳", "cool nerd party star sunglasses");
        tag("😢😭🥺😞😔😟😕", "sad cry tears sorry");
        tag("😤😠😡🤬😈", "angry mad rage devil");
        tag("🤔🤨🙄😬", "think hmm skeptical awkward");
        tag("👍👎👏🙌🤝🙏👌💪", "thumbs up down clap pray ok hand thanks");
        tag("🔥✨⚡🚀💡🎉✅❌⚠️⭐☕", "fire sparkle bolt rocket idea party check cross warn star coffee");
        tag("→←↑↓↔↕↗↘⇒⇐⇔", "arrow direction left right up down");
        tag("×÷±°∞≈≠≤≥√∑∏∫∂πΔλΩµ", "math plus minus degree infinity pi delta lambda omega micro integral");
        tag("$€£¥₩₿¢₹₽฿₫₱₦₴", "money currency dollar euro pound yen won bitcoin rupee ruble baht peso");
        tag("★☆◆◇■□●○▲△♠♥♦♣♪♫©®™§¶†‡‰℃℉", "star diamond square circle triangle card heart music copyright trademark celsius");
        tagItems(List.of("\\_(o_o)_/", "(-_-)", "(-_-) zzz", "(¬_¬)", "~(-_-)~"), "shrug idk chill bored sleep");
        tagItems(List.of(">:(", ">_<", "(>_<)", "(-.-')", ">_>", "<_<"), "angry mad frustrated annoyed sideeye");
        tagItems(List.of("^_^", "^o^", "(*^_^*)", "\\(^o^)/", "(^_^)b", "UwU", "OwO", ":3", ":D", "xD", "<3", "o/"), "happy cute smile love wave");
        tagItems(List.of("T_T", "(T_T)", ";_;", ";-;", ":'(", "</3"), "cry sad tears heartbroken");
        tagItems(List.of("o_O", "0_o", "(o_o)", "(@_@)", "($_$)", "(*_*)", "B)"), "shocked money cool confused star");
    }

    private void tagItems(List<String> items, String keywords) {
        for (String item : items) {
            searchTags.merge(item, keywords, (a, b) -> a + " " + b);
        }
    }

    private void tag(String symbols, String keywords) {
        int i = 0;
        while (i < symbols.length()) {
            int cp = symbols.codePointAt(i);
            int charCount = Character.charCount(cp);
            String token = symbols.substring(i, i + charCount);
            searchTags.merge(token, keywords, (a, b) -> a + " " + b);
            i += charCount;
        }
        searchTags.merge(symbols, keywords, (a, b) -> a + " " + b);
    }

    private static List<String> flattenGroups(Map<String, List<String>> groups) {
        List<String> all = new ArrayList<>();
        for (List<String> items : groups.values()) {
            all.addAll(items);
        }
        return Collections.unmodifiableList(all);
    }

    public Set<String> getCategories() {
        return Collections.unmodifiableSet(categories.keySet());
    }

    public List<String> getSymbolsByCategory(String category) {
        return categories.getOrDefault(category, Collections.emptyList());
    }

    public Map<String, List<String>> getEmojiGroups() {
        return Collections.unmodifiableMap(emojiGroups);
    }

    public Map<String, List<String>> getSymbolGroups() {
        return Collections.unmodifiableMap(symbolGroups);
    }

    public Map<String, List<String>> getKaomojiGroups() {
        return Collections.unmodifiableMap(kaomojiGroups);
    }

    public void recordRecent(String tabKey, String symbol) {
        if (tabKey == null || symbol == null || symbol.isBlank()) {
            return;
        }
        Deque<String> deque = recentsByTab.computeIfAbsent(tabKey, k -> new ArrayDeque<>());
        deque.remove(symbol);
        deque.addFirst(symbol);
        while (deque.size() > MAX_RECENTS) {
            deque.removeLast();
        }
    }

    public List<String> getRecents(String tabKey) {
        Deque<String> deque = recentsByTab.get(tabKey);
        if (deque == null || deque.isEmpty()) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(new ArrayList<>(deque));
    }

    public boolean matchesSearch(String symbol, String groupName, String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (symbol.toLowerCase(Locale.ROOT).contains(q)) {
            return true;
        }
        if (groupName != null && groupName.toLowerCase(Locale.ROOT).contains(q)) {
            return true;
        }
        String tags = searchTags.get(symbol);
        if (tags != null && tags.contains(q)) {
            return true;
        }
        if (symbol.length() >= 1) {
            int cp = symbol.codePointAt(0);
            String first = new String(Character.toChars(cp));
            String cpTags = searchTags.get(first);
            if (cpTags != null && cpTags.contains(q)) {
                return true;
            }
            String unicodeName = Character.getName(cp);
            if (unicodeName != null && unicodeName.toLowerCase(Locale.ROOT).contains(q)) {
                return true;
            }
        }
        return false;
    }
}
