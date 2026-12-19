package me.rexsystems.rexHoppers.util;

import me.rexsystems.rexHoppers.config.Settings;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Messages {

    private Messages() {
    }

    /**
     * Builds a placeholder map from pairs: {@code vars("a", 1, "b", "x")}. Values are inserted as
     * MiniMessage, so only pass text from config or numbers here. Text that a player typed goes
     * through {@link TextParser#escapeValue(String)} first.
     */
    public static Map<String, String> vars(Object... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put(String.valueOf(pairs[i]), pairs[i + 1] == null ? "" : String.valueOf(pairs[i + 1]));
        }
        return map;
    }

    public static String fill(String text, Map<String, String> values) {
        if (text == null) {
            return "";
        }
        String result = text;
        if (values != null) {
            for (Map.Entry<String, String> entry : values.entrySet()) {
                result = result.replace("{" + entry.getKey() + "}", entry.getValue());
            }
        }
        return result;
    }

    public static void send(CommandSender sender, Settings settings, String key, Map<String, String> values) {
        if (sender == null) {
            return;
        }
        String message = settings.message(key);
        if (message.isBlank()) {
            return;
        }
        sender.sendMessage(TextParser.parse(fill(message, values)));
    }

    public static void send(CommandSender sender, Settings settings, String key) {
        send(sender, settings, key, null);
    }

    public static void actionBar(Player player, String text) {
        if (player != null && text != null && !text.isBlank()) {
            player.sendActionBar(TextParser.parse(text));
        }
    }

    /** A line for an item name or lore: no italics unless the text asks for them. */
    public static Component item(String text) {
        return TextParser.parse(text).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /**
     * Lore lines with placeholders. A value that contains line breaks (like a list of changes)
     * becomes several lines; a line that ends up empty after a multi-line value is dropped.
     */
    public static List<Component> lore(List<String> lines, Map<String, String> values) {
        List<Component> result = new ArrayList<>();
        for (String line : lines) {
            String filled = fill(line, values);
            boolean hadBlock = !line.equals(filled) && filled.contains("\n");
            for (String part : filled.split("\n", -1)) {
                if (hadBlock && part.isEmpty()) {
                    continue;
                }
                result.add(item(part));
            }
        }
        return result;
    }
}
