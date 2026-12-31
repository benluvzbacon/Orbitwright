package dev.orbitwright.client.mixin;

import dev.orbitwright.client.quest.QuestScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.toast.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Messages wait until the quest book is closed: they would cover the page, and rewards cause a lot of them. */
@Mixin(ToastManager.class)
abstract class ToastManagerMixin {
	@Inject(method = "draw", at = @At("HEAD"), cancellable = true)
	private void orbitwright$wait(DrawContext context, CallbackInfo ci) {
		if (MinecraftClient.getInstance().currentScreen instanceof QuestScreen) ci.cancel();
	}
}
