package dev.orbitwright.harness;

import dev.orbitwright.block.entity.StorageBlockEntity;
import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.registry.ModComponents;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.space.Voyage;
import dev.orbitwright.suit.*;
import net.minecraft.util.math.BlockPos;

/** Opens a world that version 1.1.0 has saved (worlds/upgrade in the cache folder). */
final class UpgradeTest extends Script {
	private static final BlockPos GANTRY = new BlockPos(0, -60, 6);

	@Override
	void play() {
		load("legacy");
		ticks(40);
		check("a world from 1.1.0 opens, the suit is still on", call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_3, pilot(SuitManager::energy) + " SE");
		check("the energy is what it was", pilot(p -> SuitManager.energy(p) >= 39_000 && SuitManager.energy(p) < 60_000), pilot(SuitManager::energy) + " of " + pilot(SuitManager::capacity));
		check("research is still there", pilot(p -> dev.orbitwright.research.ResearchState.get(p.server).isUnlocked(p.getUuid(), SuitType.MK_44)), "");
		check("the old suitcase still holds its suit", pilot(p -> p.getInventory().getStack(0).isOf(ModItems.SUITCASE) && p.getInventory().getStack(0).get(ModComponents.PACKED).size() == 6), "");
		check("the machines are still there", world(w -> w.getBlockEntity(new BlockPos(8, -60, 6)) instanceof StorageBlockEntity && w.getBlockEntity(GANTRY) instanceof GantryBlockEntity), "");
		shot("opened");
		pilot(p -> {
			SuitManager.setLoadout(p, SuitLoadout.EMPTY);
			return null;
		});
		cmd("tp @s 0.5 -60 4.2 0 0");
		ticks(20);
		pilot(p -> ((GantryBlockEntity) p.getWorld().getBlockEntity(GANTRY)).onButton(p, GantryBlockEntity.BUTTON_SUIT_UP));
		boolean began = until(100, () -> Deployment.of(me()) != null);
		ticks(60);
		shot("gantry");
		until(700, () -> !Deployments.busy(me()));
		check("the old gantry puts its MK 4 on, piece by piece", began && call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_4, began);
		pilot(p -> {
			SuitManager.setLoadout(p, SuitLoadout.EMPTY);
			return null;
		});
		cmd("tp @s 12.5 -60 0.5 0 -20");
		look(0, -20);
		run(() -> me().getInventory().selectedSlot = 0);
		ticks(20);
		use();
		began = until(40, () -> Deployment.of(me()) != null);
		ticks(70);
		shot("suitcase");
		until(500, () -> !Deployments.busy(me()));
		check("the old suitcase unfolds", began && call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_5, began);
		check("the Moon has been added to the old world", server(s -> s.getWorld(Voyage.MOON) != null && s.getWorld(Voyage.DEEP) != null), "");
		cmd("orbitwright suit @s mk_43");
		cmd("execute in orbitwright:moon run tp @s 0.5 100 0.5 0 10");
		check("and can be walked on", until(300, () -> mc.world.getRegistryKey() == Voyage.MOON && me().isOnGround()), call(() -> me().getPos()));
		ticks(20);
		shot("moon");
	}
}
