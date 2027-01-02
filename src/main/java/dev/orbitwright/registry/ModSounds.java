package dev.orbitwright.registry;

import dev.orbitwright.Orbitwright;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class ModSounds {
	public static final SoundEvent PULSAR_CHARGE = register("pulsar_charge");
	public static final SoundEvent PULSAR_FIRE = register("pulsar_fire");
	public static final SoundEvent PULSAR_IMPACT = register("pulsar_impact");
	public static final SoundEvent THRUSTER_START = register("thruster_start");
	public static final SoundEvent THRUSTER_LOOP = register("thruster_loop");
	public static final SoundEvent THRUSTER_AIR = register("thruster_air");
	public static final SoundEvent THRUSTER_STOP = register("thruster_stop");
	public static final SoundEvent SONIC_BOOM = register("sonic_boom");
	public static final SoundEvent COREBEAM_CHARGE = register("corebeam_charge");
	public static final SoundEvent COREBEAM_LOOP = register("corebeam_loop");
	public static final SoundEvent LASER_LOOP = register("laser_loop");
	public static final SoundEvent FLAME_LOOP = register("flame_loop");
	public static final SoundEvent MISSILE_LAUNCH = register("missile_launch");
	public static final SoundEvent FACEPLATE = register("faceplate");
	public static final SoundEvent EQUIP = register("equip");
	/** nanotech: over the whole body, back into the housing, a single weapon, out of the nozzles of a gantry */
	public static final SoundEvent NANO_FLOW = register("nano_flow");
	public static final SoundEvent NANO_RETRACT = register("nano_retract");
	public static final SoundEvent NANO_FORM = register("nano_form");
	public static final SoundEvent NANO_SPRAY = register("nano_spray");
	/** liquid metal: over the whole body, back to the chest, the hood opens and closes, something has torn it open, strands shoot out and seize somebody */
	public static final SoundEvent LIQUID_FLOW = register("liquid_flow");
	public static final SoundEvent LIQUID_RETRACT = register("liquid_retract");
	public static final SoundEvent LIQUID_OPEN = register("liquid_open");
	public static final SoundEvent LIQUID_CLOSE = register("liquid_close");
	public static final SoundEvent LIQUID_HIT = register("liquid_hit");
	public static final SoundEvent STRANDS = register("strands");
	public static final SoundEvent STRANDS_GRAB = register("strands_grab");
	public static final SoundEvent RECALL = register("recall");
	public static final SoundEvent POWER_UP = register("power_up");
	public static final SoundEvent POWER_DOWN = register("power_down");
	public static final SoundEvent ALARM = register("alarm");
	public static final SoundEvent LOCK_ON = register("lock_on");
	public static final SoundEvent HEAVY_STEP = register("heavy_step");
	public static final SoundEvent SLAM = register("slam");
	public static final SoundEvent SHIELD = register("shield");
	public static final SoundEvent GANTRY_SERVO = register("gantry_servo");
	public static final SoundEvent GANTRY_WELD = register("gantry_weld");
	public static final SoundEvent GANTRY_STAGE = register("gantry_stage");
	public static final SoundEvent GANTRY_COMPLETE = register("gantry_complete");
	public static final SoundEvent REACTOR_HUM = register("reactor_hum");
	public static final SoundEvent UI_CLICK = register("ui_click");
	public static final SoundEvent HUD_BOOT = register("hud_boot");

	// machines that put suits on, deliveries from orbit, space
	public static final SoundEvent FORGE_LOAD = register("forge_load");
	public static final SoundEvent FORGE_BELLOWS = register("forge_bellows");
	public static final SoundEvent FORGE_STRIKE = register("forge_strike");
	public static final SoundEvent FORGE_RING = register("forge_ring");
	public static final SoundEvent FORGE_DULL = register("forge_dull");
	public static final SoundEvent FORGE_QUENCH = register("forge_quench");
	public static final SoundEvent FORGE_TRIUMPH = register("forge_triumph");
	public static final SoundEvent RIG_HYDRAULIC = register("rig_hydraulic");
	public static final SoundEvent RIG_RATCHET = register("rig_ratchet");
	public static final SoundEvent RIG_CLAMP = register("rig_clamp");
	public static final SoundEvent RIG_HAMMER = register("rig_hammer");
	public static final SoundEvent RIG_WRENCH = register("rig_wrench");
	public static final SoundEvent RIG_STEAM = register("rig_steam");
	public static final SoundEvent RIG_DRILL = register("rig_drill");
	public static final SoundEvent RIG_LATCH = register("rig_latch");
	public static final SoundEvent RIG_WHIR = register("rig_whir");
	public static final SoundEvent RIG_UNFOLD = register("rig_unfold");
	public static final SoundEvent ARM_SWING = register("arm_swing");
	public static final SoundEvent ARM_REACH = register("arm_reach");
	public static final SoundEvent RING_SPIN = register("ring_spin");
	public static final SoundEvent BOLT_GUN = register("bolt_gun");
	public static final SoundEvent PLATE_SHUT = register("plate_shut");
	public static final SoundEvent FRAME_DOCK = register("frame_dock");
	public static final SoundEvent FLOOR_OPEN = register("floor_open");
	public static final SoundEvent SUIT_BOOT_OLD = register("suit_boot_old");
	public static final SoundEvent SUIT_BOOT = register("suit_boot");
	public static final SoundEvent CASE_LATCH = register("case_latch");
	public static final SoundEvent CASE_SET = register("case_set");
	public static final SoundEvent ORBITAL_REQUEST = register("orbital_request");
	public static final SoundEvent ORBITAL_TRACK = register("orbital_track");
	public static final SoundEvent ORBITAL_ENTRY = register("orbital_entry");
	public static final SoundEvent RETRO_BURN = register("retro_burn");
	public static final SoundEvent POD_IMPACT = register("pod_impact");
	public static final SoundEvent POD_OPEN = register("pod_open");
	public static final SoundEvent POD_LAUNCH = register("pod_launch");
	public static final SoundEvent JIM_CHIME = register("jim_chime");
	public static final SoundEvent JIM_TALK = register("jim_talk");
	public static final SoundEvent TRANS_LUNAR = register("trans_lunar");
	public static final SoundEvent COSMOS_DRONE = register("cosmos_drone");
	public static final SoundEvent MOON_STEP = register("moon_step");

	public static final SoundEvent SHIP_ENGINE = register("ship_engine");
	public static final SoundEvent SHIP_IGNITE = register("ship_ignite");
	public static final SoundEvent SHIP_BOOST = register("ship_boost");
	public static final SoundEvent SHIP_WARP = register("ship_warp");
	public static final SoundEvent SHIP_HATCH = register("ship_hatch");
	public static final SoundEvent SHIP_LAND = register("ship_land");
	public static final SoundEvent SHIP_CANNON = register("ship_cannon");
	public static final SoundEvent QUEST_DONE = register("quest_done");
	public static final SoundEvent QUEST_CLAIM = register("quest_claim");

	// other Earths, storms and the machines against them
	public static final SoundEvent RIFT_OPEN = register("rift_open");
	public static final SoundEvent RIFT_CLOSE = register("rift_close");
	public static final SoundEvent RIFT_HUM = register("rift_hum");
	public static final SoundEvent RIFT_HIT = register("rift_hit");
	public static final SoundEvent GATE_CROSS = register("gate_cross");
	public static final SoundEvent INCURSION_BEGIN = register("incursion_begin");
	public static final SoundEvent INCURSION_DRONE = register("incursion_drone");
	public static final SoundEvent INCURSION_PHASE = register("incursion_phase");
	public static final SoundEvent INCURSION_WHISPER = register("incursion_whisper");
	public static final SoundEvent INCURSION_CRACK = register("incursion_crack");
	public static final SoundEvent INCURSION_TREMOR = register("incursion_tremor");
	public static final SoundEvent INCURSION_HELD = register("incursion_held");
	public static final SoundEvent INCURSION_COLLAPSE = register("incursion_collapse");
	public static final SoundEvent EARTH_SHATTER = register("earth_shatter");
	public static final SoundEvent THUNDER_NEAR = register("thunder_near");
	public static final SoundEvent THUNDER_FAR = register("thunder_far");
	public static final SoundEvent STORM_WIND = register("storm_wind");
	public static final SoundEvent TORNADO_ROAR = register("tornado_roar");
	public static final SoundEvent ICE_GROW = register("ice_grow");
	public static final SoundEvent ICE_BREAK = register("ice_break");
	public static final SoundEvent ICE_DRIP = register("ice_drip");
	public static final SoundEvent FORGE_RUN = register("forge_run");
	public static final SoundEvent FORGE_ARM = register("forge_arm");
	public static final SoundEvent FORGE_STAGE = register("forge_stage");
	public static final SoundEvent FORGE_DONE = register("forge_done");
	public static final SoundEvent SCAN_PING = register("scan_ping");
	public static final SoundEvent ANCHOR_HUM = register("anchor_hum");
	public static final SoundEvent STABILIZER_RUN = register("stabilizer_run");
	public static final SoundEvent STABILIZER_FAIL = register("stabilizer_fail");
	public static final SoundEvent BREAKER_CHARGE = register("breaker_charge");
	public static final SoundEvent BREAKER_FIRE = register("breaker_fire");

	/** worn armour; the workshop robot and its dock; the gate in the sky; the end of a world and the beginning of the next */
	public static final SoundEvent SUIT_SCRATCH = register("suit_scratch");
	public static final SoundEvent NANO_SHED = register("nano_shed");
	public static final SoundEvent BOT_MOVE = register("bot_move");
	public static final SoundEvent BOT_CHIRP = register("bot_chirp");
	public static final SoundEvent BOT_PROUD = register("bot_proud");
	public static final SoundEvent BOT_SAD = register("bot_sad");
	public static final SoundEvent BOT_WELD = register("bot_weld");
	public static final SoundEvent BOT_SPRAY = register("bot_spray");
	public static final SoundEvent DOCK_PLUG = register("dock_plug");
	public static final SoundEvent PORTAL_OPEN = register("portal_open");
	public static final SoundEvent PORTAL_CLOSE = register("portal_close");
	public static final SoundEvent PORTAL_HUM = register("portal_hum");
	public static final SoundEvent PORTAL_PULSE = register("portal_pulse");
	public static final SoundEvent GROUND_LIFT = register("ground_lift");
	public static final SoundEvent WORLD_BREAK = register("world_break");
	public static final SoundEvent NEW_EARTH = register("new_earth");

	private static SoundEvent register(String name) {
		Identifier id = Orbitwright.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	public static void init() { }
}
