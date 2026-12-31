package dev.orbitwright.client.hud;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Remembers the camera of the last frame, so the HUD can point at things in the world. */
public final class Projection {
	private static final Matrix4f MATRIX = new Matrix4f();
	private static Vec3d camera = Vec3d.ZERO;

	public static void init() {
		WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
			MATRIX.set(ctx.projectionMatrix()).mul(ctx.positionMatrix());
			camera = ctx.camera().getPos();
		});
	}

	/** Scaled screen coordinates, or null when the point is behind the camera. */
	@Nullable
	public static float[] screen(Vec3d p) {
		Vec3d d = p.subtract(camera);
		Vector4f v = MATRIX.transform(new Vector4f((float) d.x, (float) d.y, (float) d.z, 1));
		if (v.w <= .05f) return null;
		MinecraftClient mc = MinecraftClient.getInstance();
		return new float[]{(v.x / v.w * .5f + .5f) * mc.getWindow().getScaledWidth(), (.5f - v.y / v.w * .5f) * mc.getWindow().getScaledHeight()};
	}
}
