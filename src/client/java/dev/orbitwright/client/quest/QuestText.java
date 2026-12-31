package dev.orbitwright.client.quest;

import dev.orbitwright.client.control.OwKeys;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Language;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Texts of the book: {name} becomes the key bound to that action, words between angle brackets light up. */
final class QuestText {
	private static final int KEY = 0xFFC860, BRIGHT = 0xFFFFFF;

	private static Map<String, KeyBinding> keys() {
		GameOptions o = MinecraftClient.getInstance().options;
		return Map.ofEntries(Map.entry("jump", o.jumpKey), Map.entry("sneak", o.sneakKey), Map.entry("sprint", o.sprintKey), Map.entry("forward", o.forwardKey), Map.entry("use", o.useKey), Map.entry("attack", o.attackKey),
				Map.entry("pulsar_right", OwKeys.PULSAR_RIGHT), Map.entry("pulsar_left", OwKeys.PULSAR_LEFT), Map.entry("corebeam", OwKeys.COREBEAM), Map.entry("special", OwKeys.SPECIAL), Map.entry("flight", OwKeys.FLIGHT), Map.entry("hover", OwKeys.HOVER),
				Map.entry("target", OwKeys.TARGET), Map.entry("faceplate", OwKeys.FACEPLATE), Map.entry("recall", OwKeys.RECALL), Map.entry("suit_bay", OwKeys.SUIT_BAY), Map.entry("step_out", OwKeys.STEP_OUT), Map.entry("quests", OwKeys.QUESTS));
	}

	/** One text per paragraph. */
	static List<Text> read(String key) {
		String s = Language.getInstance().get(key, "");
		Map<String, KeyBinding> keys = keys();
		List<Text> out = new ArrayList<>();
		for (String line : s.split("\n")) {
			MutableText t = Text.empty();
			int at = 0;
			while (at < line.length()) {
				int a = line.indexOf('{', at), b = line.indexOf('<', at), n = a < 0 ? b : b < 0 ? a : Math.min(a, b);
				int end = n < 0 ? -1 : line.indexOf(n == a ? '}' : '>', n);
				if (n < 0 || end < 0) {
					t.append(line.substring(at));
					break;
				}
				t.append(line.substring(at, n));
				String word = line.substring(n + 1, end);
				if (n == a) {
					KeyBinding k = keys.get(word);
					t.append((k == null ? Text.literal(word) : Text.literal("[").append(k.getBoundKeyLocalizedText()).append("]")).withColor(KEY));
				} else t.append(Text.literal(word).withColor(BRIGHT));
				at = end + 1;
			}
			out.add(t);
		}
		return out;
	}

	private QuestText() {}
}
