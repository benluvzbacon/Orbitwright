package dev.orbitwright.client.control;

import dev.orbitwright.net.SuitActionPayload;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.suit.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

/** Turns key presses into suit actions and finds targets. */
public final class Controls {
	private static final KeyBinding[] HELD = {OwKeys.PULSAR_LEFT, OwKeys.PULSAR_RIGHT, OwKeys.COREBEAM, OwKeys.SPECIAL};
	private static final SuitAction[] HELD_ACTION = {SuitAction.PULSAR_LEFT, SuitAction.PULSAR_RIGHT, SuitAction.COREBEAM, SuitAction.SPECIAL};
	private static final boolean[] down = new boolean[HELD.length];
	private static boolean jumpDown, boosting;
	private static int tapTimer;
	private static Entity scanned;

	public static void send(SuitAction action, boolean pressed, int value) {
		if (ClientPlayNetworking.canSend(SuitActionPayload.ID)) ClientPlayNetworking.send(new SuitActionPayload(action, pressed, value));
	}

	/** The entity the targeting computer currently looks at (not necessarily locked). */
	@Nullable
	public static Entity scanned() {
		return scanned;
	}

	@Nullable
	public static Entity locked(ClientPlayerEntity player) {
		Integer id = player.getAttached(ModAttachments.TARGET);
		return id == null || id < 0 ? null : player.getWorld().getEntityById(id);
	}

	public static void tick(MinecraftClient mc) {
		ClientPlayerEntity p = mc.player;
		if (p == null) {
			reset();
			return;
		}
		SuitLoadout l = SuitLoadout.of(p);
		if (dev.orbitwright.entity.StarshipEntity.of(p) != null) {      // hands full: no shooting through the canopy
			for (int i = 0; i < HELD.length; i++) if (down[i]) {
				down[i] = false;
				send(HELD_ACTION[i], false, 0);
			}
			dev.orbitwright.client.ship.ShipFlight.keys(p);
			while (OwKeys.FACEPLATE.wasPressed()) if (!l.isEmpty()) send(SuitAction.FACEPLATE, true, 0);
			for (KeyBinding k : new KeyBinding[]{OwKeys.SUIT_BAY, OwKeys.STEP_OUT, OwKeys.RECALL, OwKeys.HOVER, OwKeys.TARGET}) while (k.wasPressed()) { }
			scanned = null;
			return;
		}
		boolean playing = mc.currentScreen == null && p.isAlive();
		for (int i = 0; i < HELD.length; i++) {
			boolean now = playing && HELD[i].isPressed();
			if (now != down[i]) {
				down[i] = now;
				if (!l.isEmpty()) send(HELD_ACTION[i], now, 0);
			}
		}
		while (OwKeys.SUIT_BAY.wasPressed()) send(SuitAction.OPEN_BAY, true, 0);
		while (OwKeys.STEP_OUT.wasPressed()) if (!l.isEmpty()) send(SuitAction.STEP_OUT, true, 0);
		while (OwKeys.RECALL.wasPressed()) send(SuitAction.RECALL, true, 0);
		while (OwKeys.FACEPLATE.wasPressed()) if (!l.isEmpty()) send(SuitAction.FACEPLATE, true, 0);
		while (OwKeys.HOVER.wasPressed()) if (!l.isEmpty()) send(SuitAction.HOVER, true, 0);
		while (OwKeys.FLIGHT.wasPressed()) if (l.canFly()) toggleFlight(p, !SuitFlag.FLYING.on(p) || SuitFlag.EMERGENCY.on(p));      // caught by the emergency thrusters: the pilot takes over
		while (OwKeys.TARGET.wasPressed()) if (!l.isEmpty()) {
			Entity lock = locked(p);
			if (scanned != null && scanned != lock) send(SuitAction.TARGET, true, scanned.getId());
			else send(SuitAction.TARGET, false, -1);
		}
		flight(mc, p, l, playing);
		if (p.age % 2 == 0) scanned = scan(p, l);
	}

	private static void flight(MinecraftClient mc, ClientPlayerEntity p, SuitLoadout l, boolean playing) {
		boolean jump = playing && mc.options.jumpKey.isPressed(), flying = SuitFlag.FLYING.on(p);
		if (tapTimer > 0) tapTimer--;
		if (jump && !jumpDown && l.canFly() && !flying && !p.hasVehicle()) {
			if (tapTimer > 0) {
				toggleFlight(p, true);
				tapTimer = 0;
			} else tapTimer = 8;
		}
		jumpDown = jump;
		if (flying && p.getAbilities().flying) {                    // creative flight listens to the same double tap
			p.getAbilities().flying = false;
			p.sendAbilitiesUpdate();
		}
		boolean boost = flying && playing && mc.options.sprintKey.isPressed() && p.input.movementForward > 0;
		if (boost != boosting) {
			boosting = boost;
			send(SuitAction.BOOST, boost, 0);
		}
	}

	private static void toggleFlight(ClientPlayerEntity p, boolean on) {
		if (on && p.getAbilities().flying) {
			p.getAbilities().flying = false;
			p.sendAbilitiesUpdate();
		}
		send(on ? SuitAction.FLIGHT_ON : SuitAction.FLIGHT_OFF, true, 0);
	}

	@Nullable
	private static Entity scan(ClientPlayerEntity p, SuitLoadout l) {
		SuitType h = l.type(SuitSlot.HELMET);
		if (h == null || !h.has(Ability.TARGETING) || !SuitManager.online(p)) return null;
		Vec3d eye = p.getEyePos(), look = p.getRotationVector();
		Entity best = null;
		double score = .965;
		for (Entity e : p.getWorld().getOtherEntities(p, p.getBoundingBox().expand(64), e -> e instanceof LivingEntity le && le.isAlive() && !e.isInvisible() && !(e instanceof dev.orbitwright.entity.WorkshopBotEntity) && !(e instanceof ArmorStandEntity) && !e.isSpectator())) {
			Vec3d d = e.getBoundingBox().getCenter().subtract(eye);
			double dist = d.length();
			if (dist > 64 || dist < .5) continue;
			double dot = d.dotProduct(look) / dist;
			if (dot > score && p.canSee(e)) {
				score = dot;
				best = e;
			}
		}
		return best;
	}

	private static void reset() {
		java.util.Arrays.fill(down, false);
		jumpDown = boosting = false;
		tapTimer = 0;
		scanned = null;
	}
}
