package dev.orbitwright.suit;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Server-side state of one pilot that does not need saving. */
final class SuitRuntime {
	final boolean[] held = new boolean[2];
	final int[] charge = {-1, -1};          // ticks the left/right pulsar has been charging, -1 = idle
	final int[] cooldown = new int[2];
	int corebeam = -1;                       // >= 0: ticks since the trigger was pulled
	int corebeamCooldown, specialCooldown, recallCooldown, emergencyCooldown;
	int emergencyTicks, dashTicks, supercharge, sinceUse = 100, idleDrain;
	float ice = -1, degrees = 15;            // -1: not looked up yet
	boolean wet;
	boolean special;                        // special key held (flamethrower, laser)
	boolean slamming;
	java.util.List<Integer> strands = java.util.List.of();   // whom they hold
	int strandTicks;
	float regen;                            // fractional recharge
	Vec3d lastPos;
	double speed;
	BlockPos laserPos;
	float laserProgress;
	int lastSyncedEnergy = -1;
	int warned = 100;
	boolean refresh = true;
	long flowed;                            // when nanites were heard last
}
