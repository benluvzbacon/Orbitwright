package dev.orbitwright.harness.mixin;

import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What the game tells the player above the slots also goes into the log of a test. */
@Mixin(InGameHud.class)
abstract class OverlayMixin {
	@Inject(method = "setOverlayMessage", at = @At("HEAD"))
	private void harness$note(Text message, boolean tinted, CallbackInfo ci) {
		if (!message.getString().isEmpty()) System.out.println("[harness] told: " + message.getString());
	}
}
