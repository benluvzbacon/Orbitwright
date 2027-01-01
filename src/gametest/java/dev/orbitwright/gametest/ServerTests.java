package dev.orbitwright.gametest;

import com.mojang.authlib.GameProfile;
import dev.orbitwright.Orbitwright;
import dev.orbitwright.block.GantryBlock;
import dev.orbitwright.block.MachineBlock;
import dev.orbitwright.block.entity.*;
import dev.orbitwright.cinema.Deployments;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.moon.LunarScanner;
import dev.orbitwright.moon.LunarTerrain;
import dev.orbitwright.multiverse.Earth;
import dev.orbitwright.multiverse.Incursion;
import dev.orbitwright.multiverse.Multiverse;
import dev.orbitwright.multiverse.Outcome;
import dev.orbitwright.multiverse.Phase;
import dev.orbitwright.space.Voyage;
import dev.orbitwright.recipe.CountedIngredient;
import dev.orbitwright.recipe.GantryRecipe;
import dev.orbitwright.registry.ModAttachments;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.registry.ModItems;
import dev.orbitwright.space.PlanetMap;
import dev.orbitwright.space.Space;
import dev.orbitwright.suit.*;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkSide;
import net.minecraft.server.network.ConnectedClientData;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Runs on a headless dedicated server, i.e. without any client class on the classpath. */
public class ServerTests implements FabricGameTest {
	private static ServerPlayerEntity player(TestContext t, Vec3d at) {
		ServerPlayerEntity p = join(t, new GameProfile(UUID.randomUUID(), "pilot" + t.getWorld().random.nextInt(99999)));
		Vec3d pos = t.getAbsolute(at);
		p.networkHandler.requestTeleport(pos.x, pos.y, pos.z, 0, 0);
		return p;
	}

	private static ServerPlayerEntity join(TestContext t, GameProfile who) {
		ServerWorld w = t.getWorld();
		ConnectedClientData data = ConnectedClientData.createDefault(who, false);
		ServerPlayerEntity p = new ServerPlayerEntity(w.getServer(), w, data.gameProfile(), data.syncedOptions());
		ClientConnection c = new ClientConnection(NetworkSide.SERVERBOUND);
		new EmbeddedChannel(c);
		w.getServer().getPlayerManager().onPlayerConnect(c, p, data);
		p.changeGameMode(GameMode.SURVIVAL);
		return p;
	}

	/** Retries every tick until the checks hold; the tick limit of the test decides when to give up. */
	private static void eventually(TestContext t, Runnable checks) {
		t.createTimedTaskRunner().createAndAdd(checks).completeIfSuccessful();
	}

	private static void leave(ServerPlayerEntity p) {
		// a test connection has no channel that could close, so the event of a real one is raised here
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.invoker().onPlayDisconnect(p.networkHandler, p.getServer());
		p.getServer().getPlayerManager().remove(p);
	}

	private static void machine(TestContext t, BlockPos pos, Block b) {
		BlockState s = b.getDefaultState();
		t.setBlockState(pos, s.contains(MachineBlock.FACING) ? s.with(MachineBlock.FACING, Direction.NORTH) : s);
	}

	private static void gantry(TestContext t, BlockPos controller) {
		for (int[] p : GantryBlock.parts()) t.getWorld().setBlockState(GantryBlock.partPos(t.getAbsolutePos(controller), Direction.NORTH, p[0], p[1], p[2]),
				ModBlocks.GANTRY.getDefaultState().with(GantryBlock.FACING, Direction.NORTH).with(GantryBlock.X, p[0]).with(GantryBlock.Y, p[1]).with(GantryBlock.Z, p[2]), Block.NOTIFY_LISTENERS);
	}

	@GameTest(templateName = EMPTY_STRUCTURE)
	public void runsWithoutClient(TestContext t) {
		t.assertTrue(FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER, "not a dedicated server");
		boolean leaked;
		try {
			Class.forName("dev.orbitwright.client.OrbitwrightClient");
			leaked = true;
		} catch (ClassNotFoundException e) {
			leaked = false;
		}
		t.assertFalse(leaked, "client code on the server classpath");
		for (SuitType s : SuitType.values()) t.assertTrue(GantryRecipe.find(t.getWorld(), s) != null, "no gantry recipe for " + s);
		t.complete();
	}

	/** Reactor > cable > storage > gantry builds an MK 1 from real materials for a survival player, who then puts it on. */
	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 2600)
	public void gantryBuildsSuit(TestContext t) {
		OwConfig.get().assemblyTime = .25;
		BlockPos g = new BlockPos(3, 1, 4), gen = new BlockPos(7, 1, 4), store = new BlockPos(6, 1, 3);
		gantry(t, g);
		machine(t, gen, ModBlocks.GENERATOR);
		t.setBlockState(new BlockPos(7, 1, 3), ModBlocks.POWER_CABLE);
		machine(t, store, ModBlocks.STORAGE);
		((GeneratorBlockEntity) t.getBlockEntity(gen)).setStack(0, new ItemStack(ModItems.FLUX_CORE));
		GantryBlockEntity e = t.getBlockEntity(g);
		ServerPlayerEntity p = player(t, new Vec3d(3.5, 1, .5));
		for (CountedIngredient c : GantryRecipe.find(t.getWorld(), SuitType.MK_2).total()) {
			int left = c.count();
			for (int i = 0; i < e.size() && left > 0; i++) if (e.getStack(i).isEmpty()) {
				ItemStack s = c.ingredient().getMatchingStacks()[0].copyWithCount(Math.min(left, c.ingredient().getMatchingStacks()[0].getMaxCount()));
				left -= s.getCount();
				e.setStack(i, s);
			}
		}
		e.onButton(p, SuitType.MK_85.ordinal());
		e.onButton(p, GantryBlockEntity.BUTTON_START);
		t.assertTrue(e.refusal() == GantryBlockEntity.Refusal.LOCKED, "locked suit was not refused: " + e.refusal());
		dev.orbitwright.research.ResearchState.get(p.server).unlock(p.server, p.getUuid(), SuitType.MK_2);
		e.onButton(p, SuitType.MK_2.ordinal());
		boolean[] started = {false}, reloaded = {false}, built = {false};
		eventually(t, () -> {
			if (!started[0]) {
				e.onButton(p, GantryBlockEntity.BUTTON_START);
				started[0] = e.status() == GantryBlockEntity.Status.RUNNING;
				t.assertTrue(started[0], "not started: " + e.refusal() + ", " + e.stored() + " SE");
				t.assertTrue(e.isEmpty(), "materials were not taken");
			}
			if (!reloaded[0] && e.totalProgress(0) > .5f) {                  // what a chunk save and load does
				NbtCompound nbt = e.createNbtWithIdentifyingData(t.getWorld().getRegistryManager());
				GantryBlockEntity copy = (GantryBlockEntity) net.minecraft.block.entity.BlockEntity.createFromNbt(e.getPos(), e.getCachedState(), nbt, t.getWorld().getRegistryManager());
				t.assertTrue(copy.status() == e.status() && copy.stage() == e.stage() && copy.totalProgress(0) == e.totalProgress(0) && copy.stored() == e.stored(), "progress lost in NBT");
				reloaded[0] = true;
			}
			if (!built[0]) {
				t.assertTrue(e.status() == GantryBlockEntity.Status.COMPLETE, e.status() + " " + e.stage() + " " + e.totalProgress(0));
				t.assertTrue(reloaded[0], "never saw the middle of the job");
				e.onButton(p, GantryBlockEntity.BUTTON_SUIT_UP);
				built[0] = true;
				t.assertTrue(Deployments.busy(p) && SuitLoadout.of(p).isEmpty(), "put on at once instead of piece by piece");
			}
			t.assertFalse(Deployments.busy(p), "still being dressed");
			t.assertTrue(SuitLoadout.of(p).suit() == SuitType.MK_2 && SuitLoadout.of(p).pieces().stream().noneMatch(ItemStack::isEmpty), "suit not worn: " + pieces(p) + " pieces, gantry " + e.status() + ", pilot at " + p.getPos().subtract(Vec3d.ofBottomCenter(e.getPos())) + ", inventory " + p.getInventory().isEmpty());
			leave(p);
		});
	}

	/** The MK 1: no machine makes it, scrap and a hammer do. */
	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 3000)
	public void forgeMakesMk1(TestContext t) {
		BlockPos at = new BlockPos(3, 1, 4), g = new BlockPos(3, 1, 12);
		machine(t, at, ModBlocks.FORGE_ANVIL);
		ForgeBlockEntity f = t.getBlockEntity(at);
		ServerPlayerEntity p = player(t, new Vec3d(3.5, 1, 2.6));
		p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new ItemStack(ModItems.FORGING_HAMMER));
		Runnable blow = () -> {
			if (p.getItemCooldownManager().isCoolingDown(ModItems.FORGING_HAMMER) || f.cooling() > 0) return;
			float[] s = f.spot();
			if (!f.loaded() || f.heat() < .75f) {
				if (f.loaded() && f.heat() >= ForgeBlockEntity.COLD && f.blows() > 0) f.turn(p);
				else f.use(p, true, f.at(s[0], f.top(), s[1]));
			}
			if (f.loaded() && f.heat() >= ForgeBlockEntity.COLD) f.strike(p, f.at(s[0], f.top(), s[1]));
		};
		f.use(p, true, f.at(0, 1, 0));
		t.assertFalse(f.loaded(), "started without scrap");
		for (SuitSlot s : SuitSlot.VALUES) for (CountedIngredient c : ForgeBlockEntity.needs(t.getWorld(), s)) p.getInventory().offerOrDrop(c.display().copyWithCount(c.count()));
		t.assertTrue(p.getInventory().count(ModItems.SCRAP_METAL) == 52, "scrap for the whole suit: " + p.getInventory().count(ModItems.SCRAP_METAL));
		int found = 0;                                                      // old mines have some lying around
		var mine = p.server.getReloadableRegistries().getLootTable(net.minecraft.loot.LootTables.ABANDONED_MINESHAFT_CHEST);
		for (int i = 0; i < 30; i++) for (ItemStack s : mine.generateLoot(new net.minecraft.loot.context.LootContextParameterSet.Builder(t.getWorld()).add(net.minecraft.loot.context.LootContextParameters.ORIGIN, p.getPos()).build(net.minecraft.loot.context.LootContextTypes.CHEST))) if (s.isOf(ModItems.SCRAP_METAL)) found += s.getCount();
		t.assertTrue(found > 60, "scrap in 30 mineshaft chests: " + found);
		var entry = p.server.getAdvancementLoader().get(Orbitwright.id("mk_1"));
		boolean[] reloaded = {false};
		eventually(t, () -> {
			p.getItemCooldownManager().update();                              // nobody ticks a player without a connection
			if (!p.getAdvancementTracker().getProgress(entry).isDone()) blow.run();
			if (!reloaded[0] && f.blows() == 5) {
				NbtCompound nbt = f.createNbtWithIdentifyingData(t.getWorld().getRegistryManager());
				ForgeBlockEntity copy = (ForgeBlockEntity) net.minecraft.block.entity.BlockEntity.createFromNbt(f.getPos(), f.getCachedState(), nbt, t.getWorld().getRegistryManager());
				t.assertTrue(copy.slot() == f.slot() && copy.loaded() && copy.blows() == 5 && copy.progress() == f.progress() && copy.heat() == f.heat(), "work lost in NBT");
				reloaded[0] = true;
			}
			t.assertTrue(p.getAdvancementTracker().getProgress(entry).isDone(), "not forged yet: " + f.slot() + " " + f.progress());
			for (SuitSlot s : SuitSlot.VALUES) t.assertTrue(p.getInventory().count(ModItems.piece(SuitType.MK_1, s)) == 1, "no " + s);
			t.assertTrue(reloaded[0] && p.getInventory().count(ModItems.SCRAP_METAL) == 0, "scrap left: " + p.getInventory().count(ModItems.SCRAP_METAL));
			leave(p);
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 100)
	public void breakingGantryLeavesNothing(TestContext t) {
		BlockPos g = new BlockPos(3, 1, 4);
		gantry(t, g);
		((GantryBlockEntity) t.getBlockEntity(g)).setStack(0, new ItemStack(ModItems.FLUX_CORE));
		t.getWorld().breakBlock(GantryBlock.partPos(t.getAbsolutePos(g), Direction.NORTH, 0, 0, 0), true);
		eventually(t, () -> {
			for (int[] q : GantryBlock.parts()) t.assertFalse(t.getWorld().getBlockState(GantryBlock.partPos(t.getAbsolutePos(g), Direction.NORTH, q[0], q[1], q[2])).isOf(ModBlocks.GANTRY), "part left over");
			t.expectItem(ModItems.FLUX_CORE);
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 400)
	public void chargingStationKeepsAndChargesSuit(TestContext t) {
		BlockPos st = new BlockPos(4, 1, 4), gen = new BlockPos(5, 1, 4);
		machine(t, st, ModBlocks.CHARGING_STATION);
		machine(t, gen, ModBlocks.GENERATOR);
		((GeneratorBlockEntity) t.getBlockEntity(gen)).setStack(0, new ItemStack(ModItems.FLUX_CORE));
		ServerPlayerEntity p = player(t, new Vec3d(4.5, 1, 2));
		for (SuitSlot s : SuitSlot.VALUES) SuitManager.equip(p, s, new ItemStack(ModItems.piece(SuitType.MK_3, s)));
		ChargingStationBlockEntity e = t.getBlockEntity(st);
		t.assertTrue(e.interact(p), "not docked");
		t.assertTrue(SuitLoadout.of(p).isEmpty(), "still worn");
		int[] first = {-1};
		eventually(t, () -> {
			int now = e.heldPiece(SuitSlot.CHEST).getOrDefault(dev.orbitwright.registry.ModComponents.ENERGY, 0);
			if (first[0] < 0) first[0] = now;
			t.assertTrue(now > first[0] + 1000, "charge " + first[0] + " > " + now);
			e.interact(p);
			t.assertTrue(SuitLoadout.of(p).suit() == SuitType.MK_3, "not handed back");
			leave(p);
		});
	}

	/** Key presses of a pilot as the server sees them: take off, fire, hit, use energy. */
	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 300)
	public void pulsarHitsAndFlightStarts(TestContext t) {
		for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) t.setBlockState(new BlockPos(x, 0, z), Blocks.STONE);
		ServerPlayerEntity p = player(t, new Vec3d(4.5, 1, 1));
		for (SuitSlot s : SuitSlot.VALUES) {
			ItemStack i = new ItemStack(ModItems.piece(SuitType.MK_3, s));
			if (s == SuitSlot.CHEST) i.set(dev.orbitwright.registry.ModComponents.ENERGY, 100_000);
			SuitManager.equip(p, s, i);
		}
		HuskEntity husk = t.spawnMob(EntityType.HUSK, new Vec3d(4.5, 1, 6.5));
		husk.setAiDisabled(true);
		float hp = husk.getHealth();
		t.runAtTick(10, () -> SuitManager.handleAction(p, SuitAction.PULSAR_RIGHT, true, 0));
		t.runAtTick(11, () -> SuitManager.handleAction(p, SuitAction.PULSAR_RIGHT, false, 0));
		int[] least = {100_000};                                               // the reactor refills quickly, so watch the lowest charge
		t.runAtEveryTick(() -> {
			if (!SuitLoadout.of(p).isEmpty() && p.age > 9) least[0] = Math.min(least[0], SuitManager.energy(p));
		});
		t.runAtTick(60, () -> {
			t.assertTrue(((LivingEntity) husk).getHealth() < hp, "pulsar missed");
			t.assertTrue(least[0] < 100_000, "no energy used");
			SuitManager.handleAction(p, SuitAction.FLIGHT_ON, true, 0);
			t.assertTrue(SuitFlag.FLYING.on(p), "no take-off");
			SuitManager.handleAction(p, SuitAction.FLIGHT_OFF, true, 0);
			t.assertFalse(SuitFlag.FLYING.on(p), "still flying");
			leave(p);
			t.complete();
		});
	}

	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 200)
	public void spaceIsAboveTheOverworld(TestContext t) {
		ServerPlayerEntity bare = player(t, new Vec3d(4.5, 1, 1)), pilot = player(t, new Vec3d(2.5, 1, 1));
		for (SuitSlot s : SuitSlot.VALUES) {
			ItemStack i = new ItemStack(ModItems.piece(SuitType.MK_3, s));
			if (s == SuitSlot.CHEST) i.set(dev.orbitwright.registry.ModComponents.ENERGY, 100_000);
			SuitManager.equip(pilot, s, i);
		}
		double weight = bare.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_GRAVITY);
		for (ServerPlayerEntity p : new ServerPlayerEntity[]{bare, pilot}) p.networkHandler.requestTeleport(p.getX(), OwConfig.spaceAltitude() + 200, p.getZ(), 0, 0);
		eventually(t, () -> {
			t.assertTrue(Space.contains(bare) && Space.contains(pilot), "not in space");
			t.assertTrue(bare.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_GRAVITY) < weight * .1, "still heavy");
			t.assertTrue(bare.getAir() < 100, "air does not run out: " + bare.getAir());
			t.assertTrue(pilot.getAir() == pilot.getMaxAir(), "the suit leaks");
			t.assertTrue(PlanetMap.charted(bare) && PlanetMap.charted(pilot), "no map of the planet");
			leave(bare);
			leave(pilot);
		});
	}

	private static int pieces(ServerPlayerEntity p) {
		return (int) SuitLoadout.of(p).pieces().stream().filter(i -> !i.isEmpty()).count();
	}

	private static List<ItemStack> suit(SuitType type) {
		List<ItemStack> l = new ArrayList<>();
		for (SuitSlot s : SuitSlot.VALUES) l.add(new ItemStack(ModItems.piece(type, s)));
		return l;
	}

	/** Leaving the server in the middle of a sequence: the suit is there after coming back. */
	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 200)
	public void leavingWhileSuitingUpLosesNothing(TestContext t) {
		for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) t.setBlockState(new BlockPos(x, 0, z), Blocks.STONE);
		ServerPlayerEntity p = player(t, new Vec3d(4.5, 1, 4.5));
		t.runAtTick(10, () -> Deployments.fromHand(p, suit(SuitType.MK_5)));
		t.runAtTick(60, () -> {
			t.assertTrue(Deployments.busy(p) && pieces(p) < 6, "no sequence: " + pieces(p));
			leave(p);
			ServerPlayerEntity again = join(t, p.getGameProfile());
			t.runAtTick(70, () -> {
				t.assertTrue(pieces(again) == 6 && !Deployments.busy(again), pieces(again) + " of 6 pieces after coming back, busy " + Deployments.busy(again) + ", age " + again.age + ", inventory " + again.getInventory().isEmpty());
				leave(again);
				t.complete();
			});
		});
	}

	/** Hit in the middle of it: everything closes at once. Killed in the middle of it: nothing vanishes. */
	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 200)
	public void dangerWhileSuitingUp(TestContext t) {
		for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) t.setBlockState(new BlockPos(x, 0, z), Blocks.STONE);
		ServerPlayerEntity hit = player(t, new Vec3d(2.5, 1, 2.5)), killed = player(t, new Vec3d(6.5, 1, 6.5));
		t.runAtTick(70, () -> {                                                // new players cannot be hurt for the first three seconds
			Deployments.fromHand(hit, suit(SuitType.MK_5));
			Deployments.fromHand(killed, suit(SuitType.MK_5));
		});
		t.runAtTick(100, () -> {
			hit.damage(t.getWorld().getDamageSources().mobAttack(t.spawnMob(EntityType.HUSK, new Vec3d(1.5, 1, 6.5))), 1);
			t.assertTrue(pieces(hit) == 6, "hit: " + pieces(hit) + " of 6");
			killed.kill();
		});
		t.runAtTick(110, () -> {
			int around = t.getWorld().getEntitiesByClass(net.minecraft.entity.ItemEntity.class, killed.getBoundingBox().expand(12), i -> i.getStack().getItem() instanceof dev.orbitwright.item.SuitPieceItem).size();
			t.assertTrue(around + pieces(killed) == 6, "killed: " + around + " on the ground, " + pieces(killed) + " kept");
			leave(hit);
			leave(killed);
			t.complete();
		});
	}

	/** The worlds beyond exist on a server, with ground, buildings and air where they belong. */
	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 600)
	public void moonOnTheServer(TestContext t) {
		ServerWorld moon = t.getWorld().getServer().getWorld(Voyage.MOON), deep = t.getWorld().getServer().getWorld(Voyage.DEEP);
		t.assertTrue(moon != null && deep != null, "no Moon");
		LunarTerrain land = LunarScanner.terrain(moon);
		int x = 200, z = -300, top = moon.getChunk(new BlockPos(x, 0, z)).sampleHeightmap(net.minecraft.world.Heightmap.Type.WORLD_SURFACE, x, z), want = (int) Math.floor(land.height(x, z));
		t.assertTrue(top >= want && top < want + 9, "ground at " + top + " instead of " + want);
		ServerPlayerEntity p = player(t, new Vec3d(4.5, 1, 1));
		Vec3d at = Voyage.point(.5);
		p.teleport(deep, at.x, at.y, at.z, 0, 0);
		boolean[] moved = {false};
		eventually(t, () -> {
			if (!moved[0]) {
				t.assertTrue(Space.zone(p) == Space.Zone.DEEP && p.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_GRAVITY) == 0, "not weightless on the way");
				p.teleport(moon, x + .5, want + 12, z + .5, 0, 0);
				moved[0] = true;
			}
			t.assertTrue(Space.zone(p) == Space.Zone.MOON && Math.abs(p.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_GRAVITY) / .08 - .1655) < .01, "wrong weight on the Moon");
			t.assertTrue(p.getAir() < p.getMaxAir(), "air on the Moon");
			leave(p);
		});
	}

	/** A stored suit is saved with its bay, comes to its owner on a word and to nobody else. */
	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 600)
	public void multiverseOnTheServer(TestContext t) {
		var server = t.getWorld().getServer();
		for (Earth e : Earth.ALL) {
			ServerWorld w = server.getWorld(e.world());
			t.assertTrue(w != null, "no world for " + e.designation);
			if (!e.alternate()) continue;
			int y = w.getChunk(12, 12).sampleHeightmap(net.minecraft.world.Heightmap.Type.WORLD_SURFACE, 4, 4);
			t.assertTrue(y > -40 && y < 380, e.designation + " has no ground: " + y);
		}
		int projects = server.getRecipeManager().listAllOfType(dev.orbitwright.registry.ModRecipes.STRATEGIC).size();
		t.assertTrue(projects == 10, projects + " projects");
		Multiverse m = Multiverse.get(server);
		m.reset(server);
		// on an Earth where nobody is, so that its weather does not get into the other tests
		Incursion i = m.start(Earth.PRISMA, Phase.CRITICAL, Earth.CINDER);
		t.assertTrue(i != null && m.start(Earth.PRISMA, Phase.ANOMALIES, null) == null, "one incursion, and no second one");
		for (int k = 0; k < 500; k++) i.advance(.2f);
		NbtCompound n = m.writeNbt(new NbtCompound(), server.getRegistryManager());
		Multiverse back = Multiverse.fromNbt(n, server.getRegistryManager());
		Incursion j = back.incursion(Earth.PRISMA);
		t.assertTrue(j != null && j.phase() == Phase.CRITICAL && j.target == Earth.CINDER && j.seed == i.seed && j.ticks() == i.ticks() && j.length() == i.length() && Math.abs(j.stability() - i.stability()) < .01, "an incursion is not saved as it was");
		m.end(i, Outcome.PREVENTED);
		t.assertTrue(!i.running(), "resolving");
		m.reset(server);
		t.assertTrue(m.incursions().isEmpty(), "reset");
		var d = server.getCommandManager().getDispatcher();
		t.assertTrue(d.getRoot().getChild("incursion") != null, "no /incursion");
		t.complete();
	}

	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 700)
	public void storedSuitComesToItsOwner(TestContext t) {
		for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) t.setBlockState(new BlockPos(x, 0, z), Blocks.STONE);
		BlockPos at = new BlockPos(1, 1, 6);
		for (int i = 0; i < 3; i++) t.getWorld().setBlockState(t.getAbsolutePos(at.up(i)), ModBlocks.ARMOR_BAY.getDefaultState().with(dev.orbitwright.block.ArmorBayBlock.FACING, Direction.NORTH).with(dev.orbitwright.block.ArmorBayBlock.PART, i), Block.NOTIFY_LISTENERS);
		var bay = (dev.orbitwright.block.entity.ArmorBayBlockEntity) t.getBlockEntity(at);
		ServerPlayerEntity owner = player(t, new Vec3d(4.5, 1, 2.5)), other = player(t, new Vec3d(6.5, 1, 1.5));
		bay.claim(owner);
		bay.insert(100_000);
		for (ItemStack s : suit(SuitType.MK_3)) bay.putPiece(((dev.orbitwright.item.SuitPieceItem) s.getItem()).slot, s);
		NbtCompound nbt = bay.createNbtWithIdentifyingData(t.getWorld().getRegistryManager());
		var copy = (dev.orbitwright.block.entity.ArmorBayBlockEntity) net.minecraft.block.entity.BlockEntity.createFromNbt(bay.getPos(), bay.getCachedState(), nbt, t.getWorld().getRegistryManager());
		t.assertTrue(copy.suit() == SuitType.MK_3 && copy.mask() == 63 && owner.getUuid().equals(copy.owner()) && copy.charge() == bay.charge(), "lost in NBT: " + copy.suit() + " " + copy.mask() + " " + copy.owner());
		var call = dev.orbitwright.jim.Order.parse("Jim, call MK 3");
		boolean[] called = {false};
		eventually(t, () -> {
			if (!called[0]) {
				t.assertTrue(owner.age > 20 && bay.mask() == 63, "bay " + bay.mask());
				dev.orbitwright.jim.Jim.hear(other, call);
				t.assertTrue(!Deployments.busy(other) && bay.mask() == 63, "came to a stranger");
				dev.orbitwright.jim.Jim.next = dev.orbitwright.cinema.Deployment.Kind.PREHENSILE;
				owner.setOnGround(true);                                          // nobody moves this player, so the game does not find out by itself
				dev.orbitwright.jim.Jim.hear(owner, call);
				t.assertTrue(Deployments.busy(owner) && bay.mask() == 0, "did not start");
				called[0] = true;
			}
			t.assertTrue(pieces(owner) == 6 && !Deployments.busy(owner), pieces(owner) + " of 6");
			t.assertTrue(pieces(other) == 0, "the other one wears something");
			leave(owner);
			leave(other);
		});
	}

	/** The shuttle comes down without a pilot, protects its crew and takes all of it from world to world. */
	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 500)
	public void shuttleOnTheServer(TestContext t) {
		for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) t.setBlockState(new BlockPos(x, 0, z), Blocks.STONE);
		var ship = new dev.orbitwright.entity.StarshipEntity(t.getWorld(), t.getAbsolute(new Vec3d(4, 6, 4)), 0, null);
		t.getWorld().spawnEntity(ship);
		ServerPlayerEntity pilot = player(t, new Vec3d(1, 1, 1)), guest = player(t, new Vec3d(7, 1, 1));
		int[] step = {0};
		eventually(t, () -> {
			if (step[0] == 0) {
				t.assertTrue(ship.landed() && Math.abs(ship.getY() - t.getAbsolute(new Vec3d(0, 1, 0)).y) < .1 && pilot.age > 70, "still at " + ship.getY());
				t.assertTrue(pilot.startRiding(ship) && guest.startRiding(ship) && ship.pilot() == pilot, "not aboard");
				pilot.setAir(20);
				step[0] = 1;
			}
			if (step[0] == 1) {
				t.assertTrue(pilot.getAir() == pilot.getMaxAir(), "air " + pilot.getAir());
				t.assertFalse(guest.damage(t.getWorld().getDamageSources().fall(), 5), "hurt aboard");
				var there = ship.travel(t.getWorld().getServer().getWorld(Voyage.DEEP), Voyage.point(.3), Vec3d.ZERO, 0, 0);
				t.assertTrue(there != ship && ship.isRemoved() && there.getPassengerList().equals(java.util.List.of(pilot, guest)) && Space.zone(pilot) == Space.Zone.DEEP, "crew " + there.getPassengerList());
				step[0] = 2;
			}
			var now = dev.orbitwright.entity.StarshipEntity.of(pilot);
			t.assertTrue(now != null && now.age > 20 && now == dev.orbitwright.entity.StarshipEntity.of(guest), "ship " + now);
			t.assertTrue(pilot.getHealth() == pilot.getMaxHealth() && guest.getAir() == guest.getMaxAir(), "the void got in");
			leave(pilot);
			leave(guest);
			now.discard();
		});
	}

	/** Whoever steps out leaves the suit standing: it keeps its charge without gaining any, obeys only its owner and outlives a logout half way in. */
	@GameTest(templateName = EMPTY_STRUCTURE, tickLimit = 900)
	public void suitStandsByItself(TestContext t) {
		for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) t.setBlockState(new BlockPos(x, 0, z), Blocks.STONE);
		GameProfile who = new GameProfile(UUID.randomUUID(), "stander" + t.getWorld().random.nextInt(9999));
		ServerPlayerEntity[] owner = {join(t, who)};
		Vec3d at = t.getAbsolute(new Vec3d(4.5, 1, 4.5));
		owner[0].networkHandler.requestTeleport(at.x, at.y, at.z, 0, 0);
		ServerPlayerEntity other = player(t, new Vec3d(1.5, 1, 1.5));
		int[] step = {0}, since = {0}, charge = {0};
		dev.orbitwright.entity.StandingSuitEntity[] e = {null};
		eventually(t, () -> {
			ServerPlayerEntity p = owner[0];
			if (step[0] == 0) {
				t.assertTrue(p.age > 20, "waiting");
				List<ItemStack> l = suit(SuitType.MK_3);
				for (ItemStack s : l) s.set(dev.orbitwright.registry.ModComponents.ENERGY, 1000);
				SuitManager.setLoadout(p, new SuitLoadout(l));
				p.setOnGround(true);
				t.assertTrue(Deployments.stepOut(p), "cannot step out");
				t.assertTrue(pieces(p) == 0, "still worn");
				e[0] = standing(t, p);
				t.assertTrue(e[0] != null, "no suit stands there");
				charge[0] = e[0].pieces().stream().mapToInt(dev.orbitwright.item.SuitPieceItem::energy).sum();
				step[0] = 1;
			}
			if (step[0] == 1) {
				t.assertTrue(!Deployments.busy(p) && e[0].age > 160, "stepping out " + e[0].age);
				int now = e[0].pieces().stream().mapToInt(dev.orbitwright.item.SuitPieceItem::energy).sum();
				t.assertTrue(now == charge[0] && now > 0, "charge went from " + charge[0] + " to " + now);
				e[0].interact(other, net.minecraft.util.Hand.MAIN_HAND);
				t.assertTrue(!Deployments.busy(other) && !e[0].isRemoved(), "opened for a stranger");
				NbtCompound nbt = new NbtCompound();
				t.assertTrue(e[0].saveNbt(nbt), "not saved");
				var copy = (dev.orbitwright.entity.StandingSuitEntity) EntityType.getEntityFromNbt(nbt, t.getWorld()).orElseThrow();
				t.assertTrue(copy.suit() == SuitType.MK_3 && copy.belongsTo(p) && !copy.belongsTo(other) && copy.pieces().stream().filter(i -> !i.isEmpty()).count() == 6 && copy.charge() == e[0].charge(), "lost in NBT");
				e[0].interact(p, net.minecraft.util.Hand.MAIN_HAND);
				t.assertTrue(Deployments.busy(p) && e[0].isRemoved(), "does not open for its owner");
				since[0] = p.age;
				step[0] = 2;
			}
			if (step[0] == 2) {
				t.assertTrue(p.age > since[0] + 12, "climbing in");
				leave(p);                                                      // the connection breaks half way
				owner[0] = join(t, who);
				step[0] = 3;
			}
			p = owner[0];
			t.assertTrue(p.age > 20 && !Deployments.busy(p), "back again");
			var again = standing(t, p);
			long all = pieces(p) + p.getInventory().main.stream().filter(i -> i.getItem() instanceof dev.orbitwright.item.SuitPieceItem).count() + (again == null ? 0 : again.pieces().stream().filter(i -> !i.isEmpty()).count());
			t.assertTrue(all == 6, all + " components after coming back");
			if (again != null) again.discard();
			leave(p);
			leave(other);
		});
	}

	private static dev.orbitwright.entity.StandingSuitEntity standing(TestContext t, ServerPlayerEntity owner) {
		return t.getWorld().getEntitiesByClass(dev.orbitwright.entity.StandingSuitEntity.class, new net.minecraft.util.math.Box(t.getAbsolutePos(BlockPos.ORIGIN)).expand(12), x -> x.belongsTo(owner)).stream().findFirst().orElse(null);
	}
}
