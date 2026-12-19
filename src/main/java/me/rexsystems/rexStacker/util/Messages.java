package me.rexsystems.rexStacker.util;

import me.rexsystems.rexStacker.config.Settings;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;

import java.util.Map;

public final class Messages {

    private Messages() {
    }

    public static Component parse(String input, Map<String, String> placeholders) {
        return TextParser.parse(TextParser.apply(input, placeholders));
    }

    /**
     * Sends a configured message. Values in {@code trusted} are already MiniMessage
     * (for example a color's display name) and are inserted as is. Values in
     * {@code plain} come from players and are escaped first.
     */
    public static void send(CommandSender sender, Settings settings, String key,
                            Map<String, String> trusted, Map<String, String> plain) {
        if (sender == null) {
            return;
        }
        String message = settings.message(key);
        if (message.isBlank()) {
            return;
        }
        if (plain != null && !plain.isEmpty()) {
            message = TextParser.apply(message, plain);
        }
        if (trusted != null) {
            for (Map.Entry<String, String> entry : trusted.entrySet()) {
                message = message.replace("{" + entry.getKey() + "}", entry.getValue());
            }
        }
        sender.sendMessage(TextParser.parse(message));
    }

    public static void send(CommandSender sender, Settings settings, String key) {
        send(sender, settings, key, null, null);
    }
}
