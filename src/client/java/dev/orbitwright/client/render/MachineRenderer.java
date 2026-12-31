package dev.orbitwright.client.render;

import dev.orbitwright.block.MachineBlock;
import dev.orbitwright.block.entity.*;
import dev.orbitwright.client.fx.Fx;
import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.MeshPose;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.recipe.FabricatingRecipe;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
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
import org.joml.Matrix4f;

/** Shared renderer of the single-block machines; each machine contributes its own moving parts. */
public final class MachineRenderer<T extends MachineBlockEntity> implements BlockEntityRenderer<T> {
	public interface Part<T> {
		/** Poses the mesh and returns the brightness of its lights. */
		float pose(T be, MeshPose pose, float time, float delta);
	}

	public interface Extra<T> {
		void draw(T be, MatrixStack matrices, VertexConsumerProvider buffers, int light, float time, float delta, TextRenderer text);
	}

	private final String mesh;
	private final Part<T> part;
	private final Extra<T> extra;
	private final TextRenderer text;

	public MachineRenderer(BlockEntityRendererFactory.Context ctx, String mesh, Part<T> part, Extra<T> extra) {
		this.mesh = mesh;
		this.part = part;
		this.extra = extra;
		this.text = ctx.getTextRenderer();
	}

	@Override
	public void render(T be, float delta, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay) {
		Mesh m = Meshes.get(mesh);
		if (m == null || be.getWorld() == null || !be.getCachedState().contains(MachineBlock.FACING)) return;
		float time = be.age + delta;
		matrices.push();
		matrices.translate(.5, 0, .5);
		matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(be.getCachedState().get(MachineBlock.FACING).asRotation()));
		MeshPose pose = m.pose();
		float glow = part.pose(be, pose, time, delta);
		MeshRenderer.draw(m, pose, matrices, buffers, light, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD, glow);
		if (extra != null) extra.draw(be, matrices, buffers, light, time, delta, text);
		matrices.pop();
	}

	@Override
	public boolean rendersOutsideBoundingBox(T be) {
		return be instanceof ChargingStationBlockEntity || be instanceof HoloDisplayBlockEntity;
	}

	@Override
	public int getRenderDistance() {
		return 96;
	}

	private static float approach(MachineBlockEntity be, float goal, float rate) {
		float[] s = be.clientState instanceof float[] f ? f : new float[]{goal, be.age, 0};
		int ticks = Math.max(0, Math.min(10, (int) (be.age - s[1])));
		for (int i = 0; i < ticks; i++) s[0] += (goal - s[0]) * rate;
		s[1] = be.age;
		be.clientState = s;
		return s[0];
	}

	// ------------------------------------------------------------------ the machines

	public static MachineRenderer<GeneratorBlockEntity> generator(BlockEntityRendererFactory.Context c) {
		return new MachineRenderer<>(c, "flux_core_generator", (be, p, t, d) -> {
			boolean on = be.currentOutput() > 0;
			float k = approach(be, on ? 1 : 0, .08f);
			p.rotate("coil", 0, t * .09f * k, 0).rotate("coil2", 0, -t * .15f * k, 0).offset("coil2", 0, MathHelper.sin(t * .08f) * .35f * k, 0);
			float pulse = 1 + .05f * MathHelper.sin(t * .35f) * k;
			p.scale("core", pulse * (.55f + .45f * k), .6f + .4f * k, pulse * (.55f + .45f * k));
			return .08f + .92f * k;
		}, (be, m, b, light, t, d, text) -> {
			float k = be.clientState instanceof float[] f ? f[0] : 0;
			Matrix4f mat = m.peek().getPositionMatrix();
			Fx.halo(b, mat, 0, .56f, 0, .55f + .03f * MathHelper.sin(t * .35f), 0x9FE8FF, .7f * k);
		});
	}

	public static MachineRenderer<StorageBlockEntity> storage(BlockEntityRendererFactory.Context c) {
		return new MachineRenderer<>(c, "energy_storage", (be, p, t, d) -> {
			float fill = approach(be, be.stored() / (float) be.capacity(), .15f);
			p.scale("level", 1, Math.max(.02f, fill), 1).show("level", fill > .004f);
			return fill > .004f ? .8f + .2f * MathHelper.sin(t * .1f) : .1f;
		}, null);
	}

	public static MachineRenderer<FabricatorBlockEntity> fabricator(BlockEntityRendererFactory.Context c) {
		return new MachineRenderer<>(c, "component_fabricator", (be, p, t, d) -> {
			float k = approach(be, be.running() ? 1 : 0, .15f), z = MathHelper.sin(t * .13f) * 4.2f * k, x = MathHelper.sin(t * .41f) * 3.8f * k;
			p.offset("gantry_x", 0, 0, z).offset("head", x, 0, z).offset("beam", x, 0, z).show("beam", k > .5f && (int) t % 7 != 0);
			return be.stored() > 0 ? 1 : .1f;
		}, (be, m, b, light, t, d, text) -> {
			RecipeEntry<FabricatingRecipe> r = be.recipe();
			ItemStack out = be.getStack(FabricatorBlockEntity.OUTPUT), show = be.running() && r != null ? r.value().result() : out;
			if (show.isEmpty()) return;
			float grow = be.running() ? .25f + .75f * be.progress(d) : 1;
			m.push();
			m.translate(0, .40f + .11f * grow, 0);
			m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 1.5f));
			m.scale(.42f, .42f * grow, .42f);
			MinecraftClient.getInstance().getItemRenderer().renderItem(show, ModelTransformationMode.FIXED, light, OverlayTexture.DEFAULT_UV, m, b, be.getWorld(), 0);
			m.pop();
			if (be.running()) {
				float z = MathHelper.sin(t * .13f) * 4.2f, x = MathHelper.sin(t * .41f) * 3.8f;
				Fx.halo(b, m.peek().getPositionMatrix(), x / 16, .38f + .2f * grow, z / 16, .14f + .05f * MathHelper.sin(t * 5), 0x9FE8FF, .9f);
			}
		});
	}

	public static MachineRenderer<AssemblyTableBlockEntity> table(BlockEntityRendererFactory.Context c) {
		return new MachineRenderer<>(c, "assembly_table", (be, p, t, d) -> {
			float k = approach(be, be.running() ? 1 : 0, .12f);
			for (int i = 0; i < 2; i++) {
				float o = i * 2.4f, s = i == 0 ? 1 : -1;
				String side = i == 0 ? "left" : "right";
				p.rotate("arm_" + side, k * (.30f + .14f * MathHelper.sin(t * .31f + o)), k * s * (-.55f + .35f * MathHelper.sin(t * .17f + o)), 0);
				p.rotate("tip_" + side, k * (.45f + .22f * MathHelper.sin(t * .27f + o)) - (1 - k) * .5f, 0, 0);
			}
			return be.stored() > 0 ? 1 : .1f;
		}, (be, m, b, light, t, d, text) -> {
			ItemStack piece = be.getStack(AssemblyTableBlockEntity.PIECE);
			if (piece.isEmpty()) return;
			m.push();
			m.translate(0, .80f + .27f, .04f);
			if (be.running()) m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(MathHelper.sin(t * .05f) * 30));
			m.scale(.55f, .55f, .55f);
			MinecraftClient.getInstance().getItemRenderer().renderItem(piece, ModelTransformationMode.NONE, light, OverlayTexture.DEFAULT_UV, m, b, be.getWorld(), 0);
			m.pop();
			if (be.running()) Fx.halo(b, m.peek().getPositionMatrix(), MathHelper.sin(t * .3f) * .12f, 1.05f + MathHelper.cos(t * .23f) * .1f, .16f, .15f + .06f * MathHelper.sin(t * 6), 0xBFE8FF, .9f);
		});
	}

	public static MachineRenderer<ComputerBlockEntity> computer(BlockEntityRendererFactory.Context c) {
		return new MachineRenderer<>(c, "research_computer", (be, p, t, d) -> {
			p.offset("screens", 0, MathHelper.sin(t * .05f) * .12f, 0);
			if (be.stored() <= 0) p.show("screens", false);
			return be.stored() > 0 ? .88f + .06f * MathHelper.sin(t * .6f) : .08f;
		}, (be, m, b, light, t, d, text) -> {
			if (be.stored() <= 0) return;
			m.push();
			m.translate(0, 1.16f, -.36f);
			m.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(5.7f));
			m.scale(.0062f, -.0062f, .0062f);
			SuitType r = be.researching();
			Text a = r != null ? Text.translatable("suit.orbitwright." + r.key) : Text.translatable("screen.orbitwright.computer.idle");
			Matrix4f mat = m.peek().getPositionMatrix();
			text.draw(a, -text.getWidth(a) / 2f, -8, 0xFFBFF4FF, false, mat, b, TextRenderer.TextLayerType.POLYGON_OFFSET, 0, MeshRenderer.FULL_BRIGHT);
			if (r != null) Holo.bar(b, mat, -40, 6, 80, 5, be.progress(), 0x7FE8FF);
			m.pop();
		});
	}

	public static MachineRenderer<HoloDisplayBlockEntity> holo(BlockEntityRendererFactory.Context c) {
		return new MachineRenderer<>(c, "holo_display", (be, p, t, d) -> {
			p.rotate("ring", 0, be.powered() ? t * .06f : 0, 0).offset("ring", 0, be.powered() ? .5f + MathHelper.sin(t * .07f) * .3f : 0, 0);
			return be.powered() ? 1 : .06f;
		}, (be, m, b, light, t, d, text) -> {
			if (!be.powered()) return;
			GantryBlockEntity g = be.source();
			SuitType type = g != null ? g.building() : be.suit();
			float k = 1.18f * (type == SuitType.MK_44 ? .86f : 1), flick = .92f + .08f * MathHelper.sin(t * 1.7f) * MathHelper.sin(t * .31f);
			SuitRig rig = SuitRig.stand(type), ghost = null;
			if (g != null && g.status() != GantryBlockEntity.Status.COMPLETE) {
				ghost = SuitRig.stand(type);
				for (SuitSlot s : SuitSlot.VALUES) {
					float built = g.built(s, d);
					rig.reveal[s.ordinal()] = built;
					if (built >= 1) ghost.type[s.ordinal()] = null;
				}
			}
			m.push();
			m.translate(0, .42f, 0);
			m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 + t * .8f));
			m.scale(-k, -k, k);
			m.translate(0, -1.501f, 0);
			rig.hologram(m, b, 0x58D0FF, .34f * flick, MeshRenderer.View.WORLD);
			if (ghost != null) ghost.hologram(m, b, 0xFF9A40, .14f * flick, MeshRenderer.View.WORLD);
			m.pop();
			Matrix4f mat = m.peek().getPositionMatrix();
			Fx.halo(b, mat, 0, .3f, 0, .7f, 0x2FA8E8, .5f);
			m.push();                                                     // caption turns towards the reader
			m.translate(0, 3.25f, 0);
			m.peek().getPositionMatrix().set3x3(new org.joml.Matrix3f());
			m.multiply(MinecraftClient.getInstance().gameRenderer.getCamera().getRotation());
			m.scale(.016f, -.016f, .016f);
			Text name = Text.translatable("suit.orbitwright." + type.key), info = g != null ? Text.literal(MathHelper.floor(g.totalProgress(d) * 100) + "%") : Text.translatable("suit.orbitwright." + type.key + ".role");
			text.draw(name, -text.getWidth(name) / 2f, 0, 0xFF9FEFFF, false, m.peek().getPositionMatrix(), b, TextRenderer.TextLayerType.POLYGON_OFFSET, 0, MeshRenderer.FULL_BRIGHT);
			text.draw(info, -text.getWidth(info) / 2f, 11, 0xFF4FB0D8, false, m.peek().getPositionMatrix(), b, TextRenderer.TextLayerType.POLYGON_OFFSET, 0, MeshRenderer.FULL_BRIGHT);
			m.pop();
		});
	}

	public static MachineRenderer<ChargingStationBlockEntity> charging(BlockEntityRendererFactory.Context c) {
		return new MachineRenderer<>(c, "charging_station", (be, p, t, d) -> {
			float k = approach(be, be.isEmpty() ? 0 : 1, .15f);
			p.rotate("clamp_left", 0, (1 - k) * .75f, 0).rotate("clamp_right", 0, -(1 - k) * .75f, 0);
			return be.stored() <= 0 ? .08f : be.charging() ? .75f + .25f * MathHelper.sin(t * .25f) : 1;
		}, (be, m, b, light, t, d, text) -> {
			if (be.isEmpty()) return;
			SuitType main = SuitType.MK_1;
			SuitRig rig = SuitRig.stand(null);
			for (SuitSlot s : SuitSlot.VALUES) {
				rig.type[s.ordinal()] = be.heldPiece(s).getItem() instanceof SuitPieceItem p ? p.suit : null;
				if (rig.type[s.ordinal()] != null) main = rig.type[s.ordinal()];
			}
			rig.relax(main);
			rig.power = be.charging() ? .55f + .45f * MathHelper.sin(t * .15f) : 1;
			float k = GantryRenderer.suitScale(main);
			m.push();
			m.translate(0, .19f, .05f + (main == SuitType.MK_44 ? .12f : 0));
			m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
			m.scale(-k, -k, k);
			m.translate(0, -1.501f, 0);
			int bright = WorldRenderer.getLightmapCoordinates(be.getWorld(), be.getPos().up());
			rig.draw(m, b, bright, OverlayTexture.DEFAULT_UV, MeshRenderer.View.WORLD);
			Matrix4f body = rig.bone(m, SuitSlot.CHEST, "body");
			if (body != null) Fx.halo(b, body, 0, SuitRig.reactorY(main), SuitRig.reactorZ(main), .3f, main.thrusterColor, .5f * rig.power);
			m.pop();
		});
	}
}
