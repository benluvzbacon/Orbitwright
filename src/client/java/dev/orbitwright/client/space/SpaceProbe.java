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

	/** Angle of the Earth's disc from the pilot, and where the land straight below the pilot lies on the chart. */
	/** The pilot, seen from the middle of the Earth, in radii of the Earth and axes of the world. */
	public static org.joml.Vector3f earth() {
		return new org.joml.Vector3f(SpaceView.earth);
	}

	public static float earthSize() {
		return (float) Math.toDegrees(2 * Math.asin(1 / SpaceView.earth.length()));
	}

	public static Vector3f below() {
		return SpaceView.spin.transformDirection(new Vector3f(SpaceView.earth).normalize());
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
