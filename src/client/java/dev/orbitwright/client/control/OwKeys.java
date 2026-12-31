package dev.orbitwright.client.control;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import org.lwjgl.glfw.GLFW;

public final class OwKeys {
	public static final KeyBinding PULSAR_RIGHT = key("pulsar_right", GLFW.GLFW_KEY_R);
	public static final KeyBinding PULSAR_LEFT = key("pulsar_left", GLFW.GLFW_KEY_V);
	public static final KeyBinding COREBEAM = key("corebeam", GLFW.GLFW_KEY_B);
	public static final KeyBinding SPECIAL = key("special", GLFW.GLFW_KEY_Y);
	public static final KeyBinding FLIGHT = key("flight", GLFW.GLFW_KEY_Z);
	public static final KeyBinding HOVER = key("hover", GLFW.GLFW_KEY_H);
	public static final KeyBinding TARGET = key("target", GLFW.GLFW_KEY_G);
	public static final KeyBinding FACEPLATE = key("faceplate", GLFW.GLFW_KEY_N);
	public static final KeyBinding RECALL = key("recall", GLFW.GLFW_KEY_J);
	public static final KeyBinding SUIT_BAY = key("suit_bay", GLFW.GLFW_KEY_K);

	public static final KeyBinding STEP_OUT = key("step_out", GLFW.GLFW_KEY_U);

	public static final KeyBinding QUESTS = key("quests", GLFW.GLFW_KEY_O);

	private static KeyBinding key(String name, int code) {
		return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.orbitwright." + name, code, "key.category.orbitwright"));
	}

	public static void init() { }
}
