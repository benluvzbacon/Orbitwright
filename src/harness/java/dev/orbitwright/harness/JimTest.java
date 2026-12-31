package dev.orbitwright.harness;

import dev.orbitwright.block.ArmorBayBlock;
import dev.orbitwright.block.entity.ArmorBayBlockEntity;
import dev.orbitwright.cinema.Deployment;
import dev.orbitwright.cinema.Sequence;
import dev.orbitwright.client.cinema.Cinema;
import dev.orbitwright.client.jim.JimVoice;
import dev.orbitwright.client.screen.ArmorBayScreen;
import dev.orbitwright.client.screen.JimScreen;
import dev.orbitwright.item.SuitPieceItem;
import dev.orbitwright.jim.Jim;
import dev.orbitwright.jim.Order;
import dev.orbitwright.jim.SuitVault;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.suit.SuitLoadout;
import dev.orbitwright.suit.SuitSlot;
import dev.orbitwright.suit.SuitType;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameMode;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** The hall of armor and the voice in the earpiece. */
final class JimTest extends Script {
	private static final BlockPos BAY = new BlockPos(0, -60, -8);
	private final int part;

	JimTest(int part) {
		this.part = part;
	}

	private ArmorBayBlockEntity bay(BlockPos at) {
		return pilot(p -> p.getWorld().getBlockEntity(at) instanceof ArmorBayBlockEntity b ? b : null);
	}

	/** Builds a bay the way a player does and puts a suit into it. */
	private void build(BlockPos at, Direction front, SuitType suit) {
		pilot(p -> {
			for (int i = 0; i < 3; i++) p.getWorld().setBlockState(at.up(i), ModBlocks.ARMOR_BAY.getDefaultState().with(ArmorBayBlock.FACING, front).with(ArmorBayBlock.PART, i), 2);
			ArmorBayBlockEntity b = (ArmorBayBlockEntity) p.getWorld().getBlockEntity(at);
			b.claim(p);
			b.insert(ArmorBayBlockEntity.CAPACITY);
			if (suit != null) for (SuitSlot s : SuitSlot.VALUES) b.putPiece(s, ModItems.charged(ModItems.piece(suit, s)));
			return null;
		});
		ticks(8);
	}

	private void earpiece() {
		pilot(p -> p.getInventory().insertStack(5, new ItemStack(ModItems.EARPIECE)));
		until(40, () -> me().hasAttached(ModAttachments.EARPIECE));
	}

	private void say(String s) {
		run(() -> me().networkHandler.sendChatMessage(s));
	}

	private float time() {
		Cinema c = call(() -> Cinema.of(me()));
		return c == null ? 999 : c.time(0);
	}

	private void film(String name, int... at) {
		for (int t : at) {
			while (time() < t) ticks(1);
			if (time() == 999) break;
			shot(name + "_" + String.format("%03d", t));
		}
	}

	private Deployment.Kind kind() {
		Deployment d = pilot(Deployment::of);
		return d == null ? null : d.kind();
	}

	@Override
	void play() {
		create("jim", true, GameMode.CREATIVE);
		cmd("time set 5000");
		cmd("gamerule doMobSpawning false");
		switch (part) {
			case 0 -> hall();
			case 1, 2 -> call_();
			case 3 -> rules();
			case 4 -> inside();
			default -> back();
		}
	}

	private void hall() {
		SuitType[] row = {SuitType.MK_1, SuitType.MK_3, SuitType.MK_5, null, SuitType.MK_42, SuitType.MK_50, SuitType.MK_85};
		for (int i = 0; i < row.length; i++) build(BAY.add(i - 3, 0, 0), Direction.SOUTH, row[i]);
		cmd("tp @s 0.5 -60 -2.5 180 0");
		ticks(20);
		hud(false);
		shot("wall");
		cmd("tp @s 3.4 -60 -4.6 150 2");
		ticks(5);
		shot("near");
		cmd("time set 18000");
		cmd("tp @s -2.5 -60 -4 200 0");
		ticks(20);
		shot("night");
		cmd("time set 5000");
		hud(true);
		// placing by hand, using by hand
		cmd("tp @s 20.5 -60 0.5 180 36");
		pilot(p -> {
			p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.ARMOR_BAY));
			return null;
		});
		until(20, () -> me().getMainHandStack().isOf(ModItems.ARMOR_BAY));
		ticks(3);
		use();
		ticks(6);
		BlockPos at = new BlockPos(20, -60, -2);
		check("a bay is placed three blocks tall", call(() -> mc.world.getBlockState(at).isOf(ModBlocks.ARMOR_BAY) && mc.world.getBlockState(at.up(2)).isOf(ModBlocks.ARMOR_BAY)), call(() -> mc.world.getBlockState(at)));
		ArmorBayBlockEntity b = bay(at);
		check("it belongs to whoever built it", b != null && call(() -> me().getUuid()).equals(b.owner()), b == null ? "none" : b.ownerName());
		if (b == null) return;
		pilot(p -> {
			p.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
			b.insert(150_000);
			return null;
		});
		cmd("orbitwright suit @s mk_3");
		until(60, () -> worn() == 6);
		pilot(p -> {                                                          // comes home damaged and drained
			for (ItemStack s : SuitLoadout.of(p).pieces()) {
				s.setDamage(s.getMaxDamage() / 2);
				if (SuitPieceItem.capacity(s) > 0) s.set(dev.orbitwright.registry.ModComponents.ENERGY, 1000);
			}
			return null;
		});
		ticks(10);
		look(180, 20);
		ticks(3);
		use();
		check("using it with a suit on puts the suit away", until(20, () -> pilot(p -> SuitLoadout.of(p).isEmpty()) && b.suit() == SuitType.MK_3), b.suit());
		check("the parts fly off the body", kind() == Deployment.Kind.RETURN, kind());
		film("away", 6, 14, 22, 30, 38, 46, 54, 62, 70, 78, 86);
		until(60, () -> Deployment.of(me()) == null);
		int before = b.integrity();
		cmd("tp @s 20.5 -60 1.5 180 5");
		for (int i = 0; i < 6; i++) {
			shot("home_" + i);
			ticks(7);
		}
		check("it charges and repairs", until(200, () -> b.integrity() > before && b.charge() > 20) && b.working(), b.integrity() + "% " + b.charge() + "%");
		ticks(5);
		shot("mending");
		cmd("tp @s 20.5 -60 0.5 180 20");
		run(() -> mc.options.sneakKey.setPressed(true));
		ticks(6);
		use();
		check("sneaking opens the inside view", until(20, () -> mc.currentScreen instanceof ArmorBayScreen), screen());
		ticks(12);
		shot("screen");
		run(() -> mc.options.sneakKey.setPressed(false));
		close();
		ticks(5);
		use();
		check("using it without a suit puts the suit on", until(30, () -> Deployment.of(me()) != null) && b.isEmpty(), kind());
		ticks(6);
		shot("take_1");
		ticks(10);
		shot("take_2");
		check("complete after that", until(260, () -> Deployment.of(me()) == null) && worn() == 6, worn());
		check("the list of bays knows it is empty", until(20, () -> pilot(p -> SuitVault.get(p.server).of(p.getUuid()).stream().filter(e -> e.getKey().pos().equals(at)).allMatch(e -> e.getValue().suit().isEmpty()))), "");
		// taken apart: one bay, and what was in it
		cmd("gamemode survival @s");
		pilot(p -> {
			b.putPiece(SuitSlot.HELMET, ModItems.charged(ModItems.piece(SuitType.MK_2, SuitSlot.HELMET)));
			p.getWorld().breakBlock(at.up(), true, p);
			return null;
		});
		ticks(4);
		List<String> drops = world(w -> w.getEntitiesByClass(ItemEntity.class, new net.minecraft.util.math.Box(at).expand(6), e -> true).stream().map(e -> e.getStack().getCount() + " " + e.getStack().getItem()).sorted().toList());
		check("breaking one part takes it down and drops one bay and its contents", call(() -> mc.world.getBlockState(at).isAir() && mc.world.getBlockState(at.up(2)).isAir()) && drops.size() == 2 && drops.stream().allMatch(s -> s.startsWith("1 ")), drops);
		check("and is taken off the list", pilot(p -> SuitVault.get(p.server).of(p.getUuid()).stream().noneMatch(e -> e.getKey().pos().equals(at))), "");
	}

	private void call_() {
		boolean canopy = part == 1;
		SuitType suit = canopy ? SuitType.MK_3 : SuitType.MK_42;
		build(BAY, Direction.SOUTH, suit);
		build(BAY.add(1, 0, 0), Direction.SOUTH, SuitType.MK_2);
		earpiece();
		cmd("tp @s 0.5 -60 2.5 180 0");
		ticks(5);
		view(Perspective.THIRD_PERSON_FRONT);
		ticks(5);
		shot("earpiece");
		view(Perspective.FIRST_PERSON);
		pilot(p -> Jim.next = canopy ? Deployment.Kind.CANOPY : Deployment.Kind.PREHENSILE);
		// typed into the chat like anybody would
		tap(GLFW.GLFW_KEY_T);
		until(20, () -> mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen);
		String line = canopy ? "Jim call MK 3" : "jim, call the MK 42 please!";
		run(() -> {
			for (char c : line.toCharArray()) mc.currentScreen.charTyped(c, 0);
		});
		ticks(3);
		shot("typed");
		tap(GLFW.GLFW_KEY_ENTER);
		check("the suit is on its way", until(30, () -> Deployment.of(me()) != null), kind());
		check("the way that was drawn", kind() == (canopy ? Deployment.Kind.CANOPY : Deployment.Kind.PREHENSILE), kind());
		check("JIM answers", JimVoice.spoken.contains(canopy ? "MK 3" : "MK 42"), JimVoice.spoken);
		check("the bay is open and empty", bay(BAY).isEmpty() && bay(BAY).left() > 0, "");
		check("nothing is worn at once", worn() == 0, worn());
		if (canopy) film("c", 4, 10, 16, 22, 28, 34, 38, 41, 44, 47, 51, 56, 61, 66, 71, 76, 81, 86, 91, 96, 101, 105, 109, 113, 117, 121, 125, 130, 134, 138, 144, 152, 160);
		else film("p", 4, 10, 16, 22, 27, 30, 33, 37, 41, 46, 52, 56, 61, 66, 71, 75, 80, 88, 94, 98, 104, 110, 116, 120, 126, 132, 137, 141, 146, 152, 157, 165, 175);
		check("the sequence ends", until(120, () -> Deployment.of(me()) == null), time());
		ticks(20);
		shot("after");
		check("complete suit", worn() == 6 && call(() -> SuitLoadout.of(me()).suit()) == suit, worn());
		view(Perspective.THIRD_PERSON_FRONT);
		ticks(10);
		shot("worn");
	}

	private void inside() {
		build(BAY, Direction.SOUTH, SuitType.MK_4);
		earpiece();
		run(() -> dev.orbitwright.config.OwConfig.get().hud.cinematicCamera = false);
		for (int i = 0; i < 2; i++) {
			boolean canopy = i == 0;
			cmd("tp @s 0.5 -60 2.5 180 0");
			ticks(5);
			pilot(p -> Jim.next = canopy ? Deployment.Kind.CANOPY : Deployment.Kind.PREHENSILE);
			say("jim call mk 4");
			check("on its way " + i, until(30, () -> Deployment.of(me()) != null), kind());
			look(180, canopy ? -15 : 5);
			if (canopy) film("ci", 20, 32, 40, 44, 50, 60, 70, 80, 88, 95, 101, 106, 112, 120, 128, 134, 142, 155);
			else film("pi", 12, 22, 28, 32, 38, 43, 52, 58, 66, 74, 82, 92, 104, 112, 118, 124, 136, 142, 150, 160, 175);
			check("complete " + i, until(120, () -> Deployment.of(me()) == null) && worn() == 6, worn());
			ticks(10);
			shot("done_" + i);
			say("Jim send it back");
			check("sent back " + i, until(30, () -> kind() == Deployment.Kind.RETURN), kind());
			until(200, () -> Deployment.of(me()) == null);
			check("it is home " + i, bay(BAY).suit() == SuitType.MK_4 && bay(BAY).mask() == 63 && worn() == 0, bay(BAY).mask());
			ticks(60);
		}
	}

	private void back() {
		build(BAY, Direction.SOUTH, null);
		earpiece();
		cmd("tp @s 0.5 -60 2.5 180 0");
		cmd("orbitwright suit @s mk_43");
		until(60, () -> worn() == 6);
		ticks(60);
		say("Jim, send it back");
		check("it goes back", until(30, () -> kind() == Deployment.Kind.RETURN), kind());
		film("r", 3, 8, 14, 20, 27, 34, 41, 48, 55, 62, 69, 76, 83, 90);
		until(60, () -> Deployment.of(me()) == null);
		cmd("tp @s 0.5 -60 -3.5 180 0");
		ticks(1);
		for (int i = 0; i < 8; i++) {
			shot("h_" + i);
			ticks(4);
		}
		pilot(p -> Jim.next = Deployment.Kind.CANOPY);
		run(() -> dev.orbitwright.config.OwConfig.get().hud.cinematicCamera = false);
		cmd("tp @s 2.5 -60 -4.5 150 0");
		ticks(10);
		say("jim call mk 43");
		until(30, () -> Deployment.of(me()) != null);
		for (int i = 0; i < 12; i++) {
			shot("o_" + String.format("%02d", i));
			ticks(3);
		}
		pilot(p -> {
			dev.orbitwright.cinema.Deployments.control(p, true);
			return null;
		});
	}

	private static String read(String s) {
		Order o = Order.parse(s);
		return o == null ? "-" : o.what() + (o.suit() != null ? " " + o.suit().key : "") + (o.name() != null ? " '" + o.name() + "'" : "") + (o.unknown() != null ? " ?" + o.unknown() : "");
	}

	private void rules() {
		check("this computer has a voice for JIM", true, call(() -> com.mojang.text2speech.Narrator.getNarrator().active()));
		String[][] said = {{"hello everyone", "-"}, {"I love jim", "-"}, {"Jim", "CHAT"}, {"Jim call MK 42", "CALL mk_42"}, {"JIM CALL MARK 42", "CALL mk_42"}, {"jim call mk42", "CALL mk_42"}, {"Hey Jim, call the MK 3!", "CALL mk_3"}, {"jim call 85", "CALL mk_85"}, {"jim, bring me the mk 50 please", "CALL mk_50"}, {"Jim call mammoth", "CALL mk_44"}, {"jim call the heavy frame", "CALL mk_44"}, {"jim suit up", "CALL"}, {"jim call a suit", "CALL"}, {"jim call mk forty-three", "CALL mk_43"}, {"jim mk 2", "CALL mk_2"}, {"jim call mk 7", "CALL 'mk 7' ?MK 7"}, {"jim call old faithful", "CALL 'old faithful'"}, {"jim send it back", "RETURN"}, {"jim send the suit home", "RETURN"}, {"jim store the suit", "RETURN"}, {"jim send me the mk 4", "CALL mk_4"}, {"jim call mk forty-four", "CALL mk_44"}, {"jim call mk eighty five", "CALL mk_85"}, {"jim call the ultimate nanotech suit", "CALL mk_85"}, {"jim status", "LIST"}, {"jim which suits do we have", "LIST"}, {"jim help", "HELP"}, {"jim i love you", "CHAT"}, {"jimcall mk 3", "-"}, {"jim call the nanotech suit", "CALL mk_50"}, {"jim call mk one", "CALL mk_1"}, {"jim call the case", "CALL mk_5"}, {"jimmy call mk 3", "-"}};
		List<String> wrong = new ArrayList<>();
		for (String[] s : said) if (!read(s[0]).equals(s[1])) wrong.add(s[0] + " -> " + read(s[0]));
		check("JIM understands what is said", wrong.isEmpty(), wrong);
		cmd("gamemode survival @s");
		cmd("tp @s 0.5 -60 2.5 180 0");
		say("jim call mk 3");
		ticks(10);
		check("without an earpiece nobody listens", kind() == null && JimVoice.spoken.isEmpty(), JimVoice.spoken);
		earpiece();
		answer("jim call mk 3", "no Armor Bay");
		build(BAY, Direction.SOUTH, null);
		answer("jim call mk 3", "empty");
		build(BAY.add(1, 0, 0), Direction.SOUTH, SuitType.MK_3);
		answer("jim call mk 85", "MK 85 is not in any");
		answer("jim call mk 9", "no MK 9");
		answer("jim call mk 44", "");
		answer("jim status", "1 of 2 bays holds a suit");
		ticks(4);
		shot("chat");
		pilot(p -> {
			p.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.EARPIECE));
			return null;
		});
		ticks(4);
		for (SuitType t : new SuitType[]{SuitType.MK_42, SuitType.MK_50, SuitType.MK_2, SuitType.MK_85}) build(BAY.add(2 + t.ordinal(), 0, 0), Direction.SOUTH, t);
		look(0, -30);
		ticks(6);
		use();
		check("using the earpiece shows the stored suits", until(30, () -> mc.currentScreen instanceof JimScreen), screen());
		ticks(24);
		shot("panel");
		check("its button calls a suit", press("CALL") && until(30, () -> Deployment.of(me()) != null), kind());
		// called off before the first part arrives
		pilot(p -> {
			dev.orbitwright.cinema.Deployments.control(p, false);
			return null;
		});
		ticks(3);
		check("a suit that is called off goes back to its bay", kind() == null && worn() == 0 && pilot(p -> SuitVault.get(p.server).of(p.getUuid()).size()) == 6 && allFull(5), JimVoice.spoken);
		// both ways come up equally often
		int canopy = 0, parts = 0;
		look(180, 0);
		for (int i = 0; i < 60; i++) {
			pilot(p -> {
				Jim.hear(p, Order.call(SuitType.MK_3));
				return null;
			});
			Deployment.Kind k = kind();
			if (k == Deployment.Kind.CANOPY) canopy++;
			if (k == Deployment.Kind.PREHENSILE) parts++;
			pilot(p -> {
				dev.orbitwright.cinema.Deployments.control(p, false);
				return null;
			});
			ticks(1);
		}
		check("it is a coin toss which way it comes", canopy + parts == 60 && canopy >= 16 && parts >= 16, canopy + " canopy, " + parts + " in parts");
		// under a roof there is no room to land
		cmd("fill -3 -56 -1 4 -56 6 stone");
		ticks(3);
		pilot(p -> Jim.next = Deployment.Kind.CANOPY);
		say("jim call mk 3");
		until(20, () -> Deployment.of(me()) != null);
		check("under a roof it comes in parts", kind() == Deployment.Kind.PREHENSILE && JimVoice.spoken.startsWith("No room"), JimVoice.spoken);
		key(GLFW.GLFW_KEY_SPACE, true);
		check("skipping puts it on at once", until(60, () -> worn() == 6), worn());
		key(GLFW.GLFW_KEY_SPACE, false);
		ticks(10);
		answer("jim call mk 42", "already wearing the MK 3");
		say("jim send it back");
		check("it goes back", until(20, () -> kind() == Deployment.Kind.RETURN), kind());
		until(200, () -> Deployment.of(me()) == null);
		check("and is stored whole", allFull(5) && worn() == 0, "");
		// from another world, with nobody near the bays
		cmd("gamemode creative @s");
		cmd("execute in minecraft:the_nether run tp @s 0 200 0");
		until(200, () -> mc.world.getRegistryKey() == net.minecraft.world.World.NETHER);
		cmd("fill -4 199 -4 4 199 4 stone");
		cmd("fill -4 200 -4 4 204 4 air");
		cmd("tp @s 0.5 200 0.5 0 0");
		run(() -> me().getAbilities().flying = false);
		pilot(p -> {
			p.getAbilities().flying = false;
			p.sendAbilitiesUpdate();
			return null;
		});
		ticks(120);
		say("jim call mk 85");
		check("a suit comes from another world", until(60, () -> Deployment.of(me()) != null), JimVoice.spoken);
		ticks(30);
		shot("nether");
		pilot(p -> {
			dev.orbitwright.cinema.Deployments.control(p, true);
			return null;
		});
		check("and is complete", until(20, () -> worn() == 6 && call(() -> SuitLoadout.of(me()).suit()) == SuitType.MK_85), worn());
		say("jim send it back");
		check("and goes back there", until(100, () -> worn() == 0) && server(s -> SuitVault.get(s).of(s.getPlayerManager().getPlayerList().getFirst().getUuid()).stream().anyMatch(e -> e.getValue().suit().orElse(null) == SuitType.MK_85)), "");
		until(200, () -> Deployment.of(me()) == null);
		cmd("execute in minecraft:overworld run tp @s 0.5 150 40.5 0 40");
		until(200, () -> mc.world.getRegistryKey() == net.minecraft.world.World.OVERWORLD);
		cmd("gamemode survival @s");
		ticks(4);
		say("jim call mk 85");
		TreeSet<Integer> seen = new TreeSet<>();
		for (int i = 0; i < 60 && worn() < 6; i++) {
			ticks(2);
			if (seen.add(worn())) shot("fall_" + worn());
		}
		check("whoever falls is caught in mid-air", worn() == 6 && call(() -> me().getY()) > -55, worn() + " worn at " + call(() -> me().getY()));
		ticks(40);
		shot("caught");
		check("and lives", call(() -> me().isAlive() && me().getHealth() > 19), call(() -> me().getHealth() + " at " + me().getY()));
	}

	private boolean allFull(int n) {
		return server(s -> SuitVault.get(s).of(s.getPlayerManager().getPlayerList().getFirst().getUuid()).stream().map(e -> s.getWorld(e.getKey().dimension()).getBlockEntity(e.getKey().pos())).filter(b -> b instanceof ArmorBayBlockEntity a && a.mask() == 63).count()) == n;
	}

	private void answer(String say, String expect) {
		JimVoice.spoken = "";
		say(say);
		check("\"" + say + "\"", until(20, () -> !JimVoice.spoken.isEmpty()) && JimVoice.spoken.contains(expect) && kind() == null, JimVoice.spoken);
	}

	private boolean press(String label) {
		return call(() -> {
			for (net.minecraft.client.gui.Element e : mc.currentScreen.children()) if (e instanceof net.minecraft.client.gui.widget.ButtonWidget b && b.getMessage().getString().equals(label) || e instanceof net.minecraft.client.gui.widget.PressableWidget p && p.getMessage().getString().equals(label) && press(p)) return true;
			return false;
		});
	}

	private static boolean press(net.minecraft.client.gui.widget.PressableWidget p) {
		p.onPress();
		return true;
	}
}
