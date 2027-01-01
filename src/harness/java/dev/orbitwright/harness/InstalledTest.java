package dev.orbitwright.harness;

import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.world.GameMode;

/** Loads the mod from the real .minecraft/mods folder instead of a copy, and does a short sanity run. */
final class InstalledTest extends Script {
	@Override
	void play() {
		var mod = FabricLoader.getInstance().getModContainer("orbitwright").orElseThrow();
		String from = mod.getOrigin().getPaths().getFirst().toString();
		check("game version", SharedConstants.getGameVersion().getName().equals("1.21.1"), SharedConstants.getGameVersion().getName() + ", loader " + FabricLoader.getInstance().getModContainer("fabricloader").orElseThrow().getMetadata().getVersion() + ", Java " + Runtime.version().feature());
		check("mod is loaded from the installed file", from.contains(".minecraft") && from.endsWith("StarkSolutions-1.21.1.jar"), ".minecraft/mods/" + mod.getOrigin().getPaths().getFirst().getFileName() + ", version " + mod.getMetadata().getVersion());
		create("installed", true, GameMode.CREATIVE);
		cmd("time set 6000");
		cmd("orbitwright suit @s mk_85");
		ticks(40);
		check("suit works in a new world", call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_85, "");
		shot("hud");
	}
}
