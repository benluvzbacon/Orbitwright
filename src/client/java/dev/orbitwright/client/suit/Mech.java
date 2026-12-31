package dev.orbitwright.client.suit;

import dev.orbitwright.suit.SuitManager;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/**
 * The Mammoth is a machine with a person in it. The pilot keeps their own size and sits behind its chest, eyes level with its
 * eyes; the machine stands around them with its feet on the ground.
 */
public final class Mech {
	/** size of the machine; a player is 1 */
	public static final float SIZE = SuitType.MK_44.frame.scale();
	/** how high above the ground the pilot's feet are, blocks */
	public static final float SEAT = 1.62f * (SIZE - 1);

	/** Size of the player as such, without what the machine around them adds to it. */
	public static float own(PlayerEntity p) {
		EntityAttributeInstance a = p.getAttributeInstance(EntityAttributes.GENERIC_SCALE);
		EntityAttributeModifier m = a == null ? null : a.getModifier(SuitManager.MOD);
		return m == null ? p.getScale() : Math.max(.06f, p.getScale() - (float) m.value());
	}

	/** Without its legs it hangs on the pilot instead of carrying them. */
	public static float seat(SuitAnim a) {
		return a.type(SuitSlot.LEFT_LEG) == SuitType.MK_44 && a.type(SuitSlot.RIGHT_LEG) == SuitType.MK_44 ? SEAT : 0;
	}

	/** The machine as seen from a pilot whose feet are {@code seat} blocks up in it. */
	public static Matrix4f around(float own) {
		return SuitRig.stand(0, 0, 0, 0, own).invert().mul(SuitRig.stand(0, -SEAT * own, 0, 0, SIZE * own));
	}

	/** Opens it for a person: doors at the front, helmet back. 0 closed, 1 open. */
	public static void open(SuitRig rig, float k) {
		rig.face = -1;
		rig.open[SuitSlot.CHEST.ordinal()] = rig.open[SuitSlot.LEFT_LEG.ordinal()] = rig.open[SuitSlot.RIGHT_LEG.ordinal()] = k;
		hinge(rig, k);
	}

	/** The helmet swings up over the neck and comes to rest behind it. */
	public static void hinge(SuitRig rig, float k) {
		if (k <= 0) return;
		float[] p = rig.part[SuitSlot.HELMET.ordinal()];
		p[1] -= 3.2f * MathHelper.sin(k * MathHelper.PI) + 1.5f * k;
		p[2] += 7.5f * k;
		p[3] -= 1.15f * k;
	}

	/** Hands on the controls, legs in the wells; the head turns with that of the machine. */
	public static void sit(PlayerEntityModel<?> m, float age) {
		m.body.pivotX = m.body.pivotY = m.body.pivotZ = m.body.pitch = m.body.yaw = m.body.roll = 0;
		m.head.pivotX = m.head.pivotY = m.head.pivotZ = 0;
		limb(m.leftArm, 5, 2, 0, -.52f + MathHelper.sin(age * .07f) * .02f, .05f, 0);
		limb(m.rightArm, -5, 2, 0, -.52f - MathHelper.sin(age * .07f) * .02f, -.05f, 0);
		limb(m.leftLeg, 1.9f, 12, 0, 0, 0, 0);
		limb(m.rightLeg, -1.9f, 12, 0, 0, 0, 0);
	}

	private static void limb(ModelPart p, float x, float y, float z, float pitch, float yaw, float roll) {
		p.pivotX = x;
		p.pivotY = y;
		p.pivotZ = z;
		p.pitch = pitch;
		p.yaw = yaw;
		p.roll = roll;
	}
}
