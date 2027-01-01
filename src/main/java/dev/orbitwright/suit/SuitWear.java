package dev.orbitwright.suit;

import dev.orbitwright.config.OwConfig;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.registry.ModComponents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Where a suit is hit and what that leaves behind. A component keeps a short list of marks along with its damage; every client
 * works out the same place on the armour from each of them. Repairs take the marks away again, the oldest first.
 */
public final class SuitWear {
	/** CLAW: scratches side by side, DENT: something small and hard, SCORCH: fire and explosions, CRACK: a hard landing */
	public enum Kind { CLAW, DENT, SCORCH, CRACK }

	/** Which side of the component it is on; ANY: wherever there is room. */
	public enum Side { ANY, FRONT, BACK, LEFT, RIGHT, TOP }

	/** Marks on a component that is just about to fail. */
	public static final int MOST = 15;
	/** Blocks of free fall that leave nothing behind. */
	private static final float SOFT = 5;

	/** One mark, packed: two bits kind, three bits side, two bits size, sixteen bits that decide everything else. */
	public static int mark(Kind k, Side s, int size, int seed) {
		return k.ordinal() | s.ordinal() << 2 | MathHelper.clamp(size, 0, 3) << 5 | (seed & 0xFFFF) << 7;
	}

	public static Kind kind(int mark) {
		return Kind.values()[mark & 3];
	}

	public static Side side(int mark) {
		return Side.values()[Math.min(5, mark >> 2 & 7)];
	}

	public static int size(int mark) {
		return mark >> 5 & 3;
	}

	public static int seed(int mark) {
		return mark >> 7 & 0xFFFF;
	}

	/** How damaged it is, 0..1. */
	public static float level(ItemStack s) {
		return s.isEmpty() || !s.isDamageable() ? 0 : MathHelper.clamp(s.getDamage() / (float) Math.max(1, s.getMaxDamage() - 1), 0, 1);
	}

	/** As many marks as a component with this much damage shows: the first hits are seen at once. */
	public static int room(float level) {
		return level <= 0 ? 0 : Math.min(MOST, 3 + MathHelper.ceil((MOST - 3) * MathHelper.sqrt(level)));
	}

	/** The marks of a component. What was damaged before they were recorded gets some that fit, always the same ones. */
	public static List<Integer> marks(ItemStack s) {
		float level = level(s);
		if (level <= 0) return List.of();
		List<Integer> l = s.getOrDefault(ModComponents.SCARS, List.of());
		if (!l.isEmpty() || !(s.getItem() instanceof SuitPieceItem p)) return l;
		int n = MathHelper.ceil((MOST - 4) * MathHelper.sqrt(level));
		List<Integer> made = new ArrayList<>(n);
		Random r = Random.create(p.slot.ordinal() * 7919L + p.suit.ordinal() * 104729L + 5);
		for (int i = 0; i < n; i++) made.add(mark(r.nextInt(5) == 0 ? Kind.SCORCH : r.nextInt(3) == 0 ? Kind.DENT : Kind.CLAW, Side.ANY, r.nextInt(3), r.nextInt(0x10000)));
		return made;
	}

	private static void scar(ItemStack s, int mark) {
		List<Integer> l = new ArrayList<>(s.getOrDefault(ModComponents.SCARS, List.of()));
		if (l.isEmpty() && level(s) > .02f) l.addAll(marks(s));
		l.add(mark);
		trim(s, l);
	}

	private static void trim(ItemStack s, List<Integer> l) {
		int room = room(level(s));
		while (l.size() > room) l.removeFirst();
		if (l.isEmpty()) s.remove(ModComponents.SCARS);
		else s.set(ModComponents.SCARS, List.copyOf(l));
	}

	/** Every repair goes through here. @return whether there was something to repair */
	public static boolean mend(ItemStack s, int points) {
		if (s.isEmpty() || !s.isDamaged()) return false;
		List<Integer> l = new ArrayList<>(marks(s));
		s.setDamage(Math.max(0, s.getDamage() - Math.max(1, points)));
		trim(s, l);
		return true;
	}

	// ------------------------------------------------------------------ being hit

	/** Damage that armour takes part in. Worn components wear like armour, but never vanish. */
	public static void hit(ServerPlayerEntity p, @Nullable DamageSource source, float amount) {
		SuitLoadout l = SuitLoadout.of(p);
		if (l.isEmpty() || SuitFlag.RETRACTED.on(p) || p.isCreative() || amount <= 0) return;
		Random r = p.getRandom();
		float total = (4 + amount * 2.6f) / (float) OwConfig.get().suitDurability;
		Kind kind = Kind.CLAW;
		Side side = Side.ANY;
		Map<SuitSlot, Float> share = new EnumMap<>(SuitSlot.class);
		Vec3d from = source == null ? null : source.getPosition();
		boolean heat = source != null && (source.isIn(DamageTypeTags.IS_FIRE) || source.isIn(DamageTypeTags.IS_LIGHTNING)), blast = source != null && source.isIn(DamageTypeTags.IS_EXPLOSION);
		if (from != null) side = side(p, from);
		if (heat || blast) {                                                   // takes hold of everything on that side
			kind = Kind.SCORCH;
			for (int i = 0; i < 3; i++) share.merge(weighted(r), 1 / 3f, Float::sum);
		} else if (source != null && (source.isIn(DamageTypeTags.IS_PROJECTILE) || source.getSource() instanceof ProjectileEntity)) {
			kind = Kind.DENT;
			Entity shot = source.getSource();
			share.put(shot == null ? weighted(r) : at(p, shot.getPos(), r), 1f);
		} else if (source != null && (source.isIn(DamageTypeTags.DAMAGES_HELMET) || source.isOf(DamageTypes.FALLING_STALACTITE))) {
			kind = Kind.DENT;
			side = Side.TOP;
			share.put(SuitSlot.HELMET, 1f);
		} else {
			SuitSlot first = weighted(r);
			share.put(first, .7f);
			share.merge(weighted(r), .3f, Float::sum);
			if (source != null && source.getAttacker() == null) kind = Kind.DENT;
		}
		apply(p, l, share, total, kind, side);
	}

	/** The ground. Powered legs take the sting out of it, but not without a mark. @param blocks how far the fall would have hurt */
	public static void land(ServerPlayerEntity p, float blocks, float soft) {
		SuitLoadout l = SuitLoadout.of(p);
		float hard = (float) (blocks * soft * p.getAttributeValue(EntityAttributes.GENERIC_FALL_DAMAGE_MULTIPLIER)) - SOFT;
		if (hard <= 0 || l.isEmpty() || SuitFlag.RETRACTED.on(p) || p.isCreative()) return;
		if (SuitFlag.FLYING.on(p)) return;
		Map<SuitSlot, Float> share = new EnumMap<>(SuitSlot.class);
		share.put(SuitSlot.LEFT_LEG, .42f);
		share.put(SuitSlot.RIGHT_LEG, .42f);
		if (hard > 12) share.put(SuitSlot.CHEST, .16f);
		apply(p, l, share, Math.min(260, hard * 4.5f) / (float) OwConfig.get().suitDurability, Kind.CRACK, Side.ANY);
	}

	/** Seen from the one who wears it. */
	private static Side side(ServerPlayerEntity p, Vec3d from) {
		Vec3d to = from.subtract(p.getPos());
		if (to.horizontalLengthSquared() < .05) return Side.ANY;
		float a = MathHelper.wrapDegrees((float) Math.toDegrees(MathHelper.atan2(-to.x, to.z)) - p.bodyYaw);
		return Math.abs(a) < 50 ? Side.FRONT : Math.abs(a) > 130 ? Side.BACK : a > 0 ? Side.RIGHT : Side.LEFT;
	}

	/** Which component is where something flew into the body. */
	private static SuitSlot at(ServerPlayerEntity p, Vec3d hit, Random r) {
		float y = (float) ((hit.y - p.getY()) / Math.max(.5f, p.getHeight()));
		Vec3d to = hit.subtract(p.getPos());
		float yaw = p.bodyYaw * MathHelper.RADIANS_PER_DEGREE;
		double right = -MathHelper.cos(yaw) * to.x - MathHelper.sin(yaw) * to.z, off = Math.abs(right) / Math.max(.2f, p.getWidth());
		boolean isRight = Math.abs(right) < .02 ? r.nextBoolean() : right > 0;
		if (y > .80f) return SuitSlot.HELMET;
		if (y > .40f) return off > .38 || r.nextInt(4) == 0 ? isRight ? SuitSlot.RIGHT_ARM : SuitSlot.LEFT_ARM : SuitSlot.CHEST;
		return isRight ? SuitSlot.RIGHT_LEG : SuitSlot.LEFT_LEG;
	}

	private static SuitSlot weighted(Random r) {
		float k = r.nextFloat();
		return k < .34f ? SuitSlot.CHEST : k < .51f ? SuitSlot.LEFT_ARM : k < .68f ? SuitSlot.RIGHT_ARM : k < .80f ? SuitSlot.HELMET : k < .90f ? SuitSlot.LEFT_LEG : SuitSlot.RIGHT_LEG;
	}

	private static void apply(ServerPlayerEntity p, SuitLoadout l, Map<SuitSlot, Float> share, float total, Kind kind, Side side) {
		Random r = p.getRandom();
		boolean broke = false, changed = false;
		for (Map.Entry<SuitSlot, Float> e : share.entrySet()) {
			SuitSlot slot = e.getKey();
			for (int i = 0; i < 6 && !whole(l, slot); i++) slot = weighted(r);      // nothing there, or nothing left of it: its neighbours take it
			if (!whole(l, slot)) for (SuitSlot s : SuitSlot.VALUES) if (whole(l, s)) slot = s;
			if (!whole(l, slot)) return;
			ItemStack s = l.get(slot);
			float points = total * e.getValue();
			int n = (int) points + (r.nextFloat() < points - (int) points ? 1 : 0);
			if (n <= 0) continue;
			s.setDamage(Math.min(s.getMaxDamage() - 1, s.getDamage() + n));
			int size = points > 60 ? 3 : points > 26 ? 2 : points > 12 ? 1 : 0;
			for (int i = points > 40 ? 2 : 1; i > 0; i--) scar(s, mark(kind, side, size, r.nextInt(0x10000)));
			changed = true;
			broke |= SuitPieceItem.isBroken(s);
		}
		if (!changed) return;
		SuitManager.worn(p, l, broke);
		dev.orbitwright.quest.QuestEngine.happened(p, "scarred");
	}

	/** Makes everything a player wears look and work as if it had been through that much, 0..1. */
	public static boolean age(ServerPlayerEntity p, float level) {
		SuitLoadout l = SuitLoadout.of(p);
		if (l.isEmpty()) return false;
		for (SuitSlot s : SuitSlot.VALUES) {
			ItemStack i = l.get(s);
			if (i.isEmpty()) continue;
			i.remove(ModComponents.SCARS);
			i.setDamage(Math.round(level * (i.getMaxDamage() - 1)));
			List<Integer> marks = new ArrayList<>();
			for (int n = room(level) - 2; n > 0; n--) marks.add(mark(Kind.values()[p.getRandom().nextInt(5) % 4], Side.ANY, p.getRandom().nextInt(level > .4f ? 4 : 3), p.getRandom().nextInt(0x10000)));
			if (!marks.isEmpty()) i.set(ModComponents.SCARS, marks);
		}
		SuitManager.worn(p, l, level >= 1);
		return true;
	}

	private static boolean whole(SuitLoadout l, SuitSlot s) {
		return !l.get(s).isEmpty() && !SuitPieceItem.isBroken(l.get(s));
	}

	private SuitWear() {}
}
