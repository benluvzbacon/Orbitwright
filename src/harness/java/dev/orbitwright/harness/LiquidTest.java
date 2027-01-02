package dev.orbitwright.harness;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import dev.orbitwright.client.suit.SuitAnim;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.suit.*;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** The MK 100: its looks, how it flows, how wounds close, its hood and its strands. */
final class LiquidTest extends Script {
	private final String part;

	LiquidTest(String part) {
		this.part = part;
	}

	private float reveal(SuitSlot s) {
		return call(() -> SuitAnim.of(me()).reveal(s, 0));
	}

	private void film(String name, int frames, int every) {
		for (int i = 0; i < frames; i++) {
			shot(name + "_" + String.format("%02d", i));
			ticks(every - 1);
		}
	}

	private void fov(int f) {
		run(() -> mc.options.getFov().setValue(f));
	}

	@Override
	void play() {
		create("liquid_" + part, true, part.equals("rules") ? GameMode.SURVIVAL : GameMode.CREATIVE);
		for (String r : new String[]{"doDaylightCycle false", "doMobSpawning false", "doWeatherCycle false"}) cmd("gamerule " + r);
		cmd("time set 3000");
		ticks(5);
		hud(false);
		view(Perspective.THIRD_PERSON_FRONT);
		switch (part) {
			case "look" -> look();
			case "flow" -> flow();
			case "wear" -> wear();
			case "strands" -> strands();
			case "stand" -> stand();
			case "speed" -> speed();
			default -> rules();
		}
	}

	/** Looks at the player from any side: degrees from the front, height of the camera, distance, height it looks at. */
	private void from(double angle, double up, double far, double at, int fov) {
		net.minecraft.util.math.Vec3d p = call(() -> me().getPos());
		double a = Math.toRadians(angle);
		run(() -> Film.cam = (t, d, v) -> {
			v.pos = p.add(Math.sin(a) * far, up, Math.cos(a) * far);
			v.look = p.add(0, at, 0);
			v.fov = fov;
		});
	}

	private dev.orbitwright.entity.StandingSuitEntity empty() {
		return pilot(p -> p.getServerWorld().getEntitiesByClass(dev.orbitwright.entity.StandingSuitEntity.class, new net.minecraft.util.math.Box(p.getBlockPos()).expand(20), e -> true).stream().findFirst().orElse(null));
	}

	private boolean busy() {
		return call(() -> dev.orbitwright.cinema.Deployment.of(me()) != null);
	}

	private int fps() {
		ticks(30);
		float sum = 0;
		for (int i = 0; i < 4; i++) {
			ticks(20);
			sum += call(() -> mc.getCurrentFps());
		}
		return Math.round(sum / 4);
	}

	private void row(SuitType t) {
		world(w -> {
			w.getEntitiesByClass(dev.orbitwright.entity.StandingSuitEntity.class, new net.minecraft.util.math.Box(0, -60, 0, 1, -58, 1).expand(40), e -> true).forEach(net.minecraft.entity.Entity::discard);
			w.getEntitiesByType(EntityType.ITEM, e -> true).forEach(net.minecraft.entity.Entity::discard);          // what they leave behind would be counted, too
			return null;
		});
		if (t != null) pilot(p -> {
			for (int i = 0; i < 12; i++) p.getServerWorld().spawnEntity(new dev.orbitwright.entity.StandingSuitEntity(p.getServerWorld(), p, new net.minecraft.util.math.Vec3d((i % 6 - 2.5) * 1.8, -60, i / 6 * -2), 0,
					java.util.Arrays.stream(SuitSlot.VALUES).map(s -> dev.orbitwright.registry.ModItems.charged(dev.orbitwright.registry.ModItems.piece(t, s))).toList()));
			return null;
		});
	}

	/** Frames per second, with a list in the log of what the time went to. */
	private int hot(String what) {
		Thread render = call(Thread::currentThread);
		Map<String, Integer> hot = new HashMap<>();
		AtomicBoolean on = new AtomicBoolean(true);
		Thread watch = new Thread(() -> {
			while (on.get()) {
				Set<String> once = new HashSet<>();
				for (StackTraceElement e : render.getStackTrace()) if (e.getClassName().startsWith("dev.orbitwright") && once.add(e.getMethodName())) hot.merge(e.getFileName().replace(".java", ".") + e.getMethodName(), 1, Integer::sum);
				hot.merge("all", 1, Integer::sum);
				try {
					Thread.sleep(3);
				} catch (InterruptedException e) {
					return;
				}
			}
		});
		watch.start();
		int n = fps();
		on.set(false);
		try {
			watch.join();
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
		StringBuilder b = new StringBuilder("[hot] " + what + ", " + n + " fps:");
		hot.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(22).forEach(e -> b.append(' ').append(e.getKey()).append(' ').append(e.getValue()));
		System.out.println(b);
		return n;
	}

	/** What the liquid costs: nobody, a dozen suits of the older kind, a dozen of this one; then one around the player, whole, full of holes, and on its way. */
	private void speed() {
		run(() -> {
			mc.options.getMaxFps().setValue(260);
			mc.options.getEnableVsync().setValue(false);
		});
		view(Perspective.FIRST_PERSON);
		cmd("tp @s 0 -60 9 180 4");
		ticks(160);
		int none = fps();
		row(SuitType.MK_85);
		int old = hot("dozen MK 85");
		row(SuitType.MK_100);
		int mine = hot("dozen MK 100");
		shot("row");
		row(null);
		view(Perspective.THIRD_PERSON_FRONT);
		cmd("orbitwright suit @s mk_85");
		ticks(80);
		int worn85 = fps();
		cmd("orbitwright wear @s 70");
		int torn85 = hot("worn MK 85, holes");
		cmd("orbitwright suit @s mk_100");
		ticks(80);
		int worn = fps();
		cmd("orbitwright wear @s 70");
		int torn = hot("worn, holes");
		check("a dozen MK 100 cost about as much as a dozen MK 85", mine > old * .75f && mine > 60, "nobody " + none + ", MK 85 " + old + ", MK 100 " + mine + " frames per second");
		check("so does the one you wear, also when both are full of holes", worn > worn85 * .75f && torn > torn85 * .8f && torn > 60, "MK 85 " + worn85 + ", with holes " + torn85 + ", MK 100 " + worn + ", with holes " + torn + " frames per second");
	}

	/** Out through its back, which draws aside like a curtain, and in again. */
	private void stand() {
		cmd("tp @s 0 -60 0 0 0");
		cmd("orbitwright suit @s mk_100");
		ticks(80);
		from(150, 1.7, 4.6, .9, 42);
		ticks(5);
		tap(GLFW.GLFW_KEY_U);
		check("the key lets the wearer out", until(20, this::busy), "");
		film("out", 16, 5);
		until(200, () -> !busy());
		ticks(5);
		shot("free");
		check("the suit stands there on its own", worn() == 0 && empty() != null && empty().pieces().stream().filter(s -> !s.isEmpty()).count() == 6, empty());
		from(30, 1.6, 4.4, .9, 42);
		ticks(60);
		shot("alone");
		view(Perspective.FIRST_PERSON);
		run(() -> Film.cam = null);
		cmd("tp @s 0 -60 2.4 180 10");
		lookAt(0, -58.8, 0);
		ticks(3);
		use();
		check("using it opens it", until(20, this::busy), "");
		view(Perspective.THIRD_PERSON_FRONT);
		cmd("time set 3000");
		run(() -> Film.cam = (t, d, v) -> {
			v.pos = new net.minecraft.util.math.Vec3d(2.3, -58.3, -4);
			v.look = new net.minecraft.util.math.Vec3d(0, -59.1, 0);
			v.fov = 42;
		});
		film("in", 18, 5);
		until(300, () -> !busy());
		ticks(20);
		shot("worn");
		check("the whole suit is on", worn() == 6 && empty() == null, worn());
	}

	private void look() {
		cmd("tp @s 0 -60 0 0 0");
		cmd("orbitwright suit @s mk_100");
		ticks(80);
		for (int a : new int[]{0, 35, 90, 180, 215, 325}) {
			from(a, 1.5, 4.2, .95, 32);
			ticks(3);
			shot("day_" + a);
		}
		from(20, 1.7, 2.1, 1.55, 32);
		ticks(3);
		shot("face");
		from(30, .8, 2.6, .55, 34);
		ticks(3);
		shot("legs");
		cmd("time set 18000");
		from(35, 1.5, 4.2, .95, 32);
		ticks(40);
		shot("night");
		cmd("time set 3000");
		tap(GLFW.GLFW_KEY_N);
		ticks(50);
		for (int a : new int[]{0, 40, 90, 180}) {
			from(a, 1.75, 2.4, 1.5, 34);
			ticks(3);
			shot("hood_" + a);
		}
		tap(GLFW.GLFW_KEY_N);
		run(() -> OwConfig.get().graphics.shaders = 0);
		from(35, 1.5, 4.2, .95, 32);
		ticks(50);
		shot("plain");
		run(() -> OwConfig.get().graphics.shaders = 2);
		run(() -> Film.cam = null);
		view(Perspective.FIRST_PERSON);
		hud(true);
		fov(70);
		ticks(12);
		shot("first");
	}

	private void flow() {
		fov(34);
		cmd("tp @s 0 -60 0 20 8");
		ticks(12);
		cmd("orbitwright suit @s mk_100");
		until(20, () -> SuitAnim.of(me()).reveal(SuitSlot.CHEST, 0) > 0);
		film("form", 20, 3);
		check("closed all over at the end", until(30, () -> SuitAnim.of(me()).reveal(SuitSlot.HELMET, 0) == 1 && SuitAnim.of(me()).reveal(SuitSlot.CHEST, 0) == 1), reveal(SuitSlot.HELMET));
		ticks(20);
		tap(GLFW.GLFW_KEY_N);
		film("hood", 10, 2);
		ticks(20);
		check("the hood is open and nothing else has gone", call(() -> SuitAnim.of(me()).mask() > .98f) && reveal(SuitSlot.CHEST) == 1 && SuitFlag.FACEPLATE_OPEN.on(me()) && !SuitFlag.RETRACTED.on(me()), call(() -> SuitAnim.of(me()).mask()));
		tap(GLFW.GLFW_KEY_N);
		film("shut", 10, 2);
		ticks(20);
		check("the hood is closed again", call(() -> SuitAnim.of(me()).mask() < .02f), call(() -> SuitAnim.of(me()).mask()));
		away();
		film("away", 14, 3);
		ticks(20);
		check("sneaking, the same key sends the whole suit back into its housing", SuitFlag.RETRACTED.on(me()) && reveal(SuitSlot.LEFT_ARM) == 0 && reveal(SuitSlot.CHEST) > .05f && reveal(SuitSlot.CHEST) < .3f, reveal(SuitSlot.CHEST));
		tap(GLFW.GLFW_KEY_N);
		check("and the key alone brings it back", until(80, () -> SuitAnim.of(me()).reveal(SuitSlot.CHEST, 0) == 1 && SuitAnim.of(me()).reveal(SuitSlot.HELMET, 0) == 1), reveal(SuitSlot.HELMET));
		view(Perspective.FIRST_PERSON);
		fov(70);
		away();
		ticks(50);
		tap(GLFW.GLFW_KEY_N);
		film("own", 8, 4);
	}

	private void away() {
		key(GLFW.GLFW_KEY_LEFT_SHIFT, true);
		ticks(4);
		tap(GLFW.GLFW_KEY_N);
		ticks(2);
		key(GLFW.GLFW_KEY_LEFT_SHIFT, false);
	}

	private void wear() {
		fov(34);
		cmd("tp @s 0 -60 0 20 8");
		cmd("orbitwright suit @s mk_100");
		ticks(80);
		for (int n : new int[]{8, 25, 60, 95}) {
			cmd("orbitwright wear @s " + n);
			ticks(3);
			shot(n + "_fresh");
			ticks(20);
			shot(n + "_open");
		}
		view(Perspective.THIRD_PERSON_BACK);
		ticks(6);
		shot("back");
		view(Perspective.THIRD_PERSON_FRONT);
		cmd("orbitwright wear @s 60");
		ticks(30);
		for (int i = 0; i < 10; i++) {
			pilot(p -> {
				for (SuitSlot s : SuitSlot.VALUES) SuitManager.mend(p, s, SuitLoadout.of(p).get(s).getMaxDamage() / 12);
				return null;
			});
			ticks(5);
			shot("heal_" + i);
		}
	}

	private List<LivingEntity> pack(EntityType<? extends LivingEntity> type, int count) {
		return world(w -> {
			List<LivingEntity> l = new ArrayList<>();
			for (int i = 0; i < count; i++) {
				LivingEntity e = type.spawn(w, new BlockPos((i - count / 2) * 3, -60, 9 + i % 2 * 2), SpawnReason.COMMAND);
				if (e instanceof net.minecraft.entity.mob.ZombieEntity z) z.setBaby(false);
				e.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.IRON_HELMET));
				if (e instanceof net.minecraft.entity.mob.MobEntity m) m.setAiDisabled(false);
				l.add(e);
			}
			return l;
		});
	}

	private void strands() {
		fov(50);
		cmd("tp @s 0 -60 0 0 6");
		cmd("orbitwright suit @s mk_100");
		ticks(80);
		view(Perspective.THIRD_PERSON_BACK);
		pack(EntityType.ZOMBIE, 4);
		ticks(6);
		tap(GLFW.GLFW_KEY_Y);
		film("shoot", 24, 2);
		ticks(60);
		cmd("kill @e[type=!player]");
		view(Perspective.FIRST_PERSON);
		fov(70);
		pack(EntityType.ZOMBIE, 3);
		ticks(6);
		tap(GLFW.GLFW_KEY_Y);
		film("own", 12, 3);
	}

	private void rules() {
		cmd("tp @s 0 -60 0 0 6");
		cmd("orbitwright suit @s mk_100");
		ticks(60);
		SuitType t = SuitType.MK_100;
		check("liquid metal is the suit above the MK 85", t.reactor.capacity() > SuitType.MK_85.reactor.capacity() && t.flight.cruise() > SuitType.MK_85.flight.cruise(), t.reactor + " " + t.flight);
		int before = energy();
		tap(GLFW.GLFW_KEY_Y);
		ticks(8);
		check("with nobody in front the strands stay in and cost nothing", before - energy() < 1500 && strandsOf().isEmpty(), before - energy());
		ticks(20);
		List<LivingEntity> l = pack(EntityType.HUSK, 7);
		ticks(4);
		float[] health = world(w -> new float[]{l.stream().map(LivingEntity::getHealth).reduce(0f, Float::sum)});
		before = energy();
		tap(GLFW.GLFW_KEY_Y);
		boolean shot = until(20, () -> !strandsOf().isEmpty());
		int held = strandsOf().size(), paid = before - energy();
		check("they seize five of seven at most", shot && held == 5, held);
		double near = 0;
		for (int i = 0; i < 22; i++) {
			ticks(1);
			near = Math.max(near, world(w -> l.stream().filter(e -> e.isAlive() && e.distanceTo(w.getPlayers().getFirst()) < 5.5).count() * 1.));
		}
		check("and pull them close", near >= 3, near);
		ticks(40);
		float after = world(w -> l.stream().map(e -> e.isAlive() ? e.getHealth() : 0).reduce(0f, Float::sum));
		check("they hurt them", after < health[0] - 40, health[0] + " > " + after);
		check("it costs energy", paid > 20_000, paid);
		check("then they are back", strandsOf().isEmpty() && !SuitFlag.SPECIAL.on(me()), strandsOf());
		cmd("kill @e[type=!player]");
		// friends are left alone
		ticks(100);
		world(w -> EntityType.VILLAGER.spawn(w, new BlockPos(5, -60, 7), SpawnReason.COMMAND));
		ticks(3);
		tap(GLFW.GLFW_KEY_Y);
		ticks(6);
		check("a villager at the side is left alone", strandsOf().isEmpty(), strandsOf());
		// wounds of the suit and of its wearer close
		cmd("orbitwright wear @s 40");
		cmd("gamerule naturalRegeneration false");
		cmd("damage @s 8 minecraft:magic");
		ticks(5);
		int worn = damage();
		float hurt = me().getHealth();
		cmd("orbitwright charge @s");
		ticks(5);
		worn = damage();
		boolean healed = until(1100, () -> damage() == 0);
		check("the suit closes its own wounds", worn > 0 && healed, worn + " > " + damage());
		check("and those of its wearer", hurt < 20 && until(600, () -> me().getHealth() >= 20), hurt + " > " + me().getHealth());
	}

	private int damage() {
		return pilot(p -> SuitLoadout.of(p).pieces().stream().mapToInt(net.minecraft.item.ItemStack::getDamage).sum());
	}

	private int energy() {
		return pilot(SuitManager::energy);
	}

	private List<Integer> strandsOf() {
		List<Integer> l = me().getAttached(ModAttachments.STRANDS);
		return l == null ? List.of() : l;
	}
}
