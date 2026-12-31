package dev.orbitwright.suit;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.text.Text;
import net.minecraft.util.StringIdentifiable;

/** The six independently worn components of a suit. */
public enum SuitSlot implements StringIdentifiable {
	HELMET("helmet", "head", EquipmentSlot.HEAD),
	CHEST("chestplate", "body", EquipmentSlot.CHEST),
	LEFT_ARM("left_arm", "left_arm", EquipmentSlot.CHEST),
	RIGHT_ARM("right_arm", "right_arm", EquipmentSlot.CHEST),
	LEFT_LEG("left_leg", "left_leg", EquipmentSlot.LEGS),
	RIGHT_LEG("right_leg", "right_leg", EquipmentSlot.FEET);

	public static final SuitSlot[] VALUES = values();
	public final String key;
	public final String bone;
	/** Vanilla armour that cannot be worn underneath this component. */
	public final EquipmentSlot vanilla;

	SuitSlot(String key, String bone, EquipmentSlot vanilla) {
		this.key = key;
		this.bone = bone;
		this.vanilla = vanilla;
	}

	public boolean isArm() {
		return this == LEFT_ARM || this == RIGHT_ARM;
	}

	public boolean isLeg() {
		return this == LEFT_LEG || this == RIGHT_LEG;
	}

	public Text title() {
		return Text.translatable("suit_slot.orbitwright." + key);
	}

	@Override
	public String asString() {
		return key;
	}
}
