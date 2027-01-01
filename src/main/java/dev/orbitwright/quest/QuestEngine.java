package dev.orbitwright.quest;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.block.entity.FabricatorBlockEntity;
import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.block.entity.GeneratorBlockEntity;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.entity.StarshipEntity;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.jim.SuitVault;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.net.QuestPayload;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.research.ResearchState;
import dev.orbitwright.space.Space;
import dev.orbitwright.space.Voyage;
import dev.orbitwright.suit.Icing;
import dev.orbitwright.suit.SuitFlag;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import dev.orbitwright.weather.Skies;
import dev.orbitwright.weather.Tornado;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.gen.structure.Structure;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Watches what players have and do, on the server, once a second. Things that take only a moment are reported with {@link #happened}. */
public final class QuestEngine {
	private static final int EVERY = 20;

	/** Something a quest might ask about. Costs nothing when it is known already. */
	public static void happened(ServerPlayerEntity p, String fact) {
		QuestLog log = QuestLog.of(p);
		if (log.facts().contains(fact)) return;
		Set<String> now = new HashSet<>(log.facts());
		now.add(fact);
		save(p, check(p, log.withFacts(now)));
	}

	private static void save(ServerPlayerEntity p, QuestLog log) {
		if (!log.equals(QuestLog.of(p))) p.setAttached(ModAttachments.QUESTS, log);
	}

	/** Players who are new to the mod find the book in their bag, once. */
	public static void join(ServerPlayerEntity p) {
		QuestLog log = QuestLog.of(p);
		if (log.book() || !OwConfig.get().giveQuestBook) return;
		p.setAttached(ModAttachments.QUESTS, log.withBook());
		ItemStack book = new ItemStack(ModItems.QUEST_BOOK);
		PlayerInventory bag = p.getInventory();
		int slot = 8;                                                        // out of the way, but in sight
		while (slot >= 0 && !bag.getStack(slot).isEmpty()) slot--;
		if (slot >= 0) bag.setStack(slot, book);
		else bag.offerOrDrop(book);
	}

	public static void tick(ServerPlayerEntity p) {
		if ((p.age + p.getId()) % EVERY != 0 || p.isSpectator() || !p.isAlive()) return;
		QuestLog log = QuestLog.of(p);
		if (log.done().size() >= Quests.ALL.size()) return;
		Set<String> facts = new HashSet<>(log.facts());
		watch(p, facts);
		if (facts.size() != log.facts().size()) log = log.withFacts(facts);
		save(p, check(p, count(p, log)));
	}

	// ------------------------------------------------------------------ what is going on

	private static void watch(ServerPlayerEntity p, Set<String> facts) {
		SuitLoadout worn = SuitLoadout.of(p);
		if (!worn.isEmpty()) {
			if (worn.isComplete(SuitType.MK_1)) facts.add("wear_mk_1");
			if (SuitFlag.FLYING.on(p) && !SuitFlag.EMERGENCY.on(p)) {
				facts.add("fly");
				if (SuitFlag.BOOST.on(p)) facts.add("boost");
				if (SuitFlag.HOVER.on(p)) facts.add("hover");
			}
			if (upgraded(worn.get(SuitSlot.CHEST))) facts.add("upgrade");
		}
		if (!facts.contains("upgrade")) for (int i = 0; i < p.getInventory().size(); i++) if (upgraded(p.getInventory().getStack(i))) facts.add("upgrade");
		if (Integer.bitCount(p.getAttachedOrElse(ModAttachments.FORGED, 0)) > 0) facts.add("forge_part");
		if (has(p, "mk_1")) facts.addAll(List.of("forge_lit", "forge_part", "forge_all"));
		ResearchState research = ResearchState.get(p.server);
		if (research.isUnlocked(p.getUuid(), SuitType.MK_2)) facts.add("research_mk_2");
		if (research.isUnlocked(p.getUuid(), SuitType.MK_3)) facts.add("research_mk_3");
		if (!facts.contains("bay_store") && SuitVault.get(p.server).of(p.getUuid()).stream().anyMatch(e -> e.getValue().suit().isPresent())) facts.add("bay_store");
		Space.Zone zone = Space.zone(p);
		if (zone != Space.Zone.AIR || has(p, "space")) facts.add("space");
		if (zone == Space.Zone.MOON || has(p, "moon")) facts.add("moon");
		if (zone == Space.Zone.MOON) {
			if (Space.supplied(p)) facts.add("breathe");
			Registry<Structure> all = p.getServerWorld().getRegistryManager().get(RegistryKeys.STRUCTURE);
			String[][] sites = {{"site_landing", "lunar_landing_site"}, {"site_station", "lunar_research_station"}, {"site_foundry", "lunar_foundry"}};
			for (String[] s : sites) {
				Structure site = facts.contains(s[0]) ? null : all.get(Orbitwright.id(s[1]));
				if (site != null && p.getServerWorld().getStructureAccessor().getStructureAt(p.getBlockPos(), site).hasChildren()) facts.add(s[0]);
			}
		}
		for (String[] s : new String[][]{{"sealed", "seal"}, {"other_earth", "other_earth"}, {"held", "held"}, {"new_earth", "new_earth"}}) if (!facts.contains(s[1]) && has(p, s[0])) facts.add(s[1]);
		Earth here = Earth.of(p.getWorld().getRegistryKey());
		if (here != null && here.alternate()) facts.add("other_earth");
		if (worn.suit() == SuitType.MK_2) {
			float ice = Icing.level(p);
			if (ice >= Icing.Stage.ICE.from) facts.add("ice");
			else if (ice < Icing.Stage.FROST.from && facts.contains("ice")) facts.add("thaw");
		}
		if (!facts.contains("tornado") && here != null) for (Tornado t : Skies.get(p.getServerWorld()).tornadoes()) if (t.strength() > .2f && p.squaredDistanceTo(t.x, p.getY(), t.z) < 120 * 120) facts.add("tornado");
		StarshipEntity ship = StarshipEntity.of(p);
		if (ship != null && ship.pilot() == p && !ship.landed()) facts.add("ship_fly");
		if (!facts.contains("power_on") || !facts.contains("gantry_power") || !facts.contains("print")) machines(p, facts);
	}

	private static boolean upgraded(ItemStack s) {
		return s.getItem() instanceof SuitPieceItem i && i.slot == SuitSlot.CHEST && !SuitPieceItem.upgrades(s).equals(dev.orbitwright.suit.SuitUpgrades.NONE);
	}

	/** Machines do not know who built them, so whoever stands beside one that runs gets the credit. */
	private static void machines(ServerPlayerEntity p, Set<String> facts) {
		ChunkPos at = p.getChunkPos();
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
			WorldChunk c = p.getServerWorld().getChunkManager().getWorldChunk(at.x + x, at.z + z);
			if (c == null) continue;
			for (BlockEntity e : c.getBlockEntities().values()) {
				if (e.getPos().getSquaredDistance(p.getPos()) > 144) continue;
				if (e instanceof GeneratorBlockEntity g && (g.currentOutput() > 0 || GeneratorBlockEntity.output(g.getStack(0)) > 0)) facts.add("power_on");
				else if (e instanceof GantryBlockEntity g && (g.stored() > 0 || g.active())) facts.add("gantry_power");
				else if (e instanceof FabricatorBlockEntity f && f.running()) facts.add("print");
			}
		}
	}

	private static boolean has(ServerPlayerEntity p, String advancement) {
		AdvancementEntry e = p.server.getAdvancementLoader().get(Orbitwright.id(advancement));
		return e != null && p.getAdvancementTracker().getProgress(e).isDone();
	}

	// ------------------------------------------------------------------ what they carry

	private static QuestLog count(ServerPlayerEntity p, QuestLog log) {
		Map<Item, Integer> carried = new HashMap<>();
		for (int i = 0; i < p.getInventory().size(); i++) {
			ItemStack s = p.getInventory().getStack(i);
			if (!s.isEmpty()) carried.merge(s.getItem(), s.getCount(), Integer::sum);
		}
		SuitLoadout worn = SuitLoadout.of(p);
		for (SuitSlot s : SuitSlot.VALUES) if (!worn.get(s).isEmpty()) carried.merge(worn.get(s).getItem(), 1, Integer::sum);
		Map<String, Integer> best = null;
		for (Quests.Quest q : Quests.ALL.values()) {
			if (log.done(q)) continue;
			for (int i = 0; i < q.tasks().size(); i++) {
				Quests.Task t = q.tasks().get(i);
				if (t.item() == null || log.progress(q, i) >= t.count()) continue;
				int now = t.done() != null && has(p, t.done()) ? t.count() : Math.min(t.count(), carried.getOrDefault(t.item(), 0));
				if (now <= log.progress(q, i)) continue;
				if (best == null) best = new HashMap<>(log.best());
				best.put(QuestLog.key(q, i), now);
			}
		}
		return best == null ? log : log.withBest(best);
	}

	/** Marks everything as done that is. */
	private static QuestLog check(ServerPlayerEntity p, QuestLog log) {
		Set<String> done = null;
		for (Quests.Quest q : Quests.ALL.values()) {
			if (log.done(q)) continue;
			boolean all = true;
			for (int i = 0; i < q.tasks().size() && all; i++) all = log.progress(q, i) >= (q.tasks().get(i).item() == null ? 1 : q.tasks().get(i).count());
			if (!all) continue;
			if (done == null) done = new HashSet<>(log.done());
			done.add(q.id());
		}
		return done == null ? log : log.withDone(done);
	}

	// ------------------------------------------------------------------ the buttons in the book

	public static void handle(ServerPlayerEntity p, QuestPayload m) {
		QuestLog log = QuestLog.of(p);
		Quests.Quest q = Quests.get(m.quest());
		switch (m.what()) {
			case QuestPayload.READ -> {
				if (q == null || log.done(q)) return;
				Map<String, Integer> best = new HashMap<>(log.best());
				for (int i = 0; i < q.tasks().size(); i++) if (q.tasks().get(i).read()) best.put(QuestLog.key(q, i), 1);
				save(p, check(p, log.withBest(best)));
			}
			case QuestPayload.CLAIM -> {
				if (q != null) claim(p, List.of(q));
			}
			case QuestPayload.CLAIM_ALL -> claim(p, new ArrayList<>(Quests.ALL.values()));
			case QuestPayload.PIN -> save(p, log.withPinned(q == null || log.done(q) || log.pinned().equals(q.id()) ? "" : q.id()));
			default -> { }
		}
	}

	/** Every reward is given once, and only for what is really done. */
	private static void claim(ServerPlayerEntity p, List<Quests.Quest> which) {
		if (!p.isAlive() || p.isSpectator()) return;
		QuestLog log = QuestLog.of(p);
		Set<String> claimed = new HashSet<>(log.claimed());
		List<ItemStack> gifts = new ArrayList<>();
		int xp = 0;
		for (Quests.Quest q : which) {
			if (!log.waiting(q) || !claimed.add(q.id())) continue;
			q.rewards().forEach(r -> gifts.add(r.copy()));
			xp += q.xp();
		}
		if (claimed.size() == log.claimed().size()) return;
		save(p, log.withClaimed(claimed));                                   // written down first, handed over second
		for (ItemStack s : gifts) {
			while (!s.isEmpty()) p.getInventory().offerOrDrop(s.split(s.getMaxCount()));
		}
		if (xp > 0) p.addExperience(xp);
		p.playSoundToPlayer(ModSounds.QUEST_CLAIM, SoundCategory.PLAYERS, .7f, 1f);
	}

	/** For operators: finishes one quest or, with null, all of them. */
	public static void complete(ServerPlayerEntity p, @org.jetbrains.annotations.Nullable Quests.Quest q) {
		QuestLog log = QuestLog.of(p);
		Set<String> done = new HashSet<>(log.done());
		if (q != null) done.add(q.id());
		else done.addAll(Quests.ALL.keySet());
		save(p, log.withDone(done));
	}

	/** For operators: an empty book, but no second one in the bag. */
	public static void reset(ServerPlayerEntity p) {
		p.setAttached(ModAttachments.QUESTS, QuestLog.EMPTY.withBook());
	}

	private QuestEngine() {}
}
