package dev.orbitwright.client.mesh;

import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * A cuff that runs along a limb from the hand to the shoulder and winds the plates of its armour round it, or takes them off. The plates come out of the
 * turning rings, go round the limb once more and close. Heights are those of the rest pose in model units, 0 at the shoulder, 12 at the fingertips.
 */
public final class Coil {
	/** the rings do not get further up than this, or they would touch the head; the plates for the shoulder are pushed on from here */
	public static final float STOP = 4.6f;
	/** part of the run after which the lining is closed up to the shoulder */
	public static final float CLOSED = .80f;
	private static final float START = 16.5f, WAY = 22.5f, RUN = 4.5f, OUT = 4.4f, TURN = 3.5f, SKIN = .5f;

	/** how far the work has come */
	public float at = START;
	/** takes plates off instead */
	public boolean off;
	/** how much room there is around the upper end of the limb, 0..1: little when it is held in front of the body */
	public float room = 1;
	/** 1 for a left limb, -1 for a right one */
	public float side = 1;

	/** Height that is being worked on after {@code k} of the run. */
	public static float at(float k) {
		return START - WAY * k;
	}

	/** Where the rings are then. */
	public static float ring(float k) {
		return Math.max(STOP, at(Math.max(0, k)));
	}

	/** 0 inside the machine, 1 and more: closed around the limb. */
	float on(float y) {
		float u = (y - at + 1) / RUN;
		return off ? 1 - u : u;
	}

	/** The lining at this height: negative where there is none, above that how far away its edge is. */
	float lining(float y) {
		float u = y - at - SKIN;
		return off ? -u : u;
	}

	/** Moves a plate that is still on its way, {@code on} from 0 to 1. */
	void place(Mesh.Bone b, Mesh.Group g, float on, Matrix4f m, Matrix3f n) {
		float w = 1 - MathHelper.clamp(on, 0, 1), ring = Math.max(STOP, at), up = Math.max(0, ring - g.cy() - b.py), dx = g.cx() - b.ax, dz = g.cz() - b.az, len = MathHelper.sqrt(dx * dx + dz * dz);
		if (g.lid() != 0 || len < .3f) {                                          // lies flat on an end of the limb: past its side and over the edge, or straight on
			if (g.cy() < (b.top + b.bottom) / 2) m.translation(side * 7 * (float) Math.pow(w, .6), up * (float) Math.pow(w, 1.5), 0);
			else m.translation(0, 3.5f * w, 0);
			return;
		}
		float space = g.cy() + b.py > 9 ? 1 : room, turn = side * TURN * w * space, out = (.25f + .75f * space) * OUT * (float) Math.pow(w, .8) / len;
		m.translation(b.ax, 0, b.az).rotateY(turn).translate(dx * out - b.ax, up * w * w, dz * out - b.az);
		n.rotateY(turn);
	}
}
