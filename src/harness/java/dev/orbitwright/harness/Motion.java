package dev.orbitwright.harness;

import dev.orbitwright.client.suit.SuitAnim;
import net.minecraft.client.render.entity.model.PlayerEntityModel;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Writes down how every joint stands in every picture, so that jerks can be found with numbers. */
public final class Motion {
	private static final List<float[]> ROWS = new ArrayList<>();
	private static final List<String> MARKS = new ArrayList<>();
	private static volatile boolean on;
	private static long start;

	static void start() {
		ROWS.clear();
		MARKS.clear();
		start = System.nanoTime();
		on = true;
	}

	static void mark(String name) {
		MARKS.add(name + "," + (System.nanoTime() - start) / 1e9);
	}

	public static void picture(SuitAnim a, PlayerEntityModel<?> m, int age, float delta) {
		if (!on) return;
		float f = a.fly.get(delta);
		ROWS.add(new float[]{(float) ((System.nanoTime() - start) / 1e9), age + delta,
				m.head.pitch, m.head.yaw, m.body.pitch, m.rightArm.pitch, m.rightArm.yaw, m.rightArm.roll, m.leftArm.pitch, m.leftArm.yaw, m.leftArm.roll, m.rightLeg.pitch, m.rightLeg.roll, m.leftLeg.pitch, m.leftLeg.roll,
				a.rig.elbow[0], a.rig.elbow[1], a.rig.knee[0], a.rig.knee[1], a.rig.ankle[0], a.rig.ankle[1], a.rig.flaps, a.rig.calves, a.rig.faceplate,
				(float) Math.toRadians(a.tilt.get(delta) * f), (float) Math.toRadians((a.side.get(delta) + a.steer.get(delta)) * f)});
	}

	static void write(Path to) throws IOException {
		on = false;
		StringBuilder b = new StringBuilder("time,age,head.pitch,head.yaw,body.pitch,arm_r.pitch,arm_r.yaw,arm_r.roll,arm_l.pitch,arm_l.yaw,arm_l.roll,leg_r.pitch,leg_r.roll,leg_l.pitch,leg_l.roll,elbow_r,elbow_l,knee_r,knee_l,ankle_r,ankle_l,flaps,calves,faceplate,lean,bank\n");
		for (float[] r : ROWS) {
			for (int i = 0; i < r.length; i++) b.append(i == 0 ? "" : ",").append(String.format(Locale.ROOT, "%.5f", r[i]));
			b.append('\n');
		}
		Files.writeString(to, b);
		Files.writeString(Path.of(to.toString().replace(".csv", "_marks.csv")), String.join("\n", MARKS));
	}

	private Motion() { }
}
