package dev.orbitwright.client.render;

import dev.orbitwright.client.mesh.Mesh;
import dev.orbitwright.client.mesh.MeshPose;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.client.suit.SuitRig;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Items that are drawn with their real 3D mesh. */
public final class ItemRenderers {
	private static final Map<Object, float[]> BOUNDS = new HashMap<>();

	public static void init() {
		for (SuitType t : SuitType.values()) for (SuitSlot s : SuitSlot.VALUES) BuiltinItemRendererRegistry.INSTANCE.register(ModItems.piece(t, s), ItemRenderers::piece);
		machine(ModItems.GANTRY, "gantry");
		machine(ModItems.GENERATOR, "flux_core_generator");
		machine(ModItems.STORAGE, "energy_storage");
		machine(ModItems.FABRICATOR, "component_fabricator");
		machine(ModItems.ASSEMBLY_TABLE, "assembly_table");
		machine(ModItems.FORGE_ANVIL, "forge_anvil");
		machine(ModItems.FORGING_HAMMER, "forging_hammer");
		machine(ModItems.COMPUTER, "research_computer");
		machine(ModItems.HOLO_DISPLAY, "holo_display");
		machine(ModItems.CHARGING_STATION, "charging_station");
		machine(ModItems.ARMOR_BAY, "armor_bay");
		machine(ModItems.ROBOT_DOCK, "robot_dock");
		machine(ModItems.WORKSHOP_BOT, "workshop_bot");
		machine(ModItems.STARSHIP, "starship");
		machine(ModItems.SUITCASE, "mk_5_case");
		for (String n : new String[]{"multiverse_monitor", "dimensional_scanner", "spatial_anchor", "omega_forge", "reality_stabilizer", "earthbreaker"}) machine(net.minecraft.registry.Registries.ITEM.get(dev.orbitwright.Orbitwright.id(n)), n);
	}

	/** Meshes may change on a resource reload. */
	public static void clear() {
		BOUNDS.clear();
	}

	private static void machine(Item item, String mesh) {
		BuiltinItemRendererRegistry.INSTANCE.register(item, (stack, mode, matrices, buffers, light, overlay) -> {
			Mesh m = Meshes.get(mesh);
			if (m == null) return;
			float[] b = BOUNDS.computeIfAbsent(mesh, k -> m.bounds(n -> true));
			boolean cube = b[3] - b[0] < 20 && b[4] - b[1] < 18;
			float s = mesh.equals("mk_5_case") ? mode == ModelTransformationMode.GUI ? 1.55f : 1 : cube ? 1 : 16 / Math.max(b[4] - b[1], Math.max(b[3] - b[0], b[5] - b[2])) * (mode == ModelTransformationMode.GUI ? mesh.equals("starship") ? 2.05f : 1.42f : 1.25f);
			matrices.push();
			matrices.translate(.5f, .5f, .5f);
			matrices.scale(s, s, s);
			matrices.translate(cube ? 0 : -(b[0] + b[3]) / 32, cube ? -.5f : -(b[1] + b[4]) / 32, cube ? 0 : -(b[2] + b[5]) / 32);
			if (mesh.equals("mk_5_case") && mode == ModelTransformationMode.GUI) matrices.translate(0, .16f, 0);
			MeshPose p = m.pose();
			if (mesh.equals("workshop_bot")) BotRenderer.folded(p);
			if (mesh.equals("gantry")) p.offset("ring", 0, 5.8f, 0).tint("status", 0x3FB8FF);
			MeshRenderer.draw(m, p, matrices, buffers, light, overlay, view(mode), 1);
			matrices.pop();
		});
	}

	static MeshRenderer.View view(ModelTransformationMode mode) {
		return mode == ModelTransformationMode.GUI ? MeshRenderer.View.GUI : MeshRenderer.View.WORLD;
	}

	private static void piece(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay) {
		if (!(stack.getItem() instanceof SuitPieceItem item)) return;
		matrices.push();
		matrices.translate(.5f, .5f, .5f);
		drawPiece(item, SuitPieceItem.isBroken(stack) ? .05f : 1, mode == ModelTransformationMode.GUI ? .94f : 1, matrices, buffers, light, overlay, view(mode));
		matrices.pop();
	}

	/** One component centred on the origin, front towards +z, at most {@code size} blocks large. */
	public static void drawPiece(SuitPieceItem item, float glow, float size, MatrixStack matrices, VertexConsumerProvider buffers, int light, int overlay, MeshRenderer.View view) {
		Mesh m = Meshes.get(item.suit);
		if (m == null) return;
		Set<String> bones = Set.copyOf(List.of(SuitRig.bones(item.slot)));
		float[] b = BOUNDS.computeIfAbsent(item, k -> m.bounds(bones::contains));
		float s = 16 * size / Math.max(b[4] - b[1], Math.max(b[3] - b[0], b[5] - b[2]));
		matrices.push();
		matrices.scale(s, s, s);
		matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(180));
		matrices.translate(-(b[0] + b[3]) / 32, -(b[1] + b[4]) / 32, -(b[2] + b[5]) / 32);
		MeshPose p = m.pose().only(SuitRig.bones(item.slot));
		MeshRenderer.draw(m, p, matrices, buffers, light, overlay, view, glow);
		matrices.pop();
	}
}
