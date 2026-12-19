package me.rexsystems.rexStacker.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Renders config text that uses MiniMessage tags such as {@code <amount>} and {@code <name>}. */
public final class Texts {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private Texts() {
    }

    public static Component render(String format, Map<String, String> values, Map<String, Component> components) {
        if (format == null || format.isEmpty()) {
            return Component.empty();
        }
        TagResolver.Builder builder = TagResolver.builder();
        if (values != null) {
            values.forEach((key, value) -> builder.resolver(Placeholder.unparsed(key, value == null ? "" : value)));
        }
        if (components != null) {
            components.forEach((key, value) -> builder.resolver(Placeholder.component(key, value)));
        }
        try {
            return MINI.deserialize(TextParser.normalize(format), builder.build());
        } catch (Exception ignored) {
            return Component.text(format);
        }
    }

    public static Component amountName(String format, String amount, Component name) {
        return render(format, Map.of("amount", amount), Map.of("name", name));
    }

    /** Item names and lore are italic by default in the client; config text should not be. */
    public static Component item(Component component) {
        return component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static List<Component> itemLines(List<String> lines, Map<String, String> values, Map<String, Component> components) {
        List<Component> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            out.add(item(render(line, values, components)));
        }
        return out;
    }
}
