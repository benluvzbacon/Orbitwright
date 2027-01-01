package dev.orbitwright.jim;

import dev.orbitwright.block.entity.ArmorBayBlockEntity;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.entity.StandingSuitEntity;
import dev.orbitwright.entity.SuitPieceEntity;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.net.JimLinePayload;
import dev.orbitwright.net.JimPanelPayload;
import dev.orbitwright.net.OwNetworking;
import dev.orbitwright.orbital.Orbital;
import dev.orbitwright.orbital.OrbitalState;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitManager;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The voice in the earpiece. Anyone who carries one can write "Jim call MK 42" into the chat: nobody else gets to read it, the
 * suit leaves its bay and either lands and opens up, or arrives in parts.
 */
public final class Jim {
	private static final int VOICE = 0x7FD8FF, WARN = 0xFFB060;
	/** Where the suit that is on its way came from, in case it is called off. */
	private static final Map<UUID, Origin> ORIGIN = new HashMap<>();

	/** @param at where it stood by itself, null when it came out of a bay */
	private record Origin(GlobalPos place, @Nullable Vec3d at, float yaw) { }

	/** The last pick per player; tests may fix the next one. */
	@Nullable public static Deployment.Kind next;

	public static void init() {
		ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> !chat(sender, message.getContent().getString()));
	}

	public static void clear() {
		ORIGIN.clear();
		next = null;
	}

	/** Whether JIM can be heard: the earpiece is somewhere on the player. */
	public static boolean linked(ServerPlayerEntity p) {
		return p.getInventory().containsAny(s -> s.isOf(ModItems.EARPIECE));
	}

	/** Shows the earpiece on the head of whoever carries one. */
	public static void tick(ServerPlayerEntity p) {
		if (p.age % 10 != 0) return;
		boolean on = linked(p);
		if (on != p.hasAttached(ModAttachments.EARPIECE)) {
			if (on) p.setAttached(ModAttachments.EARPIECE, true);
			else p.removeAttached(ModAttachments.EARPIECE);
		}
	}

	/** True when the message was meant for JIM and must not be shown to the others. */
	private static boolean chat(ServerPlayerEntity p, String message) {
		Order o = Order.parse(message);
		if (o == null) return false;
		if (!linked(p)) {
			if (o.what() != Order.What.CHAT) p.sendMessage(Text.translatable("jim.orbitwright.no_earpiece").withColor(WARN), true);
			return false;
		}
		p.sendMessage(Text.literal("» ").withColor(0x3F7C98).append(Text.literal(message.strip()).formatted(Formatting.ITALIC).withColor(0x9FB8C4)));
		p.server.execute(() -> hear(p, o));
		return true;
	}

	public static void hear(ServerPlayerEntity p, Order o) {
		if (!p.isAlive() || p.isSpectator()) return;
		switch (o.what()) {
			case CALL -> call(p, o);
			case RETURN -> {
				String why = sendBack(p, null);
				if (why != null) say(p, true, why);
				else dev.orbitwright.quest.QuestEngine.happened(p, "jim_return");
			}
			case STAND -> {
				if (SuitLoadout.of(p).isEmpty()) say(p, true, "nothing_worn");
				else if (Deployments.busy(p)) say(p, true, "busy");
				else if (Deployments.stepOut(p)) say(p, false, "stand");
			}
			case LIST -> list(p);
			case HELP -> {
				say(p, false, "help");
				for (String l : new String[]{"help_call", "help_any", "help_return", "help_stand", "help_bot", "help_list"}) p.sendMessage(Text.literal("  ").append(Text.translatable("jim.orbitwright." + l).withColor(0x9FB8C4)));
			}
			case BOT -> dev.orbitwright.workshop.Bots.order(p, false, false);
			case BOT_HOME -> dev.orbitwright.workshop.Bots.order(p, true, false);
			case REPAIR -> dev.orbitwright.workshop.Bots.order(p, false, true);
			case CHAT -> say(p, false, "greeting_" + p.getRandom().nextInt(3));
		}
	}

	/** One line, in the chat and spoken. */
	public static void say(ServerPlayerEntity p, boolean warning, String key, Object... args) {
		MutableText line = Text.translatable("jim.orbitwright." + key, args);
		p.sendMessage(Text.literal("JIM  ").withColor(0x3FB0E8).append(line.copy().withColor(warning ? WARN : VOICE)));
		OwNetworking.send(p, new JimLinePayload(line, warning));
	}

	// ------------------------------------------------------------------ calling

	private static void call(ServerPlayerEntity p, Order o) {
		SuitLoadout worn = SuitLoadout.of(p);
		if (Deployments.busy(p)) {
			say(p, true, "busy");
			return;
		}
		if (!worn.isEmpty()) {
			say(p, true, "wearing", worn.suit() == null ? Text.translatable("jim.orbitwright.a_suit") : worn.suit().title());
			return;
		}
		StandingSuitEntity near = waiting(p, e -> (o.suit() == SuitType.MK_44 || !e.heavy()) && o.fits(e.suit(), e.customName() == null ? "" : e.customName()));
		if (near != null && (o.suit() == SuitType.MK_44 || near.squaredDistanceTo(p) < 36)) {
			if (near.squaredDistanceTo(p) < 81) {
				if (Deployments.canStart(p) && near.enter(p)) {
					say(p, false, "stand_open", near.suit().title());
					dev.orbitwright.quest.QuestEngine.happened(p, "jim_call");
				} else say(p, true, "cannot_now");
			} else say(p, true, "mammoth_waits", (int) near.distanceTo(p));
			return;
		}
		if (o.suit() == SuitType.MK_44) {
			mk_44(p);
			return;
		}
		List<Map.Entry<GlobalPos, SuitVault.Bay>> mine = SuitVault.get(p.server).of(p.getUuid());
		GlobalPos here = GlobalPos.create(p.getWorld().getRegistryKey(), p.getBlockPos());
		List<Map.Entry<GlobalPos, SuitVault.Bay>> fitting = mine.stream().filter(e -> e.getValue().suit().isPresent() && o.fits(e.getValue().suit().get(), e.getValue().name())).sorted(Comparator
				.comparingInt((Map.Entry<GlobalPos, SuitVault.Bay> e) -> -Integer.bitCount(e.getValue().mask())).thenComparingInt(e -> e.getValue().charge() < 5 ? 1 : 0)
				.thenComparingInt(e -> o.suit() == null && o.name() == null ? -e.getValue().suit().get().ordinal() : 0)
				.thenComparingInt(e -> e.getKey().dimension() == here.dimension() ? 0 : 1).thenComparingDouble(e -> e.getKey().pos().getSquaredDistance(here.pos()))).toList();
		if (fitting.isEmpty() && near != null) {
			if (!Deployments.canStart(p)) say(p, true, "cannot_now");
			else launch(p, near);
			return;
		}
		if (fitting.isEmpty()) {
			SuitVault.Standing far = SuitVault.get(p.server).standing(p.getUuid()).stream().filter(s -> o.fits(s.suit(), s.name())).findFirst().orElse(null);
			if (far != null) {                                                  // it exists, but nobody is near it who could wake it up
				BlockPos at = far.place().pos();
				say(p, true, "stand_far", far.suit().title(), at.getX() + " " + at.getY() + " " + at.getZ(), place(far.place().dimension().getValue()));
				return;
			}
			if (o.unknown() != null) say(p, true, "unknown", o.unknown());
			else if (mine.stream().noneMatch(e -> e.getValue().suit().isPresent())) say(p, true, mine.isEmpty() ? "no_bays" : "all_empty");
			else say(p, true, "not_stored", o.suit() == null ? Text.literal(String.valueOf(o.name())) : o.suit().title());
			return;
		}
		if (!Deployments.canStart(p)) {
			say(p, true, "cannot_now");
			return;
		}
		for (Map.Entry<GlobalPos, SuitVault.Bay> e : fitting) {
			ArmorBayBlockEntity bay = open(p, e.getKey());
			if (bay == null || bay.isEmpty()) continue;
			launch(p, bay);
			return;
		}
		say(p, true, "all_empty");
	}

	/** The bay at that place, its chunk loaded if need be; forgotten when it is no longer there. */
	@Nullable
	private static ArmorBayBlockEntity open(ServerPlayerEntity p, GlobalPos place) {
		ServerWorld w = p.server.getWorld(place.dimension());
		if (w != null && w.getBlockEntity(place.pos()) instanceof ArmorBayBlockEntity b) return b;
		SuitVault.get(p.server).remove(place);
		return null;
	}

	private static void launch(ServerPlayerEntity p, ArmorBayBlockEntity bay) {
		SuitType suit = bay.suit();
		boolean here = bay.getWorld() == p.getWorld();
		GlobalPos place = bay.place();
		if (bay.charge() < 5) say(p, true, "low_power", suit.title());
		List<ItemStack> pieces = bay.release();
		if (send(p, suit, pieces, here ? bay.getPos() : p.getBlockPos())) from(p, place);
		else bay.putBack(pieces);
	}

	/** A suit that stands somewhere takes off and comes. */
	private static void launch(ServerPlayerEntity p, StandingSuitEntity e) {
		SuitType suit = e.suit();
		Vec3d at = e.getPos();
		float yaw = e.getYaw();
		if (e.charge() < 5) say(p, true, "low_power", suit.title());
		List<ItemStack> pieces = e.release();
		if (send(p, suit, pieces, e.getBlockPos())) ORIGIN.put(p.getUuid(), new Origin(GlobalPos.create(p.getWorld().getRegistryKey(), e.getBlockPos()), at, yaw));
		else p.getServerWorld().spawnEntity(new StandingSuitEntity(p.getServerWorld(), p, at, yaw, pieces));
	}

	/** @return whether the components are on their way, one way or another */
	private static boolean send(ServerPlayerEntity p, SuitType suit, List<ItemStack> pieces, BlockPos site) {
		Text name = suit.title();
		if (!p.isOnGround() && !p.isTouchingWater() && !p.isClimbing()) {          // caught in mid-air: no time for a show
			midair(p, pieces);
			dev.orbitwright.quest.QuestEngine.happened(p, "jim_call");
			say(p, false, "midair", name);
			return true;
		}
		Deployment.Kind pick = next != null ? next : p.getRandom().nextBoolean() ? Deployment.Kind.CANOPY : Deployment.Kind.PREHENSILE;
		next = null;
		if (!Deployments.call(p, suit, pieces, site, pick)) {
			say(p, true, "cannot_now");
			return false;
		}
		Deployment d = Deployment.of(p);
		boolean lands = d != null && d.kind() == Deployment.Kind.CANOPY;
		dev.orbitwright.quest.QuestEngine.happened(p, "jim_call");
		say(p, false, lands ? "call_canopy" : pick == Deployment.Kind.CANOPY ? "call_no_room" : "call_parts", name);
		p.getWorld().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.RECALL, SoundCategory.PLAYERS, .8f, 1.1f);
		return true;
	}

	public static void from(ServerPlayerEntity p, GlobalPos place) {
		ORIGIN.put(p.getUuid(), new Origin(place, null, 0));
	}

	/** The nearest suit this player has left standing in the loaded part of the world they are in. */
	@Nullable
	private static StandingSuitEntity waiting(ServerPlayerEntity p, java.util.function.Predicate<StandingSuitEntity> which) {
		StandingSuitEntity best = null;
		for (SuitVault.Standing s : SuitVault.get(p.server).standing(p.getUuid())) {
			if (!(p.getServerWorld().getEntity(s.entity()) instanceof StandingSuitEntity e) || e.isRemoved() || e.phase() != StandingSuitEntity.Phase.STANDING || !which.test(e)) continue;
			if (best == null || e.squaredDistanceTo(p) < best.squaredDistanceTo(p)) best = e;
		}
		return best;
	}

	/** The parts dive after whoever is falling and lock on wherever they catch up. */
	private static void midair(ServerPlayerEntity p, List<ItemStack> pieces) {
		ServerWorld w = p.getServerWorld();
		Vec3d v = p.getVelocity(), look = Vec3d.fromPolar(0, p.getYaw());
		int n = 0;
		for (SuitSlot s : new SuitSlot[]{SuitSlot.CHEST, SuitSlot.LEFT_LEG, SuitSlot.RIGHT_LEG, SuitSlot.LEFT_ARM, SuitSlot.RIGHT_ARM, SuitSlot.HELMET}) {
			ItemStack stack = pieces.get(s.ordinal());
			if (stack.isEmpty()) continue;
			double a = n * 1.05;
			Vec3d from = p.getPos().add(look.multiply(3)).add(Math.cos(a) * 2.5, 4 + n * .5 + v.y * 4, Math.sin(a) * 2.5);
			w.spawnEntity(SuitPieceEntity.rescue(w, p, stack.copy(), from, n * 2));
			n++;
		}
		SuitManager.sound(p, ModSounds.RECALL, 1f, 1.2f);
	}

	private static void mk_44(ServerPlayerEntity p) {
		BlockPos wanted = p.getBlockPos().offset(net.minecraft.util.math.Direction.fromRotation(p.getYaw()), 6), site = Orbital.findSite(p.getServerWorld(), p.getBlockPos(), wanted);
		Orbital.Status s = Orbital.status(p, site);
		if (s == Orbital.Status.READY && Orbital.deploy(p, wanted)) say(p, false, "mk_44");
		else say(p, true, s == Orbital.Status.READY ? "mammoth_uplink" : "mammoth_" + s.name().toLowerCase(java.util.Locale.ROOT));
	}

	/** Before the suit has been put on it can still turn round. */
	public static boolean callOff(ServerPlayerEntity p, Deployment d) {
		Origin o = ORIGIN.remove(p.getUuid());
		if (o == null) return false;
		if (o.at() != null) {
			ServerWorld w = p.server.getWorld(o.place().dimension());
			if (w == null || !w.spawnEntity(new StandingSuitEntity(w, p, o.at(), o.yaw(), d.cargo()))) return false;
		} else {
			ArmorBayBlockEntity bay = open(p, o.place());
			if (bay == null || !bay.putBack(d.cargo())) return false;
		}
		if (linked(p)) say(p, false, "called_off", d.suit().title());
		return true;
	}

	// ------------------------------------------------------------------ sending back

	/**
	 * Sends the worn suit to an empty bay.
	 *
	 * @param to a certain bay, or null for the nearest one
	 * @return the reason why not, or null
	 */
	@Nullable
	public static String sendBack(ServerPlayerEntity p, @Nullable ArmorBayBlockEntity to) {
		SuitLoadout worn = SuitLoadout.of(p);
		if (worn.isEmpty()) return to == null ? store(p) : "nothing_worn";
		if (Deployments.busy(p)) return "busy";
		if (worn.type(SuitSlot.CHEST) == SuitType.MK_44) {
			if (to == null && Orbital.recall(p)) {
				say(p, false, "return_orbit");
				return null;
			}
			return "mammoth_no_bay";
		}
		if (!p.isOnGround()) return "return_ground";
		SuitType suit = null;
		int mask = 0;
		for (SuitSlot s : SuitSlot.VALUES) if (worn.type(s) != null) {
			if (suit != null && suit != worn.type(s) || !ArmorBayBlockEntity.fits(worn.type(s))) return "return_mixed";
			suit = worn.type(s);
			mask |= 1 << s.ordinal();
		}
		ArmorBayBlockEntity bay = to == null ? free(p) : to;
		if (bay == null) return "no_free_bay";
		if (!Deployments.canStart(p)) return "cannot_now";
		List<ItemStack> pieces = worn.pieces().stream().map(ItemStack::copy).toList();
		boolean here = bay.getWorld() == p.getWorld();
		SuitManager.setLoadout(p, SuitLoadout.EMPTY);
		bay.store(pieces, here ? 70 : 1);
		if (!Deployments.sendBack(p, suit, mask, here ? bay.getPos() : p.getBlockPos())) SuitManager.sound(p, ModSounds.EQUIP, 1f, .8f);
		if (linked(p)) say(p, false, "return", suit.title());
		return null;
	}

	/** Nothing is worn: then the suit that stands nearby is meant. */
	@Nullable
	private static String store(ServerPlayerEntity p) {
		StandingSuitEntity e = waiting(p, s -> s.squaredDistanceTo(p) < 96 * 96);
		if (e == null) return "nothing_worn";
		if (Deployments.busy(p)) return "busy";
		if (e.heavy()) {
			if (OrbitalState.get(p.server).peek(p.getUuid()) != null || p.getWorld().getDimension().hasCeiling()) return "mammoth_no_bay";
			if (!p.isCreative() && !p.getInventory().containsAny(s -> s.isOf(ModItems.UPLINK))) return "mammoth_no_bay";
			OrbitalState.get(p.server).store(p.getUuid(), e.release().stream().map(s -> Orbital.service(s.copy())).toList());
			say(p, false, "return_orbit");
			return null;
		}
		for (SuitSlot s : SuitSlot.VALUES) if (e.type(s) != null && e.type(s) != e.suit()) return "return_mixed";
		ArmorBayBlockEntity bay = free(p);
		if (bay == null) return "no_free_bay";
		SuitType suit = e.suit();
		bay.store(e.release(), bay.getWorld() == p.getWorld() ? StandingSuitEntity.GONE + 10 : 1);
		say(p, false, "return", suit.title());
		return null;
	}

	/** The nearest empty bay of this player. */
	@Nullable
	private static ArmorBayBlockEntity free(ServerPlayerEntity p) {
		ArmorBayBlockEntity bay = null;
		GlobalPos here = GlobalPos.create(p.getWorld().getRegistryKey(), p.getBlockPos());
		for (Map.Entry<GlobalPos, SuitVault.Bay> e : SuitVault.get(p.server).of(p.getUuid()).stream().filter(e -> e.getValue().suit().isEmpty())
				.sorted(Comparator.comparingInt((Map.Entry<GlobalPos, SuitVault.Bay> e) -> e.getKey().dimension() == here.dimension() ? 0 : 1).thenComparingDouble(e -> e.getKey().pos().getSquaredDistance(here.pos()))).toList()) {
			bay = open(p, e.getKey());
			if (bay != null && bay.isEmpty()) break;
			bay = null;
		}
		return bay;
	}

	// ------------------------------------------------------------------ reports

	public static int charge(List<ItemStack> suit) {
		long have = 0, room = 0;
		for (ItemStack s : suit) {
			have += SuitPieceItem.energy(s);
			room += SuitPieceItem.capacity(s);
		}
		return room == 0 ? 0 : (int) (100 * have / room);
	}

	public static int integrity(List<ItemStack> suit) {
		int worst = 100;
		for (ItemStack s : suit) if (s.isDamageable()) worst = Math.min(worst, 100 - 100 * s.getDamage() / s.getMaxDamage());
		return worst;
	}

	private static List<JimPanelPayload.Entry> report(ServerPlayerEntity p) {
		List<JimPanelPayload.Entry> l = new ArrayList<>();
		for (Map.Entry<GlobalPos, SuitVault.Bay> e : SuitVault.get(p.server).of(p.getUuid())) {
			SuitVault.Bay b = e.getValue();
			boolean same = e.getKey().dimension() == p.getWorld().getRegistryKey();
			l.add(new JimPanelPayload.Entry(b.suit().map(Enum::ordinal).orElse(-1), b.mask(), b.charge(), b.integrity(), b.name(), e.getKey().dimension().getValue(), e.getKey().pos(), same ? (int) Math.sqrt(e.getKey().pos().getSquaredDistance(p.getPos())) : -1, false));
		}
		for (SuitVault.Standing s : SuitVault.get(p.server).standing(p.getUuid())) {
			boolean same = s.place().dimension() == p.getWorld().getRegistryKey();
			l.add(new JimPanelPayload.Entry(s.suit().ordinal(), 63, s.charge(), s.integrity(), s.name(), s.place().dimension().getValue(), s.place().pos(), same ? (int) Math.sqrt(s.place().pos().getSquaredDistance(p.getPos())) : -1, true));
		}
		l.sort(Comparator.comparingInt(e -> e.suit() < 0 ? 99 : e.suit()));
		return l;
	}

	private static void list(ServerPlayerEntity p) {
		List<JimPanelPayload.Entry> l = report(p);
		long full = l.stream().filter(e -> e.suit() >= 0 && !e.standing()).count(), bays = l.stream().filter(e -> !e.standing()).count();
		boolean orbit = OrbitalState.get(p.server).peek(p.getUuid()) != null;
		if (l.isEmpty() && !orbit) {
			say(p, true, "no_bays");
			return;
		}
		say(p, false, full == 1 ? "list_one" : "list", full, bays);
		for (JimPanelPayload.Entry e : l) if (e.suit() >= 0) p.sendMessage(Text.literal("  ").append(Text.translatable(e.standing() ? "jim.orbitwright.list_standing" : e.distance() < 0 ? "jim.orbitwright.list_far" : "jim.orbitwright.list_line", SuitType.values()[e.suit()].title(),
				e.charge(), e.integrity(), e.distance() < 0 ? Text.translatable("jim.orbitwright.in", place(e.dimension())) : e.distance()).withColor(0x9FB8C4)));
		if (orbit) p.sendMessage(Text.literal("  ").append(Text.translatable("jim.orbitwright.list_orbit").withColor(0x9FB8C4)));
	}

	public static Text place(net.minecraft.util.Identifier dimension) {
		return Text.translatableWithFallback("place.orbitwright." + dimension.getPath(), dimension.getPath());
	}

	/** The panel behind the earpiece. */
	public static void show(ServerPlayerEntity p) {
		SuitLoadout l = SuitLoadout.of(p);
		OwNetworking.send(p, new JimPanelPayload(report(p), l.suit() == null ? -1 : l.suit().ordinal(), OrbitalState.get(p.server).peek(p.getUuid()) != null));
	}
}
