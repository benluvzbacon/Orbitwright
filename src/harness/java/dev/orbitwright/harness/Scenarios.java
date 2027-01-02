package dev.orbitwright.harness;

import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.client.mesh.Meshes;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.world.GameMode;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

final class Scenarios {
	static Map<String, Supplier<Script>> all() {
		Map<String, Supplier<Script>> m = new LinkedHashMap<>();
		m.put("machines", Machines::new);
		m.put("suits_a", () -> new Suits(0, 5));
		m.put("suits_b", () -> new Suits(5, 11));
		for (int i = 0; i < 6; i++) {
			int n = i * 2;
			m.put("fit_" + (char) ('a' + i), () -> new FitTest(n, Math.min(n + 2, SuitType.values().length)));
		}
		String[] space = {"space_climb", "space_climb32", "space_flight", "space_rules", "space_looks", "space_return", "space_still", "space_cube"};
		for (int i = 0; i < space.length; i++) {
			int n = i;
			m.put(space[i], () -> new SpaceTest(n));
		}
		String[] land = {"land_speed", "land_view", "land_far", "land_moon", "land_fps"};
		for (int i = 0; i < land.length; i++) {
			int n = i;
			m.put(land[i], () -> new HorizonTest(n));
		}
		String[] light = {"light_day", "light_night", "light_water", "light_levels", "light_speed", "light_else", "light_worlds", "light_why"};
		for (int i = 0; i < light.length; i++) {
			int n = i;
			m.put(light[i], () -> new LightTest(n));
		}
		String[] moon = {"moon_way", "moon_ground", "moon_places", "moon_trip", "moon_home", "moon_rules", "moon_moves", "moon_land", "moon_reentry", "moon_jump_a", "moon_jump_b", "moon_jump_c", "moon_jump_d"};
		for (int i = 0; i < moon.length; i++) {
			int n = i;
			m.put(moon[i], () -> new MoonTest(n));
		}
		String[] quest = {"quest_start", "quest_pages", "quest_facts", "quest_jim", "quest_far", "quest_earths"};
		for (int i = 0; i < quest.length; i++) {
			int n = i;
			m.put(quest[i], () -> new QuestTest(n));
		}
		SuitType[] dress = {SuitType.MK_1, SuitType.MK_2, SuitType.MK_3, SuitType.MK_4};
		for (SuitType t : dress) {
			m.put("dress_" + t.key, () -> new DressTest(t, false));
			m.put("inside_" + t.key, () -> new DressTest(t, true));
		}
		String[] heavy = {"heavy_fall", "heavy_rules", "heavy_wild", "heavy_board", "heavy_reload", "heavy_back"};
		for (int i = 0; i < 6; i++) {
			int n = i;
			m.put(heavy[i], () -> new HeavyTest(n));
		}
		String[] cases = {"case_ground", "case_inside", "case_rules"};
		for (int i = 0; i < 3; i++) {
			int n = i;
			m.put(cases[i], () -> new CaseTest(n));
		}
		String[] jim = {"armory", "jim_canopy", "jim_parts", "jim_rules", "jim_inside", "jim_back"};
		for (int i = 0; i < jim.length; i++) {
			int n = i;
			m.put(jim[i], () -> new JimTest(n));
		}
		String[] ship = {"ship_ground", "ship_flight", "ship_moon", "ship_home", "ship_rules", "ship_far", "ship_wide", "ship_guns", "ship_stall"};
		for (int i = 0; i < ship.length; i++) {
			int n = i;
			m.put(ship[i], () -> new ShipTest(n));
		}
		m.put("earth_still", EarthTest::new);
		m.put("film_scout", FilmTest.Scout::new);
		for (String f : new String[]{"dawn", "book", "cave", "hall", "dress"}) m.put("film_" + f, () -> new FilmActOne(f));
		for (String f : new String[]{"flight", "fight", "suits", "bays", "jim", "heavy", "nano"}) m.put("film_" + f, () -> new FilmActTwo(f));
		for (String f : new String[]{"rise", "ship", "guns", "orbit", "moon", "thumb"}) m.put("film_" + f, () -> new FilmActThree(f));
		for (String f : new String[]{"scars", "robot", "cube", "earths", "omen", "cover", "lift", "flee", "end"}) m.put("film_" + f, () -> new FilmActFour(f));
		for (SuitType t : new SuitType[]{SuitType.MK_1, SuitType.MK_2, SuitType.MK_3, SuitType.MK_4}) m.put("reel_" + t.key, () -> new ReelTest(t, 7, false));
		m.put("eyes_mk_3", () -> new ReelTest(SuitType.MK_3, 10, true));
		m.put("clip_gantry", () -> new ClipTest(Deployment.Kind.GANTRY, SuitType.MK_1, SuitType.MK_2, SuitType.MK_3));
		m.put("clip_sleek", () -> new ClipTest(Deployment.Kind.GANTRY, SuitType.MK_4, SuitType.MK_42, SuitType.MK_43));
		m.put("clip_case", () -> new ClipTest(Deployment.Kind.CASE, SuitType.MK_5));
		m.put("clip_canopy", () -> new ClipTest(Deployment.Kind.CANOPY, SuitType.MK_3, SuitType.MK_42));
		m.put("clip_parts", () -> new ClipTest(Deployment.Kind.PREHENSILE, SuitType.MK_3, SuitType.MK_42));
		m.put("clip_liquid_in", () -> new ClipTest(Deployment.Kind.STEP_IN, SuitType.MK_100));
		m.put("clip_liquid_call", () -> new ClipTest(Deployment.Kind.CANOPY, SuitType.MK_100));
		m.put("clip_step_in", () -> new ClipTest(Deployment.Kind.STEP_IN, SuitType.MK_3, SuitType.MK_42));
		m.put("clip_step_out", () -> new ClipTest(Deployment.Kind.STEP_OUT, SuitType.MK_3, SuitType.MK_42));
		String[] stand = {"stand_out", "stand_looks", "stand_rules", "stand_heavy", "stand_jim"};
		for (int i = 0; i < stand.length; i++) {
			int n = i;
			m.put(stand[i], () -> new StandTest(n));
		}
		m.put("sounds", SoundTest::new);
		String[] nano = {"nano_day", "nano_night", "nano_plain"};
		for (int i = 0; i < nano.length; i++) {
			int n = i;
			m.put(nano[i], () -> new NanoTest(n));
		}
		m.put("build_mk_3", () -> new BuildTest(SuitType.MK_3, true));
		m.put("build_mk_44", () -> new BuildTest(SuitType.MK_44, false));
		m.put("build_mk_50", () -> new BuildTest(SuitType.MK_50, false));
		m.put("build_mk_100", () -> new BuildTest(SuitType.MK_100, false));
		m.put("forge_steps", () -> new ForgeTest(false));
		m.put("forge_all", () -> new ForgeTest(true));
		m.put("gantry", () -> new GantryTest(false));
		m.put("gantry2", () -> new GantryTest(true));
		m.put("flight", () -> new FlightTest(0));
		m.put("limits", () -> new FlightTest(1));
		m.put("speeds", () -> new FlightTest(2));
		m.put("weapons", () -> new WeaponsTest(0));
		m.put("specials_a", () -> new WeaponsTest(1));
		m.put("specials_b", () -> new WeaponsTest(2));
		m.put("extras", () -> new WeaponsTest(3));
		m.put("screens", () -> new ScreensTest(false));
		m.put("bay", () -> new ScreensTest(true));
		m.put("recipes", RecipesTest::new);
		m.put("life", LifeTest::new);
		m.put("fleet", FleetTest::new);
		m.put("installed", InstalledTest::new);
		m.put("upgrade", UpgradeTest::new);
		m.put("legacy_save", () -> new LegacyTest(true));
		m.put("halfway_save", () -> new HalfwayTest(true));
		m.put("upgrade13", () -> new HalfwayTest(false));
		m.put("upgrade12", () -> new LegacyTest(false));
		for (int i = 0; i < 4; i++) {
			int n = i;
			m.put("leave_" + (char) ('a' + i), () -> new LeaveTest(n));
		}
		for (String f : new String[]{"look", "forge", "show", "stab", "breaker", "gate"}) m.put("mach_" + f, () -> new MachineTest(f));
		for (String f : new String[]{"clock", "cmds", "course", "full"}) m.put("rule_" + f, () -> new IncursionRules(f));
		m.put("sync_host", () -> new IncursionRules("host"));
		m.put("sync_guest", () -> new IncursionRules("guest"));
		for (String f : new String[]{"night", "presets"}) m.put("lamp_" + f, () -> new LampTest(f));
		for (String f : new String[]{"look", "rules"}) m.put("ice_" + f, () -> new IceTest(f));
		for (String f : new String[]{"look", "rules", "jim"}) m.put("bot_" + f, () -> new BotTest(f));
		for (String f : new String[]{"look", "flow", "wear", "strands", "stand", "speed", "rules"}) m.put("liquid_" + f, () -> new LiquidTest(f));
		for (String f : new String[]{"mk_3", "mk_85", "mk_44", "mk_100"}) m.put("motion_" + f, () -> new MotionTest(f));
		for (String f : new String[]{"look", "nano", "rules"}) m.put("wear_" + f, () -> new WearTest(f));
		for (String f : new String[]{"look", "tornado", "rules", "plain", "fps"}) m.put("sky_" + f, () -> new WeatherTest(f));
		for (String f : new String[]{"phases", "lift", "through", "ends", "cinder", "viridia", "rime", "prisma"}) m.put("inc_" + f, () -> new IncursionLook(f));
		for (String f : new String[]{"view", "new", "life", "ship", "ground", "twice", "moon"}) m.put("esc_" + f, () -> new EscapeTest(f));
		m.put("rules", () -> new RulesTest(false));
		m.put("quirks", () -> new RulesTest(true));
		m.put("duo_host", () -> new DuoTest(true));
		m.put("duo_guest", () -> new DuoTest(false));
		m.put("crew_host", () -> new CrewTest(true));
		m.put("crew_guest", () -> new CrewTest(false));
		m.put("metal_host", () -> new LiquidPair(true));
		m.put("metal_guest", () -> new LiquidPair(false));
		m.put("wait_host", () -> new WaitTest(true));
		m.put("wait_guest", () -> new WaitTest(false));
		m.put("keep_save", () -> new KeepTest(true));
		m.put("upgrade14", () -> new KeepTest(false));
		m.put("upgrade20", () -> new KeepTest(false));
		m.put("upgrade30", () -> new KeepTest(false));
		m.put("upgrade40", () -> new KeepTest(false));
		m.put("upgrade15", OldWorldTest::new);
		m.put("upgrade15b", OldWorldTest::new);
		m.put("pair_host", () -> new PairTest(true));
		m.put("pair_guest", () -> new PairTest(false));
		return m;
	}

	static final class Machines extends Script {
		@Override
		void play() {
			create("machines", true, GameMode.CREATIVE);
			check("meshes loaded", Meshes.count() == 39, Meshes.count());
			cmd("time set 6000");
			String[] all = {"flux_core_generator", "energy_storage", "component_fabricator", "assembly_table", "research_computer", "holo_display", "charging_station"};
			for (int i = 0; i < all.length; i++) {
				cmd("setblock " + (i * 2 - 6) + " -60 6 orbitwright:" + all[i] + "[facing=north]");
				cmd("setblock " + (i * 2 - 6) + " -60 7 orbitwright:power_cable");
				cmd("setblock " + (i * 2 - 5) + " -60 7 orbitwright:power_cable");
			}
			String[] ores = {"titanium_ore", "deepslate_titanium_ore", "palladium_ore", "deepslate_palladium_ore", "titanium_block"};
			for (int i = 0; i < ores.length; i++) cmd("setblock " + (i - 2) + " -58 9 orbitwright:" + ores[i]);
			cmd("item replace block -6 -60 6 container.0 with orbitwright:flux_core");
			ticks(5);
			check("generator accepts a core", world(w -> !((net.minecraft.inventory.Inventory) w.getBlockEntity(new net.minecraft.util.math.BlockPos(-6, -60, 6))).getStack(0).isEmpty()), "");
			hud(false);
			cmd("tp @s -3.5 -60 2.5 0 20");
			ticks(80);
			shot("left");
			cmd("tp @s 3.5 -60 2.5 0 20");
			ticks(10);
			shot("right");
			cmd("tp @s 0.5 -60 11.5 180 20");
			ticks(10);
			shot("behind");
			cmd("time set 18000");
			cmd("tp @s -3.5 -60 2.5 0 20");
			ticks(15);
			shot("night");
			cmd("time set 6000");
			run(() -> mc.setScreen(new CreativeInventoryScreen(me(), me().networkHandler.getEnabledFeatures(), true)));
			ticks(5);
			run(() -> ((net.fabricmc.fabric.api.client.itemgroup.v1.FabricCreativeInventoryScreen) mc.currentScreen).setSelectedItemGroup(dev.orbitwright.registry.ModItems.GROUP));
			ticks(3);
			hud(true);
			shot("creative_tab");
			run(() -> mc.currentScreen.mouseScrolled(mc.getWindow().getScaledWidth() / 2.0, mc.getWindow().getScaledHeight() / 2.0, 0, -4));
			ticks(3);
			shot("creative_tab2");
			close();
		}
	}

	static final class Suits extends Script {
		private final int from, to;

		Suits(int from, int to) {
			this.from = from;
			this.to = to;
		}

		@Override
		void play() {
			create("suits", true, GameMode.CREATIVE);
			cmd("time set 6000");
			hud(false);
			for (int i = from; i < to; i++) {
				SuitType t = SuitType.values()[i];
				cmd("tp @s 0 -60 0 0 8");
				run(() -> mc.options.getFov().setValue(35));
				cmd("clear @s");
				view(Perspective.THIRD_PERSON_FRONT);
				cmd("orbitwright suit @s " + t.key);
				if (t.has(dev.orbitwright.suit.Ability.NANOTECH)) {
					ticks(9);
					shot(t.key + "_nano");
				}
				ticks(45);
				shot(t.key + "_front");
				check(t.title().getString() + " stands at ease", call(() -> me().handSwingProgress == 0 && !me().isUsingItem() && dev.orbitwright.client.suit.SuitAnim.of(me()).aimRight.now() < .01f && dev.orbitwright.client.suit.SuitAnim.of(me()).cinema == null && dev.orbitwright.suit.SuitLoadout.of(me()).suit() == t),
						call(() -> "swing " + me().handSwingProgress + ", using " + me().isUsingItem() + ", attack key " + mc.options.attackKey.isPressed()));
				view(Perspective.THIRD_PERSON_BACK);
				shot(t.key + "_back");
				view(Perspective.FIRST_PERSON);
				run(() -> mc.options.getFov().setValue(70));
				hud(true);
				ticks(24);
				shot(t.key + "_fp");
				hud(false);
			}
		}
	}
}
