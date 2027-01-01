package dev.orbitwright.client.render;

import dev.orbitwright.block.BigMachineBlock;
import dev.orbitwright.block.entity.EarthbreakerBlockEntity;
import dev.orbitwright.block.entity.MachineBlockEntity;
import dev.orbitwright.block.entity.OmegaForgeBlockEntity;
import dev.orbitwright.block.entity.OmegaForgeBlockEntity.Stage;
import dev.orbitwright.block.entity.StabilizerBlockEntity;
import dev.orbitwright.client.cinema.Director;
import dev.orbitwright.client.fx.Fx;
import dev.orbitwright.client.gfx.Lamps;
import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.MeshPose;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.client.multiverse.Other;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.StrategicRecipe;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.Locale;

/** The three machines that fill many blocks: everything about them that moves. */
public final class BigMachineRenderer<T extends MachineBlockEntity> implements BlockEntityRenderer<T> {
	private interface Look<T> {
		void draw(T be, MatrixStack matrices, VertexConsumerProvider buffers, int light, float time, float delta, Anim a, TextRenderer text);
	}

	/** What a machine remembers from frame to frame. */
	private static final class Anim {
		float busy, turn, heat, glass, tilt, last = -1;

		float step(float time) {
			float d = last < 0 ? 0 : MathHelper.clamp(time - last, 0, 5);
			last = time;
			return d;
		}

		static float to(float now, float goal, float rate, float dt) {
			return now + (goal - now) * (1 - (float) Math.exp(-rate * dt));
		}
	}

	private final Look<T> look;
	private final TextRenderer text;

	private BigMachineRenderer(BlockEntityRendererFactory.Context c, Look<T> look) {
		this.look = look;
		this.text = c.getTextRenderer();
	}

	@Override
	public void render(T be, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay) {
		if (be.getWorld() == null || !be.getCachedState().contains(BigMachineBlock.FACING)) return;
		if (!(be.clientState instanceof Anim)) be.clientState = new Anim();
		matrices.push();
		matrices.translate(.5, 0, .5);
		matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(be.getCachedState().get(BigMachineBlock.FACING).asRotation()));
		look.draw(be, matrices, buffers, WorldRenderer.getLightmapCoordinates(be.getWorld(), be.getPos().up(2)), be.age + delta, delta, (Anim) be.clientState, text);
		matrices.pop();
	}

	@Override
	public boolean rendersOutsideBoundingBox(T be) {
		return true;
	}

	@Override
	public int getRenderDistance() {
		return 256;
	}

	private static String key(Enum<?> e) {
		return e.name().toLowerCase(Locale.ROOT);
	}

	private static Vec3d place(MatrixStack m, float x, float y, float z) {
		Vector3f p = m.peek().getPositionMatrix().transformPosition(x / 16, y / 16, z / 16, new Vector3f());
		return new Vec3d(p.x, p.y, p.z);
	}

	private static boolean near(MachineBlockEntity be, double far) {
		return be.getPos().getSquaredDistance(MinecraftClient.getInstance().gameRenderer.getCamera().getPos()) < far * far;
	}

	// ------------------------------------------------------------------ Omega Forge

	/** Feet of the four arms on the platforms, in pixels. */
	private static final float[][] FEET = {{35, 30.4f, -13}, {-35, 30.4f, -13}, {35, 30.4f, 13}, {-35, 30.4f, 13}};
	private static final float UPPER = 22, LOWER = 21, TOOL = 6.4f;

	public static BigMachineRenderer<OmegaForgeBlockEntity> forge(BlockEntityRendererFactory.Context c) {
		return new BigMachineRenderer<>(c, BigMachineRenderer::drawForge);
	}

	private static void drawForge(OmegaForgeBlockEntity be, MatrixStack ms, VertexConsumerProvider b, int light, float time, float delta, Anim a, TextRenderer text) {
		Mesh m = Meshes.get("omega_forge"), armMesh = Meshes.get("forge_arm");
		if (m == null || armMesh == null) return;
		float dt = a.step(time), p = be.progress(delta);
		boolean on = be.running(), power = be.stored() > 0;
		Stage stage = be.stage();
		a.busy = Anim.to(a.busy, on ? 1 : 0, .07f, dt);
		a.turn += dt * (.006f * (power ? 1 : 0) + a.busy * (stage == Stage.ENERGIZING ? .16f : stage == Stage.CALIBRATION ? .03f : .055f));
		a.heat = Anim.to(a.heat, on && stage == Stage.ENERGIZING ? 1 : on && stage == Stage.CALIBRATION ? .35f : 0, .05f, dt);
		a.glass = Anim.to(a.glass, be.busy() && stage != Stage.ENERGIZING && stage != Stage.CALIBRATION ? 0 : 1, .06f, dt);
		float lift = a.busy * (stage == Stage.PREPARATION ? 6 : 0), beat = MathHelper.sin(time * .21f);
		MeshPose pose = m.pose();
		pose.rotate("ring_a", a.heat * .22f * MathHelper.sin(a.turn), a.turn, 0).rotate("ring_b", 0, -a.turn * 1.4f, a.heat * .26f * MathHelper.cos(a.turn * .9f)).rotate("ring_c", -a.heat * .22f * MathHelper.sin(a.turn), a.turn, 0);
		pose.offset("ring_a", 0, -lift * .5f + a.busy * 2.2f * MathHelper.sin(time * .045f), 0).offset("ring_b", 0, a.busy * 1.6f * MathHelper.sin(time * .037f + 1), 0).offset("ring_c", 0, lift * .5f + a.busy * 2.2f * MathHelper.sin(time * .045f + 2), 0);
		pose.offset("crown", 0, 4 - 7 * a.busy * (stage == Stage.ENERGIZING ? 1 : .35f + .25f * MathHelper.sin(time * .05f)), 0).rotate("crown", 0, a.turn * .4f, 0);
		for (int i = 0; i < 4; i++) pose.offset("piston_" + i, 0, a.busy * (3 + 6 * MathHelper.sin(time * .09f + i * 1.6f)), 0);
		pose.offset("carriage", 0, 0, a.busy * 15 * MathHelper.sin(time * .021f)).scale("glass", 1, Math.max(.02f, a.glass), 1);
		pose.tint("status", switch (be.status()) {
			case RUNNING -> 0x5FD8FF;
			case READY -> 0x6BFF9C;
			case NO_POWER, BLOCKED -> 0xFF5A40;
			case MISSING -> 0xFFC040;
			default -> 0x406878;
		});
		float glow = power ? .55f + .45f * a.busy * (.8f + .2f * beat) : .06f;
		MeshRenderer.draw(m, pose, ms, b, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD, glow);
		// ---- the work piece
		RecipeEntry<StrategicRecipe> r = be.recipe();
		ItemStack out = be.getStack(OmegaForgeBlockEntity.OUTPUT), show = be.busy() && r != null ? r.value().result() : out;
		Matrix4f mat = ms.peek().getPositionMatrix();
		float grown = be.busy() ? MathHelper.clamp((p - Stage.FABRICATION.from()) / (Stage.FABRICATION.part + Stage.ASSEMBLY.part), 0, 1) : 1;
		if (be.busy() && stage == Stage.PREPARATION && r != null) {         // everything it needs circles in
			List<CountedIngredient> all = r.value().ingredients();
			float in = p / Stage.PREPARATION.part;
			for (int i = 0; i < all.size(); i++) {
				float an = MathHelper.TAU * i / all.size() + time * .05f, far = .78f * (1 - in * in);
				ms.push();
				ms.translate(MathHelper.cos(an) * far, 2.3f + .5f * MathHelper.sin(an * 2 + time * .03f) * (1 - in), MathHelper.sin(an) * far);
				ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time * 4));
				ms.scale(.42f, .42f, .42f);
				MinecraftClient.getInstance().getItemRenderer().renderItem(all.get(i).display(), ModelTransformationMode.FIXED, light, OverlayTexture.DEFAULT_UV, ms, b, be.getWorld(), 0);
				ms.pop();
			}
		} else if (!show.isEmpty()) {
			float s = 1.05f * (.25f + .75f * grown);
			ms.push();
			ms.translate(0, 2.3f + .04f * MathHelper.sin(time * .07f), 0);
			ms.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(time * (1 + 2 * a.heat)));
			ms.scale(s, s, s);
			MinecraftClient.getInstance().getItemRenderer().renderItem(show, ModelTransformationMode.FIXED, 0xF000F0, OverlayTexture.DEFAULT_UV, ms, b, be.getWorld(), 0);
			ms.pop();
		}
		int hue = stage == Stage.ENERGIZING || stage == Stage.CALIBRATION ? 0xB8A0FF : 0x7FDCFF;
		if (power) {
			Fx.halo(b, mat, 0, 14 / 16f, 0, 1.3f + .1f * beat, 0x7FDCFF, .35f + .3f * a.busy);
			Fx.halo(b, mat, 0, 2.3f, 0, 1.5f + 1.6f * a.heat, hue, .3f * a.busy + .9f * a.heat);
		}
		Lamps.glow(place(ms, 0, 40, 0), 9 + 5 * a.heat, hue, power ? .5f * a.busy + 2.2f * a.heat * (.9f + .1f * beat) : 0);
		// ---- arms
		boolean welding = on && (stage == Stage.FABRICATION || stage == Stage.ASSEMBLY);
		for (int i = 0; i < 4; i++) {
			float[] f = FEET[i];
			float sx = Math.signum(f[0]), o = i * 1.9f, w = a.busy * (stage == Stage.ENERGIZING || stage == Stage.CALIBRATION ? 0 : 1);
			float busyX = sx * (6.5f + 2.5f * MathHelper.sin(time * .061f + o)), busyY = 36 + 11 * MathHelper.sin(time * .043f + o * 2), busyZ = Math.signum(f[2]) * 3 + 5 * MathHelper.sin(time * .052f + o);
			Vector3f tip = new Vector3f(MathHelper.lerp(w, sx * 27, busyX), MathHelper.lerp(w, 52 + 2 * MathHelper.sin(time * .02f + o), busyY), MathHelper.lerp(w, f[2] * 1.5f, busyZ));
			Vector3f dir = new Vector3f(MathHelper.lerp(w, -sx * .5f, -sx), MathHelper.lerp(w, -.9f, -.12f), -Math.signum(f[2]) * .25f).normalize();
			arm(armMesh, new Vector3f(f), tip, dir, ms, b, light, power ? 1 : .08f);
			if (welding && ((int) (time * .11f + o) & 3) != 0) {
				float flash = .6f + .4f * MathHelper.sin(time * 7.3f + o * 5) * MathHelper.sin(time * 2.9f + o);
				Fx.halo(b, mat, tip.x / 16, tip.y / 16, tip.z / 16, .22f + .3f * flash, 0xBFE8FF, .5f + .5f * flash);
				Lamps.glow(place(ms, tip.x, tip.y, tip.z), 7, 0xBFE8FF, 1.5f * flash * a.busy);
				Fx.beam(b, place(ms, tip.x, tip.y, tip.z), place(ms, busyX * .15f, 37, busyZ * .2f), .018f, 0x9FE0FF, .8f * flash, time, false);
			}
		}
		if (a.heat > .05f) {                                                 // the crown pours it in
			Fx.beam(b, place(ms, 0, 58, 0), place(ms, 0, 40, 0), .10f * a.heat, hue, a.heat, time, true);
			for (int i = 0; i < 3; i++) {
				float an = a.turn * 1.7f + i * MathHelper.TAU / 3, y = 24 + i * 13;
				Fx.beam(b, place(ms, MathHelper.cos(an) * 14, y, MathHelper.sin(an) * 14), place(ms, 0, 37, 0), .03f, hue, .7f * a.heat, time + i * 9, false);
			}
		}
		// ---- hologram over the console
		if (!power || !near(be, 26)) return;
		ms.push();
		ms.translate(24 / 16f, 33 / 16f, 31 / 16f);
		ms.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(8));
		ms.scale(.0125f, -.0125f, .0125f);
		Matrix4f h = ms.peek().getPositionMatrix();
		int c = be.status() == OmegaForgeBlockEntity.Status.NO_POWER || be.status() == OmegaForgeBlockEntity.Status.BLOCKED ? 0xFF6050 : 0x8FE8FF;
		Holo.backing(b, h, -58, -34, 116, 66);
		Holo.panel(b, h, -58, -34, 116, 66, 0x2FA8E8, .28f);
		label(text, r == null ? Text.translatable("screen.orbitwright.omega.select") : r.value().result().getName(), 0, -28, 108, 0xFF000000 | c, h, b);
		label(text, be.busy() && on ? Text.translatable("screen.orbitwright.omega.stage." + key(stage)) : Text.translatable("screen.orbitwright.omega.status." + key(be.status())), 0, -15, 108, 0xFFBFEFFF, h, b);
		if (be.busy()) {
			label(text, Text.literal(MathHelper.floor(p * 100) + "%"), 0, 0, 108, 0xFF000000 | c, h, b);
			float x = -50;
			for (Stage s : Stage.ALL) {
				float w = 100 * s.part;
				Holo.bar(b, h, x, 18, w - 2, 5, MathHelper.clamp((p - s.from()) / s.part, 0, 1), s == stage ? 0x9FF0FF : 0x3FA0D0);
				x += w;
			}
		} else Holo.bar(b, h, -50, 18, 100, 5, be.stored() / (float) be.capacity(), 0x5FD8FF);
		ms.pop();
	}

	private static void arm(Mesh mesh, Vector3f base, Vector3f tip, Vector3f in, MatrixStack ms, VertexConsumerProvider b, int light, float power) {
		Vector3f wrist = new Vector3f(in).mul(-TOOL).add(tip), reach = new Vector3f(wrist).sub(base);
		float d = MathHelper.clamp(reach.length(), 4, UPPER + LOWER - .3f);
		Vector3f n = new Vector3f(reach).normalize();
		wrist.set(n).mul(d).add(base);
		Vector3f pole = new Vector3f(Math.signum(base.x) * .25f, 1, Math.signum(base.z) * .35f);
		pole.sub(new Vector3f(n).mul(pole.dot(n))).normalize();
		float along = (UPPER * UPPER - LOWER * LOWER + d * d) / (2 * d), out = MathHelper.sqrt(Math.max(0, UPPER * UPPER - along * along));
		Vector3f elbow = new Vector3f(n).mul(along).add(new Vector3f(pole).mul(out)).add(base), hinge = new Vector3f(n).cross(pole).normalize();
		GantryRenderer.draw(mesh, ms, b, light, OverlayTexture.DEFAULT_UV, power, base, new Vector3f(0, 1, 0), new Vector3f(1, 0, 0), 0, "mount");
		GantryRenderer.draw(mesh, ms, b, light, OverlayTexture.DEFAULT_UV, power, base, new Vector3f(elbow).sub(base), hinge, 0, "upper");
		GantryRenderer.draw(mesh, ms, b, light, OverlayTexture.DEFAULT_UV, power, elbow, new Vector3f(wrist).sub(elbow), hinge, 0, "lower");
		GantryRenderer.draw(mesh, ms, b, light, OverlayTexture.DEFAULT_UV, power, wrist, in, Math.abs(in.y) > .9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0), .7f, "tool");
	}

	static void label(TextRenderer text, Text t, float x, float y, float wide, int color, Matrix4f m, VertexConsumerProvider buffers) {
		float k = Math.min(1, wide / Math.max(1, text.getWidth(t)));
		text.draw(t, x / k - text.getWidth(t) / 2f, y / k, color, false, new Matrix4f(m).scale(k), buffers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0, MeshRenderer.FULL_BRIGHT);
	}

	// ------------------------------------------------------------------ Reality Stabilizer

	public static BigMachineRenderer<StabilizerBlockEntity> stabilizer(BlockEntityRendererFactory.Context c) {
		return new BigMachineRenderer<>(c, BigMachineRenderer::drawStabilizer);
	}

	/** Direction to the approaching Earth in the machine's own axes. */
	private static Vec3d toSky(MatrixStack ms, MachineBlockEntity be, Vec3d from, float far) {
		Incursion i = Other.here();
		Vector3f d = i == null ? new Vector3f(0, 1, 0) : Incursion.direction(i.seed, i.step());
		return from.add(d.x * far, d.y * far, d.z * far);
	}

	private static void drawStabilizer(StabilizerBlockEntity be, MatrixStack ms, VertexConsumerProvider b, int light, float time, float delta, Anim a, TextRenderer text) {
		Mesh m = Meshes.get("reality_stabilizer");
		if (m == null) return;
		float dt = a.step(time), lock = be.lock() / 100;
		boolean run = be.state() == StabilizerBlockEntity.State.RUNNING, done = be.state() == StabilizerBlockEntity.State.DONE, cool = be.state() == StabilizerBlockEntity.State.COOLING, power = be.stored() > 0;
		a.busy = Anim.to(a.busy, run || done ? 1 : 0, .05f, dt);
		a.heat = Anim.to(a.heat, be.heat() / 100, .2f, dt);
		a.tilt = Anim.to(a.tilt, run ? be.swing(delta) : 0, .25f, dt);
		a.turn += dt * ((power && !cool ? .012f : 0) + a.busy * (.06f + .12f * lock));
		float wild = a.busy * (1 - lock * .8f), flap = a.tilt * .6f;
		MeshPose pose = m.pose();
		pose.rotate("ring_a", wild * .9f * MathHelper.sin(a.turn * .7f) + flap, a.turn, flap * .6f).rotate("ring_b", a.busy * 1.57f * (1 - lock) + wild * .5f * MathHelper.cos(a.turn * .9f), -a.turn * 1.3f, flap).rotate("ring_c", -flap, a.turn * 1.9f, a.busy * 1.57f * (1 - lock));
		float hover = power && !cool ? 1.2f * MathHelper.sin(time * .05f) : -9;
		for (String r : new String[]{"ring_a", "ring_b", "ring_c"}) pose.offset(r, 0, hover, 0);
		float s = (power && !cool ? .55f : .25f) + .5f * a.busy + .07f * MathHelper.sin(time * .4f) * a.busy;
		pose.scale("core", s, s, s).offset("core", 0, hover, 0).tint("core", cool ? 0xFF5030 : a.heat > .5f ? 0xFFB060 : 0xE0F6FF);
		pose.tint("status", cool ? 0xFF3B28 : run ? a.heat > .6f ? 0xFF7A30 : 0x5FD8FF : done ? 0x6BFF9C : power ? 0x3F90C0 : 0x304858);
		MeshRenderer.draw(m, pose, ms, b, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD, !power ? .06f : cool ? .15f + .1f * MathHelper.sin(time * .9f) : .6f + .4f * a.busy);
		Matrix4f mat = ms.peek().getPositionMatrix();
		int hue = Globes.Mix.of(0x7FDCFF, 0xFF6A30, MathHelper.clamp(a.heat * 1.3f - .3f, 0, 1));
		if (power) Fx.halo(b, mat, 0, (40 + hover) / 16f, 0, .8f + 1.8f * a.busy, hue, .4f + .5f * a.busy);
		Lamps.glow(place(ms, 0, 46 + hover, 0), 8 + 9 * a.busy, hue, power ? .45f + (1.4f + 1.4f * lock) * a.busy : 0);
		if (a.busy > .05f) for (int i = 0; i < 4; i++) {
			float an = MathHelper.HALF_PI * i + MathHelper.PI / 4, tx = MathHelper.sin(an) * 9.4f, tz = MathHelper.cos(an) * 9.4f;
			Fx.beam(b, place(ms, tx, 55.8f, tz), place(ms, 0, 41 + hover, 0), .035f * a.busy, hue, .8f * a.busy, time + i * 13, false);
		}
		if (run || done) {
			Vec3d from = place(ms, 0, 46 + hover, 0);
			float w = .06f + .32f * lock + (done ? .25f * Math.max(0, 1 - be.time() / 60f) : 0);
			Fx.beam(b, from, toSky(ms, be, from, 220), w, hue, a.busy * (.45f + .55f * lock), time, false);
		}
		if (!power || !near(be, 24)) return;
		ms.push();
		ms.translate(0, 31 / 16f, 18 / 16f);
		ms.scale(.0115f, -.0115f, .0115f);
		Matrix4f h = ms.peek().getPositionMatrix();
		Holo.panel(b, h, -46, -18, 92, 38, cool ? 0xFF5030 : 0x2FA8E8, .28f);
		label(text, Text.translatable("screen.orbitwright.stabilizer.state." + key(be.state())), 0, -13, 84, cool ? 0xFFFF7050 : 0xFFBFEFFF, h, b);
		Holo.bar(b, h, -38, 2, 76, 4, run || done ? lock : be.stored() / (float) be.capacity(), run || done ? 0x6BFF9C : 0x5FD8FF);
		if (run || cool) Holo.bar(b, h, -38, 9, 76, 3, be.heat() / 100, 0xFF6A30);
		ms.pop();
	}

	// ------------------------------------------------------------------ Earthbreaker

	public static BigMachineRenderer<EarthbreakerBlockEntity> breaker(BlockEntityRendererFactory.Context c) {
		return new BigMachineRenderer<>(c, BigMachineRenderer::drawBreaker);
	}

	private static void drawBreaker(EarthbreakerBlockEntity be, MatrixStack ms, VertexConsumerProvider b, int light, float time, float delta, Anim a, TextRenderer text) {
		Mesh m = Meshes.get("earthbreaker");
		if (m == null) return;
		float dt = a.step(time), t = be.time() + delta;
		boolean charging = be.state() == EarthbreakerBlockEntity.State.CHARGING, firing = be.state() == EarthbreakerBlockEntity.State.FIRING;
		float fill = be.stored() / (float) be.capacity(), wind = charging ? MathHelper.clamp(t / EarthbreakerBlockEntity.COUNTDOWN, 0, 1) : firing ? 1 : 0;
		float shot = firing ? MathHelper.clamp(Math.min(t / 6, (EarthbreakerBlockEntity.FIRING - t) / 40), 0, 1) : 0;
		a.busy = Anim.to(a.busy, wind, firing ? .5f : .08f, dt);
		a.turn += dt * (.01f * Math.min(1, fill * 4) + .34f * a.busy * a.busy);
		a.heat = Anim.to(a.heat, firing ? 1 : be.state() == EarthbreakerBlockEntity.State.COOLING ? Math.max(0, .8f - t / 900) : 0, .08f, dt);
		float shake = a.busy * a.busy * .35f;
		MeshPose pose = m.pose();
		pose.rotate("coil_a", 0, a.turn, 0).rotate("coil_b", 0, -a.turn * 1.25f, 0).rotate("coil_c", 0, a.turn * 1.5f, 0);
		pose.offset("coil_a", 0, 6 * a.busy, 0).offset("coil_b", 0, 3 * a.busy, 0).offset("iris", 0, 3.4f * a.busy - 5 * shot, 0).rotate("iris", 0, a.turn * .3f, 0);
		pose.offset("barrel", shake * MathHelper.sin(time * 5.1f), -4.5f * shot, shake * MathHelper.cos(time * 4.3f));
		int hue = a.heat > .4f ? 0xFFB070 : 0x8FD8FF;
		pose.tint("status", charging ? (int) (time / 5) % 2 == 0 ? 0xFF3020 : 0x401010 : firing ? 0xFFFFFF : fill >= 1 ? 0xFF6A40 : 0x5FA8D0);
		MeshRenderer.draw(m, pose, ms, b, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD, fill <= 0 ? .05f : Math.min(1, .25f + .5f * fill + .4f * a.busy));
		Matrix4f mat = ms.peek().getPositionMatrix();
		if (fill > 0) Fx.halo(b, mat, 0, 66 / 16f, 0, .6f + .7f * fill + 2.2f * a.busy, hue, .3f * fill + .7f * a.busy);
		Lamps.glow(place(ms, 0, 66, 0), 9 + 16 * a.busy, hue, .5f * fill + 3.2f * a.busy);
		if (shot > 0) Lamps.glow(place(ms, 0, 96, 0), 40, 0xFFD8B0, 6 * shot);
		if (a.busy > .04f) {
			for (int i = 0; i < 4; i++) {
				float an = MathHelper.HALF_PI * i + MathHelper.PI / 4;
				Fx.beam(b, place(ms, MathHelper.sin(an) * 17.5f, 38, MathHelper.cos(an) * 17.5f), place(ms, 0, 40, 0), .07f * a.busy, hue, a.busy, time + i * 7, false);
			}
			for (int i = 0; i < 5; i++) {                                     // light is drawn up the barrel
				float y = (time * (.8f + 2.5f * a.busy) + i * 11) % 55;
				Fx.halo(b, mat, 0, (30 + y) / 16f, 0, .3f + .9f * a.busy, 0xFFFFFF, .5f * a.busy);
			}
		}
		if (shot > 0) {
			Vec3d from = place(ms, 0, 82, 0);
			Vector3f d = be.aim();
			Fx.beam(b, from, from.add(d.x * 420, d.y * 420, d.z * 420), .55f * shot, hue, shot, time, true);
			Fx.beam(b, from, from.add(d.x * 420, d.y * 420, d.z * 420), 1.3f * shot, 0xFF8A50, .35f * shot, -time, false);
			Fx.halo(b, mat, 0, 84 / 16f, 0, 9 * shot, 0xFFE0C0, shot);
			if (MinecraftClient.getInstance().player != null && dt > 0) Director.shake(be.getPos().toCenterPos(), .5f * shot, 70);
		}
		if (fill <= 0 || !near(be, 26)) return;
		ms.push();
		ms.translate(0, 34 / 16f, 33 / 16f);
		ms.scale(.0125f, -.0125f, .0125f);
		Matrix4f h = ms.peek().getPositionMatrix();
		Holo.panel(b, h, -52, -22, 104, 44, 0xE85030, .26f);
		Earth e = be.target();
		label(text, e == null ? Text.translatable("screen.orbitwright.breaker.no_target") : e.title(), 0, -17, 96, 0xFFFFD0B8, h, b);
		label(text, charging ? Text.literal(String.format(Locale.ROOT, "%.1f", Math.max(0, (EarthbreakerBlockEntity.COUNTDOWN - t) / 20))) : Text.translatable("screen.orbitwright.breaker.state." + key(be.state())), 0, -4, 96, charging ? 0xFFFF5038 : 0xFFBFEFFF, h, b);
		Holo.bar(b, h, -44, 11, 88, 5, fill, fill >= 1 ? 0xFF7A50 : 0x5FD8FF);
		ms.pop();
	}
}
