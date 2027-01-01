package dev.orbitwright.client.multiverse;

import dev.orbitwright.client.space.OtherEarths;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import net.fabricmc.fabric.api.client.rendering.v1.DimensionRenderingRegistry;
import net.minecraft.client.render.DimensionEffects;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/** Light and air of the alternate Earths, and what an incursion does to ours. All colours here are linear. */
public final class Air {
	private record Look(Vector3f zenith, Vector3f horizon, Vector3f sun, Vector3f fill, Vector3f night, float haze, int cloud) { }

	private static final Look[] LOOKS = {null,
			new Look(new Vector3f(.170f, .062f, .040f), new Vector3f(.640f, .235f, .095f), new Vector3f(.80f, .42f, .22f), new Vector3f(.92f, .56f, .40f), new Vector3f(.040f, .012f, .006f), 3.2f, 0x8A6A5A),
			new Look(new Vector3f(.035f, .300f, .360f), new Vector3f(.400f, .840f, .700f), new Vector3f(.86f, 1.0f, .84f), new Vector3f(.74f, 1.06f, .94f), new Vector3f(.004f, .026f, .026f), 2.4f, 0xDDF6EC),
			new Look(new Vector3f(.085f, .130f, .400f), new Vector3f(.560f, .470f, .720f), new Vector3f(1.0f, .86f, .92f), new Vector3f(.86f, .94f, 1.16f), new Vector3f(.010f, .016f, .040f), 2.6f, 0xE4E8FF),
			new Look(new Vector3f(.240f, .120f, .520f), new Vector3f(.930f, .560f, .840f), new Vector3f(1.06f, .90f, 1.04f), new Vector3f(1.06f, .90f, 1.12f), new Vector3f(.022f, .010f, .046f), 1.3f, 0xFFE6F8)};

	/** The game's own sky, for those who play without the light of the mod. */
	private static final class Effects extends DimensionEffects {
		Effects() {
			super(192, true, SkyType.NORMAL, false, false);
		}

		@Override
		public Vec3d adjustFogColor(Vec3d c, float day) {
			return c.multiply(day * .94 + .06, day * .94 + .06, day * .91 + .09);
		}

		@Override
		public boolean useThickFog(int x, int z) {
			return false;                                                    // would leave out the whole sky
		}
	}

	public static void init() {
		for (Earth e : Earth.ALL) if (e.alternate()) DimensionRenderingRegistry.registerDimensionEffects(e.world().getValue(), new Effects());
	}

	private static Look look(ClientWorld w) {
		Earth e = Earth.of(w.getRegistryKey());
		return e == null ? null : LOOKS[e.ordinal()];
	}

	public static float haze(ClientWorld w) {
		Look l = look(w);
		return (l == null ? 1 : l.haze) * (1 + 1.6f * Other.strangeness(0));
	}

	private static void to(Vector3f v, float r, float g, float b, float t) {
		v.lerp(new Vector3f(r, g, b), t);
	}

	private static float linear(int v) {
		return (float) Math.pow((v & 255) / 255f, 2.2);
	}

	/** Changes the colours of a frame in place. */
	public static void tint(ClientWorld w, float delta, float day, float rain, Vector3f direct, Vector3f ambient, Vector3f zenith, Vector3f horizon, Vector3f glow) {
		Look l = look(w);
		if (l != null) {
			float grey = 1 - .65f * rain, lum = .06f + .94f * day;
			zenith.lerp(new Vector3f(l.zenith).mul(lum * (.45f + .55f * grey)).add(l.night), .86f);
			horizon.lerp(new Vector3f(l.horizon).mul(lum * (.45f + .55f * grey)).add(new Vector3f(l.night).mul(2)), .78f);
			direct.mul(l.sun);
			ambient.mul(l.fill).add(l.night);
			glow.mul(l.sun);
		}
		float s = Other.strangeness(delta);
		Earth from = Other.colour();
		if (s <= 0 || from == null) return;
		float r = linear(from.rift >> 16), g = linear(from.rift >> 8), b = linear(from.rift), lum = .10f + .50f * day;
		to(zenith, r * lum * .55f, g * lum * .55f, b * lum * .55f, .40f * s);
		to(horizon, (r * .8f + .2f) * lum, (g * .8f + .1f) * lum, (b * .8f + .1f) * lum, .34f * s);
		direct.mul(MathHelper.lerp(s * .45f, 1, r * 1.1f + .2f), MathHelper.lerp(s * .45f, 1, g * 1.1f + .2f), MathHelper.lerp(s * .45f, 1, b * 1.1f + .2f));
		ambient.mul(MathHelper.lerp(s * .5f, 1, r * .9f + .35f), MathHelper.lerp(s * .5f, 1, g * .9f + .35f), MathHelper.lerp(s * .5f, 1, b * .9f + .35f));
		// so close, it stands between the land and the sun
		Incursion i = Other.here();
		float dusk = i == null ? 0 : .58f * MathHelper.clamp((Other.step(i, delta) - 3.6f) / 1.4f, 0, 1) * (i.running() || i.outcome() == dev.orbitwright.multiverse.Outcome.COLLAPSE ? 1 : Math.max(0, 1 - i.outcomeTicks() / 260f)) * Other.vividness();
		zenith.mul(1 - dusk);
		horizon.mul(1 - dusk * .9f);
		direct.mul(1 - dusk);
		ambient.mul(1 - dusk * .7f);
		// the other Earth shines, and so does everything that breaks or burns on it
		OtherEarths.Body o = OtherEarths.now;
		float big = Math.min(1, o.size * 1.6f), ring = o.open * Math.min(1, o.wide * 1.4f), shine = o.alpha * big * big, fire = o.alpha * big * (o.heat * .8f + o.cracks * .25f);
		ambient.add(linear(from.air >> 16) * shine * .32f + .55f * fire, linear(from.air >> 8) * shine * .32f + .17f * fire, linear(from.air) * shine * .32f + .05f * fire);
		ambient.add(r * ring * .22f, g * ring * .22f, b * ring * .22f);
		float f = Other.flash(delta);
		ambient.add((r * .5f + .5f) * f * .7f, (g * .5f + .5f) * f * .7f, (b * .5f + .5f) * f * .7f);
		horizon.add(r * f * .5f, g * f * .5f, b * f * .5f);
		zenith.add(r * f * .35f, g * f * .35f, b * f * .35f);
	}

	private Air() {}
}
