package dev.orbitwright.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.orbitwright.registry.ModAttachments;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * How far one player has come. Never changed in place: every step makes a new one, which the attachment then saves and sends to its owner.
 *
 * @param facts    what has happened, whether or not a quest asks for it yet
 * @param best     most pieces ever carried at once, per task ("quest#number")
 * @param pinned   the quest on the screen, empty to follow the book
 * @param book     whether the player has been given the book
 */
public record QuestLog(Set<String> done, Set<String> claimed, Set<String> facts, Map<String, Integer> best, String pinned, boolean book) {
	public static final QuestLog EMPTY = new QuestLog(Set.of(), Set.of(), Set.of(), Map.of(), "", false);
	private static final Codec<Set<String>> NAMES = Codec.STRING.listOf().xmap(Set::copyOf, s -> s.stream().sorted().toList());
	public static final Codec<QuestLog> CODEC = RecordCodecBuilder.create(i -> i.group(
			NAMES.optionalFieldOf("done", Set.of()).forGetter(QuestLog::done), NAMES.optionalFieldOf("claimed", Set.of()).forGetter(QuestLog::claimed), NAMES.optionalFieldOf("facts", Set.of()).forGetter(QuestLog::facts),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("best", Map.of()).forGetter(QuestLog::best), Codec.STRING.optionalFieldOf("pinned", "").forGetter(QuestLog::pinned), Codec.BOOL.optionalFieldOf("book", false).forGetter(QuestLog::book)
	).apply(i, QuestLog::new));
	public static final PacketCodec<RegistryByteBuf, QuestLog> PACKET_CODEC = PacketCodec.of(QuestLog::write, QuestLog::read);

	private void write(RegistryByteBuf buf) {
		for (Set<String> s : List.of(done, claimed, facts)) buf.writeCollection(s, PacketByteBuf::writeString);
		buf.writeMap(best, PacketByteBuf::writeString, PacketByteBuf::writeVarInt);
		buf.writeString(pinned);
		buf.writeBoolean(book);
	}

	private static QuestLog read(RegistryByteBuf buf) {
		return new QuestLog(buf.readCollection(HashSet::new, PacketByteBuf::readString), buf.readCollection(HashSet::new, PacketByteBuf::readString), buf.readCollection(HashSet::new, PacketByteBuf::readString),
				buf.readMap(HashMap::new, PacketByteBuf::readString, PacketByteBuf::readVarInt), buf.readString(), buf.readBoolean());
	}

	public static QuestLog of(PlayerEntity p) {
		return p.getAttachedOrElse(ModAttachments.QUESTS, EMPTY);
	}

	public boolean done(Quests.Quest q) {
		return done.contains(q.id());
	}

	public boolean claimed(Quests.Quest q) {
		return claimed.contains(q.id());
	}

	/** Finished, and its reward is still waiting. */
	public boolean waiting(Quests.Quest q) {
		return done(q) && !claimed(q);
	}

	/** Everything that should come first is done. */
	public boolean open(Quests.Quest q) {
		return done.containsAll(q.needs());
	}

	public static String key(Quests.Quest q, int task) {
		return q.id() + "#" + task;
	}

	/** Progress of one task, between 0 and what it asks for. */
	public int progress(Quests.Quest q, int task) {
		Quests.Task t = q.tasks().get(task);
		int goal = t.item() == null ? 1 : t.count();
		if (done(q)) return goal;
		if (t.fact() != null) return facts.contains(t.fact()) ? 1 : 0;
		return Math.min(goal, best.getOrDefault(key(q, task), 0));
	}

	public QuestLog withDone(Set<String> now) {
		return new QuestLog(Set.copyOf(now), claimed, facts, best, now.contains(pinned) ? "" : pinned, book);
	}

	public QuestLog withClaimed(Set<String> now) {
		return new QuestLog(done, Set.copyOf(now), facts, best, pinned, book);
	}

	public QuestLog withFacts(Set<String> now) {
		return new QuestLog(done, claimed, Set.copyOf(now), best, pinned, book);
	}

	public QuestLog withBest(Map<String, Integer> now) {
		return new QuestLog(done, claimed, facts, Map.copyOf(now), pinned, book);
	}

	public QuestLog withPinned(String quest) {
		return new QuestLog(done, claimed, facts, best, quest, book);
	}

	public QuestLog withBook() {
		return new QuestLog(done, claimed, facts, best, pinned, true);
	}

	/** What the screen should remind of: the chosen quest, or the first one that is open. */
	public Quests.Quest next() {
		Quests.Quest chosen = Quests.get(pinned);
		if (chosen != null && !done(chosen)) return chosen;
		for (Quests.Quest q : Quests.ALL.values()) if (!done(q) && open(q)) return q;
		for (Quests.Quest q : Quests.ALL.values()) if (!done(q)) return q;
		return null;
	}
}
