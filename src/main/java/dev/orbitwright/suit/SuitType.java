package dev.orbitwright.suit;

import com.mojang.serialization.Codec;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.text.Text;
import net.minecraft.util.StringIdentifiable;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;

import static dev.orbitwright.suit.Ability.*;

/** Everything that makes a suit play differently lives here. Speeds are blocks per tick, energy is SE. */
public enum SuitType implements StringIdentifiable {
	MK_1("mk_1", null, 0, 0,
			new Reactor(12_000, 5), new Flight(.50f, .62f, .030f, .955f, .55f, 40, 52, 64),
			new Frame(new int[]{2, 5, 2, 3}, 0.5f, .05f, 420, 3f, 1.15f, -.08f, 0f, 1f), new Weapons(0f, 0f), 0xFF9A3C, 0xFFB45A,
			EnumSet.of(FLIGHT, FLAMETHROWER)),
	MK_2("mk_2", MK_1, 4, 60_000,
			new Reactor(60_000, 14), new Flight(.85f, 2.05f, .060f, .950f, .60f, 12, 26, 70),
			new Frame(new int[]{3, 6, 2, 3}, 1f, .04f, 700, 4f, 1.4f, .10f, .06f, 1f), new Weapons(6f, 0f), 0x9FE8FF, 0x7FE3FF,
			EnumSet.of(FLIGHT, HOVER, PULSARS, EMERGENCY_FLIGHT, TARGETING, HUD, AFTERBURNER, ICING)),
	MK_3("mk_3", MK_2, 8, 150_000,
			new Reactor(100_000, 24), new Flight(.95f, 1.85f, .065f, .940f, .62f, 12, 25, 64),
			new Frame(new int[]{3, 8, 3, 4}, 2f, .06f, 1100, 5f, 1.6f, .12f, .08f, 1f), new Weapons(8f, 5f), 0x9FE8FF, 0x7FE3FF,
			EnumSet.of(FLIGHT, HOVER, PULSARS, COREBEAM, EMERGENCY_FLIGHT, TARGETING, HUD, MISSILES)),
	MK_4("mk_4", MK_3, 10, 220_000,
			new Reactor(140_000, 42), new Flight(1.05f, 1.95f, .075f, .935f, .66f, 9, 19, 50),
			new Frame(new int[]{3, 8, 3, 4}, 2.25f, .06f, 1250, 5.5f, 1.8f, .16f, .10f, 1f), new Weapons(9f, 6f), 0x9FE8FF, 0x7FE3FF,
			EnumSet.of(FLIGHT, HOVER, PULSARS, COREBEAM, EMERGENCY_FLIGHT, TARGETING, HUD, WRIST_LASER)),
	MK_5("mk_5", MK_4, 12, 260_000,
			new Reactor(50_000, 20), new Flight(.70f, 1.20f, .055f, .940f, .50f, 16, 34, 80),
			new Frame(new int[]{2, 6, 2, 3}, 1f, .03f, 650, 5f, 1.5f, .20f, .08f, 1f), new Weapons(8f, 4f), 0x9FE8FF, 0xFF8080,
			EnumSet.of(FLIGHT, HOVER, PULSARS, COREBEAM, EMERGENCY_FLIGHT, TARGETING, HUD, SUITCASE)),
	MK_42("mk_42", MK_4, 16, 350_000,
			new Reactor(120_000, 34), new Flight(1.10f, 2.10f, .085f, .930f, .70f, 11, 23, 58),
			new Frame(new int[]{3, 7, 3, 4}, 2f, .05f, 900, 5.5f, 1.8f, .18f, .10f, 1f), new Weapons(9f, 6f), 0x9FE8FF, 0xFFD27A,
			EnumSet.of(FLIGHT, HOVER, PULSARS, COREBEAM, EMERGENCY_FLIGHT, TARGETING, HUD, RECALL, DISPATCH)),
	MK_43("mk_43", MK_42, 20, 500_000,
			new Reactor(200_000, 55), new Flight(1.20f, 2.30f, .090f, .930f, .74f, 11, 22, 56),
			new Frame(new int[]{4, 8, 3, 5}, 3f, .07f, 1600, 6.5f, 2.0f, .18f, .12f, 1f), new Weapons(11f, 7.5f), 0x9FE8FF, 0x7FE3FF,
			EnumSet.of(FLIGHT, HOVER, PULSARS, COREBEAM, EMERGENCY_FLIGHT, TARGETING, HUD, RECALL, SENTRY)),
	MK_44("mk_44", MK_43, 28, 900_000,
			new Reactor(400_000, 70), new Flight(.55f, .95f, .028f, .960f, .40f, 34, 60, 120),
			new Frame(new int[]{5, 11, 5, 7}, 5f, .16f, 4200, 16f, 3.2f, -.05f, .16f, 1.55f), new Weapons(20f, 11f), 0xFFC27A, 0xFFA040,
			EnumSet.of(FLIGHT, HOVER, PULSARS, COREBEAM, EMERGENCY_FLIGHT, TARGETING, HUD, RECALL, GROUND_SLAM)),
	MK_50("mk_50", MK_43, 32, 1_100_000,
			new Reactor(350_000, 110), new Flight(1.35f, 2.55f, .110f, .920f, .82f, 9, 18, 48),
			new Frame(new int[]{4, 9, 4, 5}, 4f, .09f, 2200, 8f, 2.4f, .24f, .14f, 1f), new Weapons(13f, 9f), 0xA8ECFF, 0x9AD8FF,
			EnumSet.of(FLIGHT, HOVER, PULSARS, COREBEAM, EMERGENCY_FLIGHT, TARGETING, HUD, RECALL, NANOTECH, NANO_SHIELD, SELF_REPAIR)),
	MK_85("mk_85", MK_50, 48, 2_000_000,
			new Reactor(600_000, 200), new Flight(1.50f, 2.90f, .125f, .915f, .90f, 8, 16, 44),
			new Frame(new int[]{5, 10, 4, 6}, 5f, .11f, 3200, 10f, 2.8f, .28f, .16f, 1f), new Weapons(16f, 12f), 0xB8F2FF, 0xFFD890,
			EnumSet.of(FLIGHT, HOVER, PULSARS, COREBEAM, EMERGENCY_FLIGHT, TARGETING, HUD, RECALL, NANOTECH, ENERGY_BLADE, SELF_REPAIR, LIGHTNING_ABSORPTION)),
	/** no plates and no nanites: a liquid metal that listens to its wearer */
	MK_100("mk_100", MK_85, 64, 8_000_000,
			new Reactor(1_200_000, 360), new Flight(1.62f, 3.15f, .14f, .918f, .98f, 8, 16, 46),
			new Frame(new int[]{6, 12, 5, 7}, 6f, .14f, 4800, 13f, 3.2f, .32f, .18f, 1f), new Weapons(20f, 15f), 0x9CF1FF, 0xC4F2FF,
			EnumSet.of(FLIGHT, HOVER, PULSARS, COREBEAM, EMERGENCY_FLIGHT, TARGETING, HUD, RECALL, NANOTECH, STRANDS, SELF_REPAIR, LIGHTNING_ABSORPTION, LIQUID_METAL));

	public record Reactor(int capacity, int recharge) { }

	/** cruise/boost top speed, acceleration, coasting drag, vertical speed; cost per tick while hovering, cruising and boosting */
	public record Flight(float cruise, float boost, float accel, float drag, float climb, int hoverCost, int cruiseCost, int boostCost) { }

	/** armour of helmet / chest / one arm / one leg, toughness and knockback resistance per piece, durability, powered bonuses, body scale */
	public record Frame(int[] armor, float toughness, float knockback, int durability, float melee, float mining, float speed, float jump, float scale) { }

	/** pulsar damage of an uncharged shot, corebeam damage per hit */
	public record Weapons(float pulsar, float corebeam) { }

	/** Turns the name of a suit as it was saved into the name it has now. For add-ons that bring worlds over from elsewhere. */
	public static java.util.function.UnaryOperator<String> aliases = java.util.function.UnaryOperator.identity();
	public static final Codec<SuitType> CODEC = Codec.STRING.comapFlatMap(k -> {
		SuitType t = byKey(k);
		return t == null ? com.mojang.serialization.DataResult.error(() -> "Unknown suit: " + k) : com.mojang.serialization.DataResult.success(t);
	}, SuitType::asString);
	public static final PacketCodec<PacketByteBuf, SuitType> PACKET_CODEC = PacketCodecs.VAR_INT.<PacketByteBuf>cast().xmap(i -> values()[Math.floorMod(i, values().length)], SuitType::ordinal);

	public final String key;
	/** the number in its name: "42" of MK 42 */
	public final String number;
	@Nullable public final SuitType requires;
	public final int researchChips;
	public final int researchEnergy;
	public final Reactor reactor;
	public final Flight flight;
	public final Frame frame;
	public final Weapons weapons;
	public final int thrusterColor;
	public final int hudColor;
	private final Set<Ability> abilities;

	SuitType(String key, @Nullable SuitType requires, int chips, int researchEnergy, Reactor reactor, Flight flight, Frame frame, Weapons weapons, int thruster, int hud, Set<Ability> abilities) {
		this.key = key;
		this.number = key.substring(3);
		this.requires = requires;
		this.researchChips = chips;
		this.researchEnergy = researchEnergy;
		this.reactor = reactor;
		this.flight = flight;
		this.frame = frame;
		this.weapons = weapons;
		this.thrusterColor = thruster;
		this.hudColor = hud;
		this.abilities = abilities;
	}

	public boolean has(Ability ability) {
		return abilities.contains(ability);
	}

	public Set<Ability> abilities() {
		return java.util.Collections.unmodifiableSet(abilities);
	}

	/** The suit-specific ability on the special key. */
	public Ability special() {
		for (Ability a : abilities) if (a.ordinal() >= FLAMETHROWER.ordinal() && a.ordinal() <= STRANDS.ordinal()) return a;
		throw new IllegalStateException(key);
	}

	public int armor(SuitSlot slot) {
		return frame.armor[slot == SuitSlot.HELMET ? 0 : slot == SuitSlot.CHEST ? 1 : slot.isArm() ? 2 : 3];
	}

	public Text title() {
		return Text.translatable("suit.orbitwright." + key);
	}

	@Override
	public String asString() {
		return key;
	}

	@Nullable
	public static SuitType byKey(String key) {
		key = aliases.apply(key);
		for (SuitType t : values()) if (t.key.equals(key)) return t;
		return null;
	}
}
