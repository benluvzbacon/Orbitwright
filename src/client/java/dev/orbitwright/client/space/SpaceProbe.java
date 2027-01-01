package dev.orbitwright.client.space;

import org.joml.Vector3f;

/** What the in-game tests may look at. */
public final class SpaceProbe {
	public static boolean charted() {
		return Planet.now != null && Planet.now.real;
	}

	public static boolean ready() {
		return SkyTextures.ready() && SpaceShaders.ready();
	}

	/** The modelled land of the Moon is there. */
	public static boolean land() {
		return LunarLand.ready();
	}

	/** The pilot, seen from the middle of the Earth, in halves of its edge and axes of the world. */
	public static org.joml.Vector3f earth() {
		return new org.joml.Vector3f(SpaceView.earth);
	}

	/** Angle the upper face fills for a pilot above its middle. */
	public static float earthSize() {
		return (float) Math.toDegrees(2 * Math.atan(1 / (SpaceView.earth.y - 1)));
	}

	/** Place on the upper face straight below the pilot, in halves of its edge. */
	public static Vector3f below() {
		return new Vector3f(SpaceView.earth.x, 1, SpaceView.earth.z);
	}

	public static float height() {
		return SpaceView.height;
	}

	public static float dark() {
		return SpaceView.dark;
	}

	public static Vector3f sun() {
		return new Vector3f(SpaceView.sun);
	}
}
