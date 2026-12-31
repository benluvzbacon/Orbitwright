package dev.orbitwright.client.mesh;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/** An armour that is being put together plate by plate: tells where each of them is at the moment. */
public interface Plates {
	Matrix4f SEATED = new Matrix4f();

	/** From its seat to where it is now, in the space of the whole model; {@link #SEATED} if it is there, null if it does not exist yet. */
	@Nullable Matrix4f at(Mesh.Bone bone, int group);

	/** 0 cold .. 1 white hot. */
	float heat(Mesh.Bone bone, int group);

	/** How bright the projection of this plate is, 0: the plate itself is already there. */
	float ghost(Mesh.Bone bone, int group);

	/** Like {@link #at} for the projection. */
	Matrix4f drift(Mesh.Bone bone, int group);
}
