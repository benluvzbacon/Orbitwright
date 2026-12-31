package dev.orbitwright.client.jim;

import com.mojang.text2speech.Narrator;
import dev.orbitwright.Orbitwright;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.registry.ModSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.text.Text;

/** Lets JIM speak with the voice of the operating system, the same one the game's narrator uses. */
public final class JimVoice {
	/** What was said last, and how; for whoever wants to know (tests). */
	public static String spoken = "";
	public static boolean mute;
	private static boolean broken;

	public static void say(Text line) {
		MinecraftClient mc = MinecraftClient.getInstance();
		mc.getSoundManager().play(PositionedSoundInstance.master(ModSounds.JIM_CHIME, 1f, .35f));
		spoken = line.getString();
		if (!OwConfig.get().hud.jimVoice || mute) return;
		if (mc.options.getSoundVolume(net.minecraft.sound.SoundCategory.MASTER) <= 0) return;
		if (!broken) try {
			Narrator n = Narrator.getNarrator();
			if (n.active()) {
				n.say(spoken, true);
				return;
			}
		} catch (Throwable e) {                                                  // no speech engine on this computer
			broken = true;
			Orbitwright.LOGGER.info("JIM has no voice here: {}", e.toString());
		}
		mc.getSoundManager().play(PositionedSoundInstance.master(ModSounds.JIM_TALK, 1f, .5f));
	}
}
