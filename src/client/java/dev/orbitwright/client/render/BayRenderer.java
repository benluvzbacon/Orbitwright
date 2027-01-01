package dev.orbitwright.client.render;

import dev.orbitwright.block.ArmorBayBlock;
import dev.orbitwright.block.MachineBlock;
import dev.orbitwright.block.entity.ArmorBayBlockEntity;
import dev.orbitwright.cinema.Track;
import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.client.fx.Fx;
import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.MeshPose;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.registry.ModParticles;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.block.BlockState;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/** The hall of armor: a suit behind glass. When it is called the doors open and it flies out, when it is sent home it flies in. */
public final class BayRenderer implements BlockEntityRenderer<ArmorBayBlockEntity> {
	private static final float SCALE = .80f, FLOOR = 5.6f / 16;
	/** When a suit is standing in the bay again, and how long the way out is. */
	private static final int HOME = 32, OUT = 38;

	/** Per bay on this client. */
	private static final class State {
		final SuitRig rig = SuitRig.stand(null);
		float work, lastWork;
		int age = -1;
		/** The way it takes: up into the open sky, or straight ahead as far as there is room. */
		boolean up;
		float room;
		long seen = Long.MIN_VALUE;
	}

	private final TextRenderer text;

	public BayRenderer(BlockEntityRendererFactory.Context ctx) {
		text = ctx.getTextRenderer();
	}

	@Override
	public boolean rendersOutsideBoundingBox(ArmorBayBlockEntity be) {
		return true;
	}

	@Override
	public int getRenderDistance() {
		return 96;
	}

	private static State state(ArmorBayBlockEntity be) {
		if (be.clientState instanceof State s) return s;
		State s = new State();
		be.clientState = s;
		return s;
	}

	@Override
	public void render(ArmorBayBlockEntity be, float delta, MatrixStack m, VertexConsumerProvider buffers, int light, int overlay) {
		Mesh mesh = Meshes.get("armor_bay");
		World w = be.getWorld();
		BlockState block = be.getCachedState();
		if (mesh == null || w == null || !block.contains(MachineBlock.FACING)) return;
		State s = state(be);
		boolean powered = be.stored() > 0;
		if (s.age != be.age) {
			s.age = be.age;
			s.lastWork = s.work;
			s.work += ((be.working() ? 1 : 0) - s.work) * .1f;
		}
		Direction front = block.get(MachineBlock.FACING);
		float out = (float) (w.getTime() - be.left()) + delta, in = (float) (w.getTime() - be.comes()) + delta, time = be.age + delta;
		boolean leaving = out >= 0 && out < ArmorBayBlockEntity.LEAVE, coming = in > -8 && in < ArmorBayBlockEntity.ARRIVE;
		float open = 0;
		if (leaving) open = Track.smooth(0, 9, out) * (1 - Track.smooth(28, 42, out));
		if (coming) open = Math.max(open, Track.smooth(-7, 3, in) * (1 - Track.smooth(HOME + 1, HOME + 13, in)));

		m.push();
		m.translate(.5, 0, .5);
		m.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(front.asRotation()));
		MeshPose p = mesh.pose();
		p.rotate("door_left", 0, open * 1.95f, 0).rotate("door_right", 0, -open * 1.95f, 0);
		p.show("trim_left", !ArmorBayBlockEntity.joins(block, w.getBlockState(be.getPos().offset(front.rotateYCounterclockwise())))).show("trim_right", !ArmorBayBlockEntity.joins(block, w.getBlockState(be.getPos().offset(front.rotateYClockwise()))));
		SuitType stored = in < HOME ? null : be.suit();
		float hold = stored == null ? 0 : coming ? Track.smooth(HOME, HOME + 8, in) : 1;
		p.rotate("clamp_left", 0, -(1 - hold) * .9f, 0).rotate("clamp_right", 0, (1 - hold) * .9f, 0);
		float work = MathHelper.lerp(delta, s.lastWork, s.work), breathe = .5f + .5f * MathHelper.sin(time * .16f);
		p.tint("status", !powered ? 0xFF4A3A : leaving || coming ? 0xFFB040 : be.working() ? 0x58C8FF : stored != null ? 0x58FF9A : 0x3F88A8);
		MeshRenderer.solid(mesh, p, m, buffers, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD, powered ? 1 - work * .25f * breathe : .12f);

		if (stored != null) suit(be, s, m, buffers, light, stored, 1 - work * .45f * breathe, time);
		else if (leaving && out < OUT && be.moving() != null) flight(be, s, m, buffers, light, front, out, time);
		else if (coming && in >= 0 && in < HOME && be.moving() != null) flight(be, s, m, buffers, light, front, (HOME - in) / HOME * OUT, time);

		Matrix4f mat = m.peek().getPositionMatrix();
		if (powered) {
			Fx.halo(buffers, mat, 0, 40f / 16, 1.6f / 16, .5f, 0xBFE8FF, .16f + .10f * open);
			if (work > .05f) for (int i = 0; i < 2; i++) {                    // charge runs up the light lines
				float y = .45f + (time * .035f + i * .5f) % 1 * 1.95f;
				Fx.halo(buffers, mat, 5.1f / 16, y, -6.4f / 16, .13f, 0x9FE8FF, work * .8f);
				Fx.halo(buffers, mat, -5.1f / 16, y, -6.4f / 16, .13f, 0x9FE8FF, work * .8f);
			}
			plate(be, m, buffers, stored);
		}
		MeshRenderer.glass(mesh, p, m, buffers, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD);
		m.pop();
	}

	/** The name of the suit on the lintel. */
	private void plate(ArmorBayBlockEntity be, MatrixStack m, VertexConsumerProvider buffers, @Nullable SuitType t) {
		m.push();
		m.translate(0, 45.6f / 16, 6.36f / 16);
		m.scale(.0098f, -.0098f, .0098f);
		Matrix4f mat = m.peek().getPositionMatrix();
		Text name = t == null ? Text.translatable("block.orbitwright.armor_bay") : t.title();
		float w = text.getWidth(name), k = Math.min(1.25f, 76 / w);
		m.push();
		m.scale(k, k, 1);
		text.draw(name, -w / 2, -4, t == null ? 0xFF3F7890 : 0xFFCFF4FF, false, m.peek().getPositionMatrix(), buffers, TextRenderer.TextLayerType.POLYGON_OFFSET, 0, MeshRenderer.FULL_BRIGHT);
		m.pop();
		if (t != null) Holo.bar(buffers, mat, -38, 9, 76, 4, be.charge() / 100f, be.integrity() < 40 ? 0xFF7A50 : 0x7FE8FF);
		m.pop();
	}

	private static void dress(ArmorBayBlockEntity be, SuitRig rig, boolean moving) {
		for (SuitSlot slot : SuitSlot.VALUES) {
			int i = slot.ordinal();
			rig.type[i] = moving ? (be.movingMask() >> i & 1) != 0 ? be.moving() : null : be.heldPiece(slot).getItem() instanceof SuitPieceItem p ? p.suit : null;
			rig.reveal[i] = 1;
			dev.orbitwright.client.mesh.Wear.put(rig.wear, slot, moving ? net.minecraft.item.ItemStack.EMPTY : be.heldPiece(slot));
		}
	}

	private static void suit(ArmorBayBlockEntity be, State s, MatrixStack m, VertexConsumerProvider buffers, int light, SuitType type, float power, float time) {
		dress(be, s.rig, false);
		s.rig.relax(type);
		s.rig.power = power;
		m.push();
		m.translate(0, FLOOR, -.02);
		draw(s.rig, m, buffers, light, type, 0, time);
		m.pop();
	}

	private static void draw(SuitRig rig, MatrixStack m, VertexConsumerProvider buffers, int light, SuitType type, float thrust, float time) {
		m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
		m.scale(-SCALE, -SCALE, SCALE);
		m.translate(0, -1.501f, 0);
		rig.draw(m, buffers, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD);
		Matrix4f body = rig.type[SuitSlot.CHEST.ordinal()] == null ? null : rig.bone(m, SuitSlot.CHEST, "body");
		if (body != null) Fx.halo(buffers, body, 0, SuitRig.reactorY(type), SuitRig.reactorZ(type), .26f, type.thrusterColor, .5f * rig.power);
		Cinema.jets(rig, m, buffers, type, thrust, time);
	}

	/** Out of the door, then away. @param t ticks since it let go */
	private static void flight(ArmorBayBlockEntity be, State s, MatrixStack m, VertexConsumerProvider buffers, int light, Direction front, float t, float time) {
		SuitType type = be.moving();
		look(be, s, front);
		float ahead = Track.smooth(8, 20, t) * 1.35f, lift = Track.smooth(4, 13, t) * .16f, boost = Math.max(0, t - 19), away = boost * boost * .07f;
		if (!s.up && ahead + away > s.room) return;                            // it has gone round a corner
		dress(be, s.rig, true);
		s.rig.relax(type);
		s.rig.power = 1;
		float spread = Track.smooth(10, 20, t);
		s.rig.limb(SuitSlot.LEFT_ARM, .10f * spread, 0, -.13f - .32f * spread);
		s.rig.limb(SuitSlot.RIGHT_ARM, .10f * spread, 0, .13f + .32f * spread);
		s.rig.limb(SuitSlot.LEFT_LEG, .12f * spread, -.05f, -.045f - .05f * spread);
		s.rig.limb(SuitSlot.RIGHT_LEG, -.05f * spread, .05f, .045f + .05f * spread);
		m.push();
		m.translate(0, FLOOR + lift + (s.up ? away : away * .05f), ahead + (s.up ? 0 : away));
		if (!s.up) m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(62 * Track.smooth(18, 28, t)), 0, .9f, 0);
		draw(s.rig, m, buffers, light, type, Track.smooth(3, 10, t) * (1 + .3f * Track.smooth(18, 24, t)), time);
		m.pop();
	}

	private static void look(ArmorBayBlockEntity be, State s, Direction front) {
		World w = be.getWorld();
		if (w.getTime() - s.seen < 20) return;
		s.seen = w.getTime();
		BlockPos ahead = be.getPos().offset(front);
		s.up = w.isSkyVisible(ahead.up(2)) && w.isSkyVisible(be.getPos().offset(front, 2).up(2));
		Vec3d from = Vec3d.ofBottomCenter(be.getPos()).add(Vec3d.of(front.getVector()).multiply(.6)).add(0, 1.3, 0), to = from.add(Vec3d.of(front.getVector()).multiply(28));
		HitResult hit = w.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, net.minecraft.block.ShapeContext.absent()));
		s.room = (float) hit.getPos().distanceTo(from);
	}

	/** Steam out of the open door; called once per tick. */
	public static void tick(World w, ArmorBayBlockEntity be) {
		long t = w.getTime() - be.left();
		if (t < 0 || t > 14 || t % 2 != 0) return;
		Vec3d f = Vec3d.of(be.getCachedState().get(MachineBlock.FACING).getVector()), c = Vec3d.ofBottomCenter(be.getPos()).add(f.multiply(.55));
		w.addParticle(ModParticles.HAZE, c.x + (w.random.nextFloat() - .5) * .7, c.y + .4, c.z + (w.random.nextFloat() - .5) * .7, f.x * .05, .012, f.z * .05);
	}
}
