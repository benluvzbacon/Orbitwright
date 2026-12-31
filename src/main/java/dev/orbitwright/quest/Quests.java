package dev.orbitwright.quest;

import com.google.gson.Gson;
import dev.orbitwright.Orbitwright;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Everything the quest book knows. It is part of the jar, so server and client always agree on it. */
public final class Quests {
	public record Chapter(String id, Item icon, int color, List<Quest> quests) {
		public MutableText title() {
			return Text.translatable("quest.orbitwright.chapter." + id);
		}

		public MutableText about() {
			return Text.translatable("quest.orbitwright.chapter." + id + ".about");
		}
	}

	/** Something to have, something to have done, or something to have read. */
	public record Task(@Nullable Item item, int count, @Nullable String done, @Nullable String fact) {
		public boolean read() {
			return item == null && fact == null;
		}

		public MutableText title() {
			return read() ? Text.translatable("screen.orbitwright.quests.read") : item == null ? Text.translatable("quest.orbitwright.fact." + fact) : new ItemStack(item).getName().copy();
		}
	}

	public record Quest(String id, String chapter, Item icon, float x, float y, boolean big, int xp, List<String> needs, List<Task> tasks, List<ItemStack> rewards) {
		public MutableText title() {
			return Text.translatable("quest.orbitwright." + id);
		}

		public String text() {
			return "quest.orbitwright." + id + ".text";
		}
	}

	public static final Map<String, Quest> ALL = new LinkedHashMap<>();
	public static final List<Chapter> CHAPTERS = new ArrayList<>();

	@Nullable
	public static Quest get(String id) {
		return ALL.get(id);
	}

	// ------------------------------------------------------------------ the file

	private static class File {
		List<ChapterEntry> chapters;
		List<QuestEntry> quests;
	}

	private static class ChapterEntry {
		String id, icon;
		int color;
	}

	private static class QuestEntry {
		String id, chapter, icon;
		float x, y;
		boolean big;
		int xp;
		List<String> needs;
		List<Entry> tasks, rewards;
	}

	private static class Entry {
		String item, done, fact;
		int count;
	}

	private static Item item(String id) {
		return Registries.ITEM.getOrEmpty(Identifier.of(id)).orElseThrow(() -> new IllegalStateException("quest book: there is no item " + id));
	}

	public static void load() {
		try (Reader in = new InputStreamReader(Objects.requireNonNull(Quests.class.getResourceAsStream("/data/orbitwright/quests.json"), "quests.json"), StandardCharsets.UTF_8)) {
			File f = new Gson().fromJson(in, File.class);
			ALL.clear();
			CHAPTERS.clear();
			for (QuestEntry q : f.quests) {
				List<Task> tasks = q.tasks.stream().map(t -> new Task(t.item == null ? null : item(t.item), Math.max(1, t.count), t.done, t.fact)).toList();
				ALL.put(q.id, new Quest(q.id, q.chapter, item(q.icon), q.x, q.y, q.big, q.xp, List.copyOf(q.needs), tasks, q.rewards.stream().map(r -> new ItemStack(item(r.item), r.count)).toList()));
			}
			for (ChapterEntry c : f.chapters) CHAPTERS.add(new Chapter(c.id, item(c.icon), 0xFF000000 | c.color, ALL.values().stream().filter(q -> q.chapter().equals(c.id)).toList()));
		} catch (IOException e) {
			throw new IllegalStateException("quest book", e);
		}
		Orbitwright.LOGGER.info("Quest book: {} quests in {} chapters", ALL.size(), CHAPTERS.size());
	}

	private Quests() {}
}
