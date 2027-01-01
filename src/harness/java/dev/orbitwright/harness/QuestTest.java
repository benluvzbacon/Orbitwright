package dev.orbitwright.harness;

import dev.orbitwright.block.ArmorBayBlock;
import dev.orbitwright.block.entity.ArmorBayBlockEntity;
import dev.orbitwright.block.entity.FabricatorBlockEntity;
import dev.orbitwright.block.entity.GantryBlockEntity;
import dev.orbitwright.block.entity.GeneratorBlockEntity;
import dev.orbitwright.client.quest.QuestScreen;
import dev.orbitwright.client.screen.OwButton;
import net.minecraft.client.gui.widget.ClickableWidget;
import dev.orbitwright.moon.LunarScanner;
import dev.orbitwright.moon.LunarSite;
import dev.orbitwright.net.QuestPayload;
import dev.orbitwright.quest.QuestEngine;
import dev.orbitwright.quest.QuestLog;
import dev.orbitwright.quest.Quests;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModComponents;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import dev.orbitwright.suit.SuitUpgrades;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Language;
import dev.orbitwright.entity.RiftEntity;
import dev.orbitwright.multiverse.Earth;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** The quest book, used the way a new player uses it. */
final class QuestTest extends Script {
	private final int part;

	QuestTest(int part) {
		this.part = part;
	}

	@Override
	void play() throws Exception {
		switch (part) {
			case 0 -> start();
			case 1 -> pages();
			case 2 -> facts();
			case 3 -> jim();
			case 5 -> earths();
			default -> far();
		}
	}

	private QuestLog log() {
		return pilot(QuestLog::of);
	}

	private QuestLog mine() {
		return call(() -> QuestLog.of(me()));
	}

	private int count(Item i) {
		return pilot(p -> p.getInventory().count(i));
	}

	/** Presses a button of the open screen with the real mouse. */
	private boolean press(String key) {
		String label = Text.translatable("screen.orbitwright.quests." + key).getString().replaceAll("\\(.*", "").trim();
		ClickableWidget b = call(() -> {
			for (var e : screen().children()) if (e instanceof OwButton && e instanceof ClickableWidget o && o.visible && o.active && o.getMessage().getString().startsWith(label)) return o;
			return null;
		});
		if (b == null) return false;
		click(b.getX() + b.getWidth() / 2.0, b.getY() + b.getHeight() / 2.0, 0);
		return true;
	}

	private void open(String quest) {
		run(() -> QuestScreen.show(quest));
		ticks(4);
	}

	private boolean done(String quest) {
		return until(60, () -> QuestLog.of(me()).done().contains(quest));
	}

	// ------------------------------------------------------------------ other Earths, ice and storms

	private void earths() {
		create("quest_earths", true, GameMode.SURVIVAL);
		cmd("gamerule doMobSpawning false");
		cmd("gamerule doWeatherCycle false");
		cmd("time set 1000");
		cmd("tp @s 0.5 -60 0.5 0 0");
		cmd("give @s diamond_sword");
		ticks(30);
		cmd("incursion start instability viridia");
		ticks(5);
		world(w -> w.spawnEntity(RiftEntity.make(w, new Vec3d(.5, -59, 3), RiftEntity.Kind.FRACTURE, Earth.VIRIDIA, 4000)));
		run(() -> me().getInventory().selectedSlot = 0);
		ticks(50);
		int shards = count(ModItems.RIFT_SHARD);
		for (int i = 0; i < 30 && !log().done().contains("seal"); i++) {
			lookAt(.5, -58.6, 3);
			mouse(0, true);
			ticks(2);
			mouse(0, false);
			ticks(12);
			if (i == 2) shot("fracture");
		}
		check("closing a fracture by hand", done("seal"), log().facts());
		ticks(40);
		for (double z : new double[]{2, 3, 4}) {
			cmd("tp @s 0.5 -60 " + z + " 0 0");
			ticks(8);
		}
		check("it leaves a shard", count(ModItems.RIFT_SHARD) > shards, count(ModItems.RIFT_SHARD));
		cmd("incursion stop");
		cmd("orbitwright suit @s mk_2");
		cmd("orbitwright ice @s 50");
		ticks(30);
		cmd("orbitwright ice @s 0");
		check("icing up and thawing", done("ice"), log().facts());
		cmd("orbitwright weather storm");
		cmd("orbitwright tornado 60 0.8");
		check("a tornado near by", until(400, () -> QuestLog.of(me()).done().contains("storm")), log().facts());
		cmd("orbitwright weather clear");
		cmd("incursion start critical");
		ticks(30);
		cmd("incursion resolve");
		check("being there when reality holds", until(900, () -> QuestLog.of(me()).done().contains("hold")), log().facts());
		cmd("incursion stop");
		cmd("gamemode creative");
		cmd("execute in orbitwright:earth_prisma run tp @s 0 160 0");
		check("another Earth", until(600, () -> QuestLog.of(me()).done().contains("other")), log().facts());
		cmd("execute in minecraft:overworld run tp @s 0 -60 0");
		ticks(60);
		open("omega");
		ticks(20);
		shot("omega");
		open("stabilizer");
		ticks(20);
		shot("stabilizer");
	}

	// ------------------------------------------------------------------ the first minutes

	private void start() {
		create("quest_start", true, GameMode.SURVIVAL);
		cmd("gamerule doMobSpawning false");
		cmd("time set 1000");
		cmd("tp @s 0.5 -60 0.5 0 0");
		ticks(30);
		check("a new player has the book", pilot(p -> p.getInventory().getStack(8).isOf(ModItems.QUEST_BOOK)) && count(ModItems.QUEST_BOOK) == 1, count(ModItems.QUEST_BOOK));
		shot("hello");
		run(() -> me().getInventory().selectedSlot = 8);
		ticks(4);
		use();
		check("using the book opens it", screen() instanceof QuestScreen, screen());
		ticks(6);
		shot("welcome");
		check("nothing is done yet", log().done().isEmpty(), log().done());
		check("the box can be ticked", press("got_it"), "");
		check("and that completes the first quest", done("welcome"), log().done());
		int bread = count(Items.BREAD), xp = pilot(p -> p.totalExperience);
		check("the reward can be claimed", press("claim"), "");
		until(40, () -> QuestLog.of(me()).claimed().contains("welcome"));
		check("8 bread, 16 torches and experience", count(Items.BREAD) == bread + 8 && count(Items.TORCH) == 16 && pilot(p -> p.totalExperience) == xp + 10, count(Items.BREAD) + " " + count(Items.TORCH) + " " + pilot(p -> p.totalExperience));
		for (int i = 0; i < 3; i++) run(() -> ClientPlayNetworking.send(new QuestPayload(QuestPayload.CLAIM, "welcome")));
		run(() -> {
			ClientPlayNetworking.send(new QuestPayload(QuestPayload.CLAIM_ALL, ""));
			ClientPlayNetworking.send(new QuestPayload(QuestPayload.CLAIM, "fusion"));
			ClientPlayNetworking.send(new QuestPayload(QuestPayload.READ, "fusion"));
			ClientPlayNetworking.send(new QuestPayload(QuestPayload.CLAIM, "no such quest"));
			ClientPlayNetworking.send(new QuestPayload(QuestPayload.PIN, "nonsense"));
			ClientPlayNetworking.send(new QuestPayload(99, "welcome"));
		});
		ticks(10);
		check("no reward twice, none for what is not done", count(Items.BREAD) == bread + 8 && count(Items.NETHER_STAR) == 0 && log().claimed().equals(Set.of("welcome")) && log().pinned().isEmpty(), log().claimed());
		shot("claimed");
		tap(GLFW.GLFW_KEY_O);
		check("the key closes the book", screen() == null, screen());
		tap(GLFW.GLFW_KEY_O);
		check("and opens it again", screen() instanceof QuestScreen, screen());
		tap(GLFW.GLFW_KEY_E);
		check("the inventory key closes it, too", screen() == null, screen());

		cmd("give @s iron_ingot 9");
		check("items are counted", until(60, () -> QuestLog.of(me()).progress(Quests.get("iron"), 1) == 9), mine().progress(Quests.get("iron"), 1));
		ticks(12);
		shot("tracker");
		cmd("clear @s iron_ingot");
		ticks(30);
		check("what was carried once stays counted", mine().progress(Quests.get("iron"), 1) == 9 && !mine().done().contains("iron"), mine().best());
		cmd("give @s iron_ingot 16");
		cmd("give @s iron_pickaxe");
		check("everything together completes a quest", done("iron"), mine().done());
		ticks(14);
		shot("toast");
		check("the items are still there", count(Items.IRON_INGOT) == 16 && count(Items.IRON_PICKAXE) == 1, "");
		check("next in line", call(() -> mine().next().id()).equals("copper"), call(() -> mine().next().id()));

		open("titanium");
		check("a quest can be tracked", press("pin") && until(30, () -> QuestLog.of(me()).pinned().equals("titanium")) && call(() -> mine().next().id()).equals("titanium"), mine().pinned());
		press("unpin");
		check("and let go", until(30, () -> QuestLog.of(me()).pinned().isEmpty()), mine().pinned());
		press("pin");
		until(30, () -> QuestLog.of(me()).pinned().equals("titanium"));
		close();
		cmd("give @s redstone 16");
		cmd("give @s copper_ingot 16");
		cmd("give @s gold_ingot 4");
		done("gold");
		open("copper");
		check("one button collects everything", press("claim_all") && until(30, () -> QuestLog.of(me()).claimed().containsAll(Set.of("iron", "copper", "redstone", "gold"))), mine().claimed());
		close();
		check("rewards arrive", count(Items.COPPER_INGOT) == 24 && count(Items.REDSTONE) == 28 && count(Items.GOLD_INGOT) == 7 && count(Items.IRON_INGOT) == 22, count(Items.COPPER_INGOT) + " " + count(Items.REDSTONE) + " " + count(Items.GOLD_INGOT) + " " + count(Items.IRON_INGOT));

		cmd("give @s orbitwright:titanium_ingot 4");
		done("titanium");
		check("a finished quest is no longer tracked", mine().pinned().isEmpty(), mine().pinned());
		QuestLog old = log();
		cmd("gamerule doImmediateRespawn true");
		cmd("clear @s");
		cmd("kill @s");
		until(80, () -> me() != null && me().isAlive() && me().age < 60);
		ticks(40);
		check("death costs nothing", log().done().equals(old.done()) && log().claimed().equals(old.claimed()) && mine().done().equals(old.done()), log().done());
		check("and brings no second book", count(ModItems.QUEST_BOOK) == 0, count(ModItems.QUEST_BOOK));
		quitToTitle();
		load("quest_start");
		ticks(30);
		check("saved with the world", log().equals(old) && mine().equals(old), log());
		check("the book is given once", count(ModItems.QUEST_BOOK) == 0, count(ModItems.QUEST_BOOK));
		tap(GLFW.GLFW_KEY_O);
		check("the key works without the book", screen() instanceof QuestScreen, screen());
		close();
		pilot(p -> {
			for (int i = 0; i < 36; i++) p.getInventory().setStack(i, new ItemStack(Items.DIRT, 64));
			return null;
		});
		run(() -> ClientPlayNetworking.send(new QuestPayload(QuestPayload.CLAIM, "titanium")));
		ticks(20);
		int dropped = world(w -> w.getEntitiesByType(net.minecraft.entity.EntityType.ITEM, e -> e.getStack().isOf(ModItems.TITANIUM_INGOT)).stream().mapToInt(e -> e.getStack().getCount()).sum());
		check("with a full bag the reward lies on the ground", dropped >= 4, dropped);
	}

	// ------------------------------------------------------------------ every page

	private void pages() {
		create("quest_pages", true, GameMode.SURVIVAL);
		cmd("gamerule doMobSpawning false");
		cmd("tp @s 0.5 -60 0.5 0 0");
		check("102 quests in 9 chapters", Quests.ALL.size() == 102 && Quests.CHAPTERS.size() == 9, Quests.ALL.size());
		List<String> bad = new ArrayList<>();
		Language lang = Language.getInstance();
		for (Quests.Quest q : Quests.ALL.values()) {
			for (String k : new String[]{"quest.orbitwright." + q.id(), q.text()}) if (!lang.hasTranslation(k)) bad.add(k);
			for (Quests.Task t : q.tasks()) if (t.fact() != null && !lang.hasTranslation("quest.orbitwright.fact." + t.fact())) bad.add(t.fact());
		}
		check("every quest has its texts", bad.isEmpty(), bad);
		Set<String> silent = call(() -> {
			Set<String> s = new TreeSet<>();
			for (Item i : ModItems.all()) if (!QuestScreen.explains(i)) s.add(i.toString());
			for (Quests.Quest q : Quests.ALL.values()) for (Quests.Task t : q.tasks()) if (t.item() != null && !QuestScreen.explains(t.item())) s.add(t.item().toString());
			return s;
		});
		check("the book explains every item", silent.isEmpty(), silent);

		String[] some = {"titanium", "part", "power_on", "mk_2", "corebeam", "mk_50", "jim_call", "ship"};
		for (int i = 0; i < some.length; i++) {
			String q = some[i];
			open(q);
			ticks(6);
			shot("a_" + Quests.get(q).chapter());
		}
		// halfway through the book
		for (String q : List.of("welcome", "iron", "copper", "redstone", "gold", "titanium", "palladium", "plate", "servo", "circuit", "flux", "hammer", "scrap", "forge", "generator")) pilot(p -> {
			QuestEngine.complete(p, Quests.get(q));
			return null;
		});
		for (String q : List.of("welcome", "iron", "copper", "redstone", "gold", "hammer", "scrap")) run(() -> ClientPlayNetworking.send(new QuestPayload(QuestPayload.CLAIM, q)));
		ticks(20);
		open("flux");
		ticks(6);
		shot("b_half");
		double[] at = call(() -> ((QuestScreen) screen()).place("cell"));
		click(at[0], at[1], 0);
		ticks(3);
		check("a click on the map chooses a quest", call(() -> ((QuestScreen) screen()).shown()).equals("cell"), call(() -> ((QuestScreen) screen()).shown()));
		double[] a = call(() -> ((QuestScreen) screen()).place("iron"));
		run(() -> mc.currentScreen.mouseClicked(a[0] + 30, a[1] + 30, 0));
		run(() -> mc.currentScreen.mouseDragged(a[0] + 60, a[1] + 40, 0, 30, 10));
		run(() -> mc.currentScreen.mouseReleased(a[0] + 60, a[1] + 40, 0));
		ticks(3);
		double[] b = call(() -> ((QuestScreen) screen()).place("iron"));
		check("the map can be dragged", Math.abs(b[0] - a[0] - 30) < 1.5 && Math.abs(b[1] - a[1] - 10) < 1.5, (b[0] - a[0]) + " " + (b[1] - a[1]));
		float z = call(() -> ((QuestScreen) screen()).zoom());
		run(() -> mc.currentScreen.mouseScrolled(b[0], b[1], 0, 1));
		ticks(12);
		double[] c = call(() -> ((QuestScreen) screen()).place("iron"));
		check("the wheel zooms in where it points", call(() -> ((QuestScreen) screen()).zoom()) > z * 1.1 && Math.abs(c[0] - b[0]) < 2 && Math.abs(c[1] - b[1]) < 2, z + " " + (c[0] - b[0]));
		String[][] look = {{"mini_flux_core", "crafting"}, {"pulsar_emitter", "fabricating"}, {"mk_3_chestplate", "gantry"}, {"titanium_ingot", "smelting"}, {"raw_titanium", "found"}, {"precision_circuit", "two_ways"}, {"mk_1_helmet", "by_hand"}, {"orbital_uplink", "large"}};
		for (String[] l : look) {
			open("flux");
			run(() -> ((QuestScreen) screen()).lookUp(net.minecraft.registry.Registries.ITEM.get(dev.orbitwright.Orbitwright.id(l[0]))));
			ticks(6);
			shot("c_" + l[1]);
		}
		run(() -> ((QuestScreen) screen()).guide());
		ticks(6);
		shot("d_guide");
		press("back");
		close();
		pilot(p -> {
			QuestEngine.complete(p, null);
			return null;
		});
		ticks(10);
		open("fusion");
		check("claim all works for all at once", press("claim_all") && until(60, () -> QuestLog.of(me()).claimed().size() == Quests.ALL.size()), mine().claimed().size());
		ticks(10);
		shot("e_all_done");
		run(() -> mc.getWindow().setWindowedSize(720, 540));
		ticks(10);
		open("mk_1");
		ticks(6);
		shot("f_narrow");
		run(() -> {
			mc.currentScreen.keyPressed(GLFW.GLFW_KEY_BACKSPACE, 0, 0);
			((QuestScreen) screen()).choose("");
		});
		ticks(6);
		shot("f_narrow_map");
		close();
	}

	// ------------------------------------------------------------------ everything the book watches for

	private void wear(SuitType t) {
		cmd("orbitwright suit @s " + t.key);
		until(60, () -> SuitLoadout.of(me()).isComplete(t));
		ticks(6);
	}

	private void fact(String name) {
		check("notices: " + Language.getInstance().get("quest.orbitwright.fact." + name), until(70, () -> QuestLog.of(me()).facts().contains(name)), "");
	}

	private void facts() {
		create("quest_facts", true, GameMode.CREATIVE);
		cmd("gamerule doMobSpawning false");
		cmd("tp @s 0.5 -60 0.5 0 0");
		check("nothing has happened yet", log().facts().isEmpty(), log().facts());
		// machines nearby
		world(w -> {
			w.setBlockState(new BlockPos(5, -60, 0), ModBlocks.GENERATOR.getDefaultState());
			((GeneratorBlockEntity) w.getBlockEntity(new BlockPos(5, -60, 0))).setStack(0, new ItemStack(ModItems.EXOTIC_CORE));
			w.setBlockState(new BlockPos(6, -60, 0), ModBlocks.FABRICATOR.getDefaultState());
			return null;
		});
		fact("power_on");
		check("a machine without power does not count", !mine().facts().contains("print") && !mine().facts().contains("gantry_power"), mine().facts());
		cmd("setblock 0 -60 4 anvil");
		pilot(p -> {
			p.getInventory().setStack(0, new ItemStack(ModItems.FORGING_HAMMER));
			return null;
		});
		run(() -> me().getInventory().selectedSlot = 0);
		cmd("tp @s 0.5 -60 1.8 0 20");
		lookAt(.5, -59.2, 4.5);
		use();
		fact("forge_lit");
		cmd("tp @s 0.5 -60 0.5 0 0");
		cmd("orbitwright unlock @s mk_2");
		fact("research_mk_2");
		check("other blueprints stay locked", !mine().facts().contains("research_mk_3"), "");

		wear(SuitType.MK_1);
		fact("wear_mk_1");
		key(GLFW.GLFW_KEY_Y, true);
		ticks(8);
		key(GLFW.GLFW_KEY_Y, false);
		fact("special_flamethrower");
		wear(SuitType.MK_3);
		tap(GLFW.GLFW_KEY_K);
		fact("suit_bay");
		close();
		tap(GLFW.GLFW_KEY_N);
		fact("faceplate");
		tap(GLFW.GLFW_KEY_N);
		hold(GLFW.GLFW_KEY_R, 6);
		fact("pulsar");
		hold(GLFW.GLFW_KEY_B, 50);
		fact("corebeam");
		cmd("summon cow 0 -60 9 {NoAI:1b}");
		lookAt(.5, -59.3, 9.5);
		ticks(8);
		tap(GLFW.GLFW_KEY_G);
		fact("target");
		check("no flight without a flight", !mine().facts().contains("fly") && !mine().facts().contains("boost"), "");
		cmd("gamemode survival");
		look(0, -30);
		tap(GLFW.GLFW_KEY_Z);
		hold(GLFW.GLFW_KEY_SPACE, 20);
		fact("fly");
		tap(GLFW.GLFW_KEY_H);
		fact("hover");
		tap(GLFW.GLFW_KEY_H);
		key(GLFW.GLFW_KEY_W, true);
		key(GLFW.GLFW_KEY_LEFT_CONTROL, true);
		fact("boost");
		key(GLFW.GLFW_KEY_LEFT_CONTROL, false);
		key(GLFW.GLFW_KEY_W, false);
		tap(GLFW.GLFW_KEY_Z);
		cmd("tp @s 0.5 -60 0.5 0 0");
		ticks(20);
		tap(GLFW.GLFW_KEY_U);
		fact("step_out");
		check("nothing else is ticked off", !mine().facts().contains("step_in") && !mine().facts().contains("recall") && !mine().facts().contains("space") && !mine().facts().contains("bay_store") && !mine().facts().contains("upgrade"), mine().facts());
	}

	/** An armor bay and Jim. */
	private void jim() {
		create("quest_jim", true, GameMode.CREATIVE);
		cmd("gamerule doMobSpawning false");
		cmd("tp @s 0.5 -60 0.5 0 0");
		cmd("gamemode survival");
		pilot(p -> {
			BlockPos at = new BlockPos(0, -60, -8);
			for (int i = 0; i < 3; i++) p.getWorld().setBlockState(at.up(i), ModBlocks.ARMOR_BAY.getDefaultState().with(ArmorBayBlock.FACING, net.minecraft.util.math.Direction.SOUTH).with(ArmorBayBlock.PART, i), 2);
			ArmorBayBlockEntity b = (ArmorBayBlockEntity) p.getWorld().getBlockEntity(at);
			b.claim(p);
			b.insert(ArmorBayBlockEntity.CAPACITY);
			for (SuitSlot s : SuitSlot.VALUES) b.putPiece(s, ModItems.charged(ModItems.piece(SuitType.MK_4, s)));
			p.getInventory().setStack(30, new ItemStack(ModItems.EARPIECE));
			return null;
		});
		until(40, () -> me().hasAttached(dev.orbitwright.registry.ModAttachments.EARPIECE));
		fact("bay_store");
		check("nobody has called yet", !mine().facts().contains("jim_call"), "");
		cmd("tp @s 6.5 -60 6.5 0 0");
		ticks(10);
		run(() -> me().networkHandler.sendChatMessage("Jim call MK 4"));
		fact("jim_call");
		until(400, () -> SuitLoadout.of(me()).isComplete(SuitType.MK_4) && dev.orbitwright.client.cinema.Cinema.of(me()) == null);
		ticks(20);
		run(() -> me().networkHandler.sendChatMessage("Jim send it back"));
		fact("jim_return");
		until(200, () -> dev.orbitwright.client.cinema.Cinema.of(me()) == null);
		ticks(20);
	}

	/** The ship, an upgrade, the sky and the Moon. */
	private void far() {
		create("quest_far", true, GameMode.CREATIVE, true);
		cmd("gamerule doMobSpawning false");
		cmd("tp @s 0.5 -60 0.5 0 0");
		check("the ship has not flown", !mine().facts().contains("ship_fly") && !mine().facts().contains("ship_fire"), "");
		pilot(p -> {
			var s = new dev.orbitwright.entity.StarshipEntity(dev.orbitwright.registry.ModEntities.STARSHIP, p.getServerWorld());
			s.refreshPositionAndAngles(20.5, -60, 40.5, 0, 0);
			p.getServerWorld().spawnEntity(s);
			p.startRiding(s, true);
			return null;
		});
		until(40, () -> me().hasVehicle());
		ticks(30);
		check("sitting in it is not flying", !mine().facts().contains("ship_fly"), "");
		hold(GLFW.GLFW_KEY_SPACE, 40);
		fact("ship_fly");
		mouse(0, true);
		ticks(10);
		mouse(0, false);
		fact("ship_fire");
		pilot(p -> {
			p.stopRiding();
			return null;
		});
		pilot(p -> {
			ItemStack chest = ModItems.charged(ModItems.piece(SuitType.MK_3, SuitSlot.CHEST));
			chest.set(ModComponents.UPGRADES, SuitUpgrades.NONE.plus(SuitUpgrades.Kind.REACTOR));
			p.getInventory().setStack(3, chest);
			return null;
		});
		fact("upgrade");
		wear(SuitType.MK_42);
		cmd("tp @s 0.5 1100 0.5 0 0");
		fact("space");
		BlockPos site = server(s -> LunarScanner.sites(s.getWorld(dev.orbitwright.space.Voyage.MOON), LunarSite.LANDING, 0, 0).getFirst());
		cmd("execute in orbitwright:moon run tp @s " + (site.getX() + .5) + " 200 " + (site.getZ() + .5));
		ticks(60);
		fact("moon");
		check("no air up here", !mine().facts().contains("breathe"), "");
		int ground = pilot(p -> p.getServerWorld().getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ()));
		cmd("execute in orbitwright:moon run tp @s " + (site.getX() + .5) + " " + ground + " " + (site.getZ() + .5));
		fact("site_landing");
		pilot(p -> {
			p.getServerWorld().setBlockState(p.getBlockPos().add(2, 0, 0), ModBlocks.LIFE_SUPPORT.getDefaultState());
			return null;
		});
		fact("breathe");
		check("nothing else is ticked off", !mine().facts().contains("site_station") && !mine().facts().contains("site_foundry") && !mine().facts().contains("recall") && !mine().facts().contains("orbital_drop"), mine().facts());
	}
}
