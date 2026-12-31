package dev.orbitwright.harness;

import dev.orbitwright.jim.SuitVault;
import dev.orbitwright.suit.SuitLoadout;

/** Opens worlds that version 1.5.0 has saved: whatever stood or hung somewhere is still there under its new name. */
final class OldWorldTest extends Script {
	@Override
	void play() {
		load("legacy");
		ticks(40);
		int bays = pilot(p -> SuitVault.get(p.server).of(p.getUuid()).size()), standing = pilot(p -> SuitVault.get(p.server).standing(p.getUuid()).size());
		check("a world from 1.5.0 opens with its suits", bays + standing + worn() > 0, bays + " in bays, " + standing + " standing, worn " + call(() -> SuitLoadout.of(me()).suit()));
		int missing = server(s -> {
			int n = 0;
			for (var w : s.getWorlds()) for (var e : w.iterateEntities()) if (e instanceof net.minecraft.entity.ItemEntity i && i.getStack().isEmpty()) n++;
			return n;
		});
		check("nothing turned into an empty item", missing == 0, missing);
		until(200, () -> mc.worldRenderer.isTerrainRenderComplete());
		shot("opened");
	}
}
