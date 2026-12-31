package dev.orbitwright.harness.mixin;

import dev.orbitwright.client.fx.Mixer;
import dev.orbitwright.client.gfx.Frame;
import dev.orbitwright.client.horizon.Grid;
import dev.orbitwright.client.hud.OwHud;
import dev.orbitwright.client.mesh.MeshRenderer;
import dev.orbitwright.client.quest.QuestScreen;
import dev.orbitwright.client.screen.JimScreen;
import dev.orbitwright.client.screen.OrbitalScreen;
import dev.orbitwright.client.screen.OwScreen;
import dev.orbitwright.client.space.Passage;
import dev.orbitwright.client.space.Planet;
import dev.orbitwright.client.space.SpaceRenderer;
import dev.orbitwright.client.space.SpaceView;
import dev.orbitwright.harness.Film;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** What moves by the clock of the computer moves by the clock of the film. */
@Mixin(targets = "dev.orbitwright.client.quest.HowTo", value = {Mixer.class, Frame.class, Grid.class, OwHud.class, MeshRenderer.class, QuestScreen.class, JimScreen.class, OrbitalScreen.class, OwScreen.class, Passage.class, Planet.class, SpaceRenderer.class, SpaceView.class}, remap = false)
abstract class FilmClockMixin {
	@Redirect(method = "*", at = @At(value = "INVOKE", target = "Ljava/lang/System;nanoTime()J", remap = false), require = 0, remap = false)
	private static long harness$nano() {
		return Film.nano();
	}

	@Redirect(method = "*", at = @At(value = "INVOKE", target = "Ljava/lang/System;currentTimeMillis()J", remap = false), require = 0, remap = false)
	private static long harness$millis() {
		return Film.millis();
	}
}
