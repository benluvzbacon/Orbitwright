package dev.orbitwright.client.render;

import dev.orbitwright.block.MachineBlock;
import dev.orbitwright.block.entity.ForgeBlockEntity;
import dev.orbitwright.client.cinema.Director;
import dev.orbitwright.client.fx.Fx;
import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.MeshPose;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.client.mesh.Plates;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** The forge: fire, bellows, and on the anvil a heap of scrap that takes the shape of a real component blow by blow. */
public final class ForgeRenderer implements BlockEntityRenderer<ForgeBlockEntity> {
	private static final float FACE = ForgeBlockEntity.FACE;

	/** What moves by itself on the client. */
	private static final class Anim {
		float shape = -1, lastShape, fire = .3f, lastFire = .3f, blow, lastBlow, pump, lastPump;
	}

	private static Anim anim(ForgeBlockEntity f) {
		if (f.clientState instanceof Anim a) return a;
		Anim a = new Anim();
		f.clientState = a;
		return a;
	}

	private final TextRenderer text;

	public ForgeRenderer(BlockEntityRendererFactory.Context ctx) {
		text = ctx.getTextRenderer();
	}

	@Override
	public int getRenderDistance() {
		return 96;
	}

	@Override
	public boolean rendersOutsideBoundingBox(ForgeBlockEntity f) {
		return f.loaded();
	}

	// ------------------------------------------------------------------ what everybody sees and hears at the same moment

	public static void init() {
		ForgeBlockEntity.show = new ForgeBlockEntity.Show() {
			@Override
			public void strike(ForgeBlockEntity f, int quality) {
				Anim a = anim(f);
				World w = f.getWorld();
				a.blow = quality == 0 ? .25f : 1;
				float[] s = f.spot();
				Vec3d at = quality == 3 ? f.at(s[0], f.top(), s[1]) : f.at(s[0] * .4f, f.top() - .06f, s[1] * .4f);
				Random r = w.getRandom();
				int n = quality == 0 ? 2 : 5 + quality * quality * 2;
				for (int i = 0; i < n; i++) {
					double d = r.nextDouble() * MathHelper.TAU, v = (.05 + .16 * r.nextDouble()) * (.6 + .2 * quality);
					w.addParticle(ModParticles.SPARK, at.x, at.y, at.z, Math.cos(d) * v, .03 + .13 * r.nextDouble(), Math.sin(d) * v);
				}
				Director.shake(at, .07f + .035f * quality, 5);
			}

			@Override
			public void pump(ForgeBlockEntity f) {
				Anim a = anim(f);
				a.pump = 1;
				World w = f.getWorld();
				for (int i = 0; i < 8; i++) {
					Vec3d at = f.at(-.40f + w.random.nextFloat() * .55f, .50f, -.40f + w.random.nextFloat() * .08f);
					w.addParticle(i % 2 == 0 ? ModParticles.SPARK : ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, w.random.nextGaussian() * .012, .012 + w.random.nextFloat() * .03, w.random.nextGaussian() * .012);
				}
			}

			@Override
			public void done(ForgeBlockEntity f) {
				World w = f.getWorld();
				for (int i = 0; i < 22; i++) {
					Vec3d at = f.at(w.random.nextFloat() * .8f - .4f, .65f + w.random.nextFloat() * .3f, w.random.nextFloat() * .5f - .25f);
					w.addParticle(ModParticles.STEAM, at.x, at.y, at.z, w.random.nextGaussian() * .03, .03 + w.random.nextFloat() * .06, w.random.nextGaussian() * .03);
				}
				Director.shake(f.at(0, 1, 0), .22f, 5);
			}

			@Override
			public void tick(ForgeBlockEntity f) {
				Anim a = anim(f);
				a.lastFire = a.fire;
				a.lastBlow = a.blow;
				a.lastPump = a.pump;
				if (a.shape < 0 || !f.loaded()) a.shape = f.loaded() ? f.progress() : 0;
				a.lastShape = a.shape;
				a.shape += (f.progress() - a.shape) * .4f;
				a.fire += ((f.loaded() ? .45f + .55f * f.heat() : .32f) - a.fire) * .15f;
				a.blow = a.blow < .02f ? 0 : a.blow * .62f;
				a.pump = Math.max(0, a.pump - .11f);
				World w = f.getWorld();
				var p = MinecraftClient.getInstance().player;
				if (p == null || p.squaredDistanceTo(f.getPos().toCenterPos()) > 32 * 32) return;
				if (f.age % (f.loaded() ? 9 : 26) == 0) {
					Vec3d at = f.at(-.40f + w.random.nextFloat() * .55f, .48f, -.40f);
					w.addParticle(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 0, .012, 0);
					if (w.random.nextInt(3) == 0) w.addParticle(ParticleTypes.SMOKE, at.x, at.y + .15, at.z, 0, .03, 0);
				}
				if (f.cooling() > 0 && f.cooling() < 24 && f.age % 2 == 0) {
					Vec3d at = f.at(w.random.nextFloat() * .7f - .35f, .8f, w.random.nextFloat() * .4f - .2f);
					w.addParticle(ModParticles.STEAM, at.x, at.y, at.z, 0, .05, 0);
				}
			}
		};
	}

	// ------------------------------------------------------------------ the component on the anvil

	/** A plate: where it belongs, where it lies as scrap, and when its turn comes. */
	private record Bit(Vector3f mid, Vector3f heap, Vector3f axis, float angle, float turn, float shade) { }

	/** How a component lies on the anvil: turned so that its front is up, a helmet stands. */
	private static final class Lie {
		final Mesh mesh;
		final Map<Mesh.Bone, Bit[]> bits = new IdentityHashMap<>();
		final Vector3f centre;
		final Quaternionf turn;
		final float size, half;

		Lie(SuitSlot slot, Mesh mesh) {
			this.mesh = mesh;
			boolean stands = slot == SuitSlot.HELMET;
			Matrix3f basis = stands ? new Matrix3f(1, 0, 0, 0, -1, 0, 0, 0, -1) : new Matrix3f(0, 0, -1, 1, 0, 0, 0, -1, 0);
			turn = basis.getNormalizedRotation(new Quaternionf());
			Vector3f low = new Vector3f(1e9f), high = new Vector3f(-1e9f);
			record Raw(Mesh.Bone bone, int group, Vector3f mid, float key) { }
			List<Raw> all = new ArrayList<>();
			for (String name : SuitRig.bones(slot)) if (mesh.has(name)) {
				Mesh.Bone b = mesh.bone(name);
				bits.put(b, new Bit[b.groups.length]);
				for (int g = 0; g < b.groups.length; g++) {
					if (b.groups[g].base()) continue;
					float[] x = b.box(b.groups[g]);
					Vector3f p0 = new Vector3f(x[0] + b.px, x[1] + b.py, x[2] + b.pz), p1 = new Vector3f(x[3] + b.px, x[4] + b.py, x[5] + b.pz);
					low.min(p0);
					high.max(p1);
					// what lies underneath comes first
					all.add(new Raw(b, g, p0.add(p1).div(2), 0));
				}
			}
			centre = new Vector3f(low).add(high).div(2);
			Vector3f span = new Vector3f(high).sub(low);
			half = (stands ? span.y : span.z) / 2;
			size = Math.min(Math.min(14.4f / (stands ? span.x : span.y), 8.6f / (stands ? span.z : span.x)), ForgeBlockEntity.tall(slot, 1) / (2 * half));
			all.sort(Comparator.comparingDouble(r -> stands ? -r.mid.y : -r.mid.z));
			Quaternionf back = new Quaternionf(turn).conjugate();
			java.util.Random r = new java.util.Random(41 + slot.ordinal());
			for (int i = 0; i < all.size(); i++) {
				Raw p = all.get(i);
				float a = r.nextFloat() * MathHelper.TAU, d = (float) Math.sqrt(r.nextFloat());
				Vector3f heap = back.transform(new Vector3f(MathHelper.cos(a) * d * 4.6f, .7f + (1 - d) * 3.4f, MathHelper.sin(a) * d * 2.8f).div(size).sub(0, half, 0)).add(centre);
				bits.get(p.bone)[p.group] = new Bit(p.mid, heap, new Vector3f(r.nextFloat() - .5f, r.nextFloat() - .5f, r.nextFloat() - .5f).normalize(), (r.nextFloat() - .5f) * 4.4f, i / (float) Math.max(1, all.size() - 1), .72f + .28f * r.nextFloat());
			}
		}
	}

	private static final Lie[] LIES = new Lie[SuitSlot.VALUES.length];

	private static Lie lie(SuitSlot slot) {
		Mesh mesh = Meshes.get(SuitType.MK_1);
		Lie l = LIES[slot.ordinal()];
		if (l == null || l.mesh != mesh) LIES[slot.ordinal()] = l = new Lie(slot, mesh);
		return l;
	}

	private static Plates plates(Lie lie, float shape, float heat) {
		Matrix4f m = new Matrix4f();
		return new Plates() {
			@Override
			public Matrix4f at(Mesh.Bone b, int group) {
				Bit[] all = lie.bits.get(b);
				Bit p = all == null ? null : all[group];
				if (p == null) return SEATED;
				float q = MathHelper.clamp((shape * 1.42f - p.turn) / .42f, 0, 1);
				if (q >= 1) return SEATED;
				q = q * q * (3 - 2 * q);
				float size = .62f + .38f * q;
				return m.translation(new Vector3f(p.heap).lerp(p.mid, q)).rotate((1 - q) * p.angle, p.axis).scale(size).translate(-p.mid.x, -p.mid.y, -p.mid.z);
			}

			@Override
			public float heat(Mesh.Bone b, int group) {
				Bit[] all = lie.bits.get(b);
				return all == null || all[group] == null ? 0 : heat * all[group].shade;
			}

			@Override
			public float ghost(Mesh.Bone b, int group) {
				return 0;
			}

			@Override
			public Matrix4f drift(Mesh.Bone b, int group) {
				return SEATED;
			}
		};
	}

	// ------------------------------------------------------------------ drawing

	@Override
	public void render(ForgeBlockEntity f, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay) {
		Mesh m = Meshes.get("forge_anvil");
		if (m == null || f.getWorld() == null || !f.getCachedState().contains(MachineBlock.FACING)) return;
		Anim a = anim(f);
		light = WorldRenderer.getLightmapCoordinates(f.getWorld(), f.getPos().up());
		float time = f.age + delta, fire = MathHelper.lerp(delta, a.lastFire, a.fire), flicker = .86f + .14f * MathHelper.sin(time * .9f) * MathHelper.sin(time * .31f + 1), pump = MathHelper.sin(MathHelper.lerp(delta, a.lastPump, a.pump) * MathHelper.PI);
		matrices.push();
		matrices.translate(.5, 0, .5);
		matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(f.getCachedState().get(MachineBlock.FACING).asRotation()));
		MeshPose pose = m.pose();
		pose.scale("hide", 1, 1 - .62f * pump, 1).offset("board", 0, -1.86f * pump, 0);
		MeshRenderer.draw(m, pose, matrices, buffers, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD, Math.min(1, fire * flicker + .3f * pump));
		Matrix4f root = matrices.peek().getPositionMatrix();
		Fx.halo(buffers, root, -.12f, .46f, -.40f, .34f + .14f * pump, 0xFF7A20, (fire * .8f + .35f * pump) * flicker);
		if (f.loaded()) piece(f, a, delta, time, matrices, buffers, light);
		matrices.pop();
		label(f, matrices, buffers);
	}

	private void piece(ForgeBlockEntity f, Anim a, float delta, float time, MatrixStack matrices, VertexConsumerProvider buffers, int light) {
		SuitSlot slot = f.slot();
		Lie lie = lie(slot);
		float shape = f.cooling() > 0 ? 1 : MathHelper.clamp(MathHelper.lerp(delta, a.lastShape, a.shape), 0, 1), blow = MathHelper.lerp(delta, a.lastBlow, a.blow), k = lie.size;
		SuitRig rig = SuitRig.stand(SuitType.MK_1);
		for (SuitSlot s : SuitSlot.VALUES) if (s != slot) rig.type[s.ordinal()] = null;
		if (slot.isArm() || slot.isLeg()) rig.limb(slot, 0, 0, 0);
		rig.reveal[slot.ordinal()] = f.cooling() > 0 ? MeshRenderer.BASE_PHASE : .001f;      // the lining goes in at the very end
		rig.plates = plates(lie, shape, Math.min(1, f.heat() + .35f * blow * f.heat()));
		rig.power = .03f;
		matrices.push();
		matrices.translate(0, FACE / 16, 0);
		matrices.scale(1 + .05f * blow, 1 - .13f * blow, 1 + .05f * blow);
		matrices.translate(0, lie.half * k / 16, 0);
		matrices.multiply(lie.turn);
		matrices.scale(k, k, k);
		matrices.translate(-lie.centre.x / 16, -lie.centre.y / 16, -lie.centre.z / 16);
		rig.draw(matrices, buffers, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD);
		matrices.pop();
		Matrix4f m = matrices.peek().getPositionMatrix();
		if (f.heat() > .05f) Fx.halo(buffers, m, 0, FACE / 16 + .1f, 0, .62f, 0xFF6A18, f.heat() * .34f + .3f * blow);
		if (f.cooling() > 0 || f.heat() < ForgeBlockEntity.COLD) return;
		// here
		float[] s = f.spot();
		float y = f.top() + .03f, beat = .5f + .5f * MathHelper.sin(time * .42f), r = .075f + .03f * beat;
		Fx.arc(buffers, m, s[0], y, s[1], r, r + .028f, 0, MathHelper.TAU, 0xFFF2C0, .95f, .95f);
		Fx.arc(buffers, m, s[0], y, s[1], 0, r, 0, MathHelper.TAU, 0xFFB040, .55f, .15f);
		Fx.halo(buffers, m, s[0], y, s[1], .13f, 0xFFE0A0, .55f + .35f * beat);
	}

	/** Which part it is, what it takes, how hot it is and how far along: only for somebody who stands at the anvil. */
	private void label(ForgeBlockEntity f, MatrixStack matrices, VertexConsumerProvider buffers) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null || mc.options.hudHidden || f.cooling() > 0) return;
		boolean aimed = mc.crosshairTarget instanceof BlockHitResult h && h.getBlockPos().equals(f.getPos()) && mc.crosshairTarget.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK;
		if (!aimed && (!mc.player.getMainHandStack().isOf(ModItems.FORGING_HAMMER) || mc.player.squaredDistanceTo(f.getPos().toCenterPos()) > 9)) return;
		List<CountedIngredient> needs = f.loaded() ? List.of() : ForgeBlockEntity.needs(f.getWorld(), f.slot());
		float w = 124, h = f.loaded() ? 50 : 30 + 10 * needs.size();
		matrices.push();
		// behind the anvil, seen from where one stands: never in front of the work
		Vec3d eye = mc.gameRenderer.getCamera().getPos();
		double dx = f.getPos().getX() + .5 - eye.x, dz = f.getPos().getZ() + .5 - eye.z, far = Math.max(.01, Math.hypot(dx, dz));
		matrices.translate(.5 + dx / far * .8, .88, .5 + dz / far * .8);
		matrices.multiply(mc.gameRenderer.getCamera().getRotation());
		matrices.scale(.0088f, -.0088f, .0088f);
		matrices.translate(0, -h, 0);
		Matrix4f m = matrices.peek().getPositionMatrix();
		Holo.backing(buffers, m, -w / 2, 0, w, h);
		Holo.panel(buffers, m, -w / 2, 0, w, h, 0xC8752A, .30f);
		line(Text.translatable("forge.orbitwright.title", ForgeBlockEntity.name(f.slot())), 0, 4, 0xFFFFC66E, true, m, buffers);
		if (!f.loaded()) {
			float y = 16;
			for (CountedIngredient c : needs) {
				int have = mc.player.isCreative() ? c.count() : c.countIn(mc.player.getInventory());
				line(c.display().getName(), -w / 2 + 6, y, 0xFFE4D8C8, false, m, buffers);
				Text n = Text.literal(Math.min(have, c.count()) + "/" + c.count());
				text.draw(n, w / 2 - 6 - text.getWidth(n), y, have >= c.count() ? 0xFF8CE08C : 0xFFFF7A5C, false, m, buffers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0, MeshRenderer.FULL_BRIGHT);
				y += 10;
			}
			line(Text.translatable("forge.orbitwright." + (mc.player.isSneaking() ? "other" : "load")), 0, y + 2, 0xFFB09A80, true, m, buffers);
		} else {
			line(Text.translatable("forge.orbitwright.heat"), -w / 2 + 6, 16, 0xFFE4D8C8, false, m, buffers);
			Holo.bar(buffers, m, -w / 2 + 38, 17.5f, w - 44, 5, f.heat(), f.heat() < ForgeBlockEntity.COLD ? 0x5A7A9A : 0xFF7A28);
			line(Text.translatable("forge.orbitwright.shape"), -w / 2 + 6, 26, 0xFFE4D8C8, false, m, buffers);
			Holo.bar(buffers, m, -w / 2 + 38, 27.5f, w - 44, 5, f.progress(), 0xFFD060);
			line(Text.translatable("forge.orbitwright." + (f.heat() < ForgeBlockEntity.COLD ? "bellows" : f.heat() < .7f ? "hotter" : "strike")), 0, 38, 0xFFB09A80, true, m, buffers);
		}
		matrices.pop();
	}

	private void line(Text t, float x, float y, int color, boolean centred, Matrix4f m, VertexConsumerProvider buffers) {
		text.draw(t, centred ? x - text.getWidth(t) / 2f : x, y, color, false, m, buffers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0, MeshRenderer.FULL_BRIGHT);
	}
}
