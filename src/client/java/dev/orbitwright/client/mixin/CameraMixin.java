package dev.orbitwright.client.mixin;

import dev.orbitwright.client.cinema.Director;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets a suit-up move the camera, and lets heavy things shake it. */
@Mixin(Camera.class)
abstract class CameraMixin implements Director.Rig {
	@Shadow private boolean thirdPerson;
	@Shadow private Vec3d pos;
	@Shadow private float yaw;
	@Shadow private float pitch;
	@Shadow @org.spongepowered.asm.mixin.Final private org.joml.Quaternionf rotation;
	@Shadow @org.spongepowered.asm.mixin.Final private org.joml.Vector3f horizontalPlane;
	@Shadow @org.spongepowered.asm.mixin.Final private org.joml.Vector3f verticalPlane;
	@Shadow @org.spongepowered.asm.mixin.Final private org.joml.Vector3f diagonalPlane;

	@Shadow protected abstract void setRotation(float yaw, float pitch);

	@Shadow protected abstract void setPos(Vec3d pos);

	@Inject(method = "update", at = @At("TAIL"))
	private void orbitwright$direct(BlockView area, Entity focus, boolean third, boolean inverse, float delta, CallbackInfo ci) {
		Director.frame(this, focus, pos, yaw, pitch, thirdPerson, delta);
		dev.orbitwright.client.ship.ShipView.frame(this, focus, yaw, pitch, delta);
	}

	@Override
	public void orbitwright$place(Vec3d pos, float yaw, float pitch, boolean thirdPerson) {
		setRotation(yaw, pitch);
		setPos(pos);
		this.thirdPerson = thirdPerson;
	}

	@Override
	public void orbitwright$roll(float by) {
		if (Math.abs(by) < .01f) return;
		rotation.rotateZ(by * net.minecraft.util.math.MathHelper.RADIANS_PER_DEGREE);
		rotation.transform(horizontalPlane.set(0, 0, -1));
		rotation.transform(verticalPlane.set(0, 1, 0));
		rotation.transform(diagonalPlane.set(-1, 0, 0));
	}
}
