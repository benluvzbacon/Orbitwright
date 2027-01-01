package dev.orbitwright.client.gfx;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.orbitwright.Orbitwright;
import dev.orbitwright.client.horizon.Horizon;
import dev.orbitwright.client.space.SpaceView;
import dev.orbitwright.config.OwConfig;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.resource.ResourceFactory;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.*;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.EnumMap;
import java.util.Map;

/**
 * Light, shadows, water, clouds and air of the mod. The game keeps drawing its world; while it does, its shader programs are
 * exchanged for ones that know the sun, its picture can hold light brighter than white, and at the end the air and the
 * glow are added and everything is brought back to what a screen can show.
 */
public final class Pipeline {
	/** What the game wants to draw. */
	public enum Kind {
		SOLID("terrain_solid", "terrain_low", true), MIPPED("terrain_mipped", "terrain_low_mipped", true), CUTOUT("terrain_cutout", "terrain_low_cutout", true), WATER("terrain_translucent", "terrain_low_translucent", true),
		ENTITY("entity_lit", null, false), PLAIN("entity_plain", null, false), METAL("entity_metal", null, false), GLOW("entity_glow", null, false), BEAM("entity_glow", null, true),
		CAST_BLOCK("caster", null, true), CAST("caster", null, false);

		final String name, low;
		final VertexFormat format;

		Kind(String name, String low, boolean block) {
			this.name = name;
			this.low = low;
			format = block ? VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL : VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL;
		}
	}

	private static final Map<Kind, ShaderProgram> programs = new EnumMap<>(Kind.class);
	private static boolean loaded, broken, lowLoaded;
	private static boolean active, drawing, deep, stale = true;
	public static int frames;

	private static final boolean SODIUM = FabricLoader.getInstance().isModLoaded("sodium"), IRIS = FabricLoader.getInstance().isModLoaded("iris");

	/** Switched on, and nothing else in charge of the shaders? */
	public static boolean wanted() {
		return OwConfig.get().graphics.shaders > 0 && !broken && !iris();
	}

	/** Is this picture made with the light of the mod? */
	public static boolean active() {
		return active;
	}

	/** Are blocks and creatures lit by it as well? Another renderer of the terrain has shaders of its own. */
	public static boolean lights() {
		return active && !SODIUM;
	}

	private static boolean iris() {
		if (!IRIS) return false;
		try {
			Object api = Class.forName("net.irisshaders.iris.api.v0.IrisApi").getMethod("getInstance").invoke(null);
			return (boolean) api.getClass().getMethod("isShaderPackInUse").invoke(api);
		} catch (ReflectiveOperationException e) {
			return true;
		}
	}

	// ------------------------------------------------------------------ programs

	public static void reload() {
		programs.values().forEach(ShaderProgram::close);
		programs.clear();
		loaded = broken = false;
		Program.reload();
		Frame.reload();
		Clouds.reload();
		Materials.reload();
	}

	/** The game looks for core shaders in its own namespace only; these names lead to the mod's. */
	private static ResourceFactory files() {
		ResourceFactory all = MinecraftClient.getInstance().getResourceManager();
		return id -> all.getResource(id.getPath().startsWith("shaders/core/ow_") ? Orbitwright.id("shaders/core/" + id.getPath().substring("shaders/core/ow_".length())) : id);
	}

	private static boolean load() {
		boolean low = OwConfig.get().graphics.shaders == 1;
		if (loaded && low == lowLoaded) return true;
		programs.values().forEach(ShaderProgram::close);
		programs.clear();
		lowLoaded = low;
		try {
			ResourceFactory files = files();
			for (Kind k : Kind.values()) {
				ShaderProgram p = new ShaderProgram(files, "ow_" + (low && k.low != null ? k.low : k.name), k.format);
				Frame.attach(p.getGlRef());
				programs.put(k, p);
			}
			loaded = true;
		} catch (IOException | RuntimeException e) {
			broken = true;
			loaded = false;
			Orbitwright.LOGGER.error("The light of the mod does not work on this computer; the game's own is used. {}", e.toString());
		}
		return loaded;
	}

	/** Which program to draw with; the game's own when the mod does not interfere. */
	public static ShaderProgram swap(Kind kind, ShaderProgram own) {
		if (ShadowMap.drawing()) return programs.getOrDefault(kind.format == VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL ? Kind.CAST_BLOCK : Kind.CAST, own);
		if (!drawing || SODIUM && kind != Kind.GLOW && kind != Kind.BEAM) return own;
		return programs.getOrDefault(kind, own);
	}

	/** Can plates be drawn with their real gloss? Not in menus, where the light is painted on. */
	public static boolean metal() {
		return drawing && !SODIUM || ShadowMap.drawing();
	}

	/** Are shadows being drawn? Then only shapes count. */
	public static boolean casting() {
		return ShadowMap.drawing();
	}

	public static ShaderProgram metalProgram() {
		return programs.get(ShadowMap.drawing() ? Kind.CAST : Kind.METAL);
	}

	// ------------------------------------------------------------------ picture of the game

	/** The game has made its picture anew. */
	public static void stale() {
		stale = true;
	}

	/** Lets the picture of the game hold colours brighter than white, or puts it back. */
	private static void depth(boolean want) {
		if (deep == want && !stale) return;
		stale = false;
		if (!want && !deep) return;
		deep = want;
		Framebuffer f = MinecraftClient.getInstance().getFramebuffer();
		Gl.edit(GL11.GL_TEXTURE_2D, f.getColorAttachment());
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, want ? GL30.GL_RGBA16F : GL11.GL_RGBA8, f.textureWidth, f.textureHeight, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
		Gl.doneEditing();
	}

	/** Copy of what has been drawn so far; until the next one it shows the picture before this one, which is what metal mirrors. */
	static final Target SCENE = new Target(true, true, GL30.GL_RGBA16F);
	/** The finished picture with the hand in it. */
	private static final Target WHOLE = new Target(false, true, GL30.GL_RGBA16F);
	private static int copied = -9;

	/** Is there a picture that can be mirrored? */
	static boolean mirrors() {
		return frames - copied <= 2;
	}

	static {
		SCENE.depthFormat = GL11.GL_DEPTH_COMPONENT;                              // must be the same as the game's to be copied
	}

	private static void copy(int what) {
		Framebuffer f = MinecraftClient.getInstance().getFramebuffer();
		SCENE.size(f.textureWidth, f.textureHeight);
		SCENE.copy(f.fbo, f.textureWidth, f.textureHeight, what);
		copied = frames;
		Gl.main();
	}

	// ------------------------------------------------------------------ one picture

	/** Before anything of the world is drawn. */
	public static void begin(WorldRenderContext ctx) {
		MinecraftClient mc = MinecraftClient.getInstance();
		frames++;
		float delta = ctx.tickCounter().getTickDelta(false);
		boolean blind = ctx.camera().getFocusedEntity() instanceof LivingEntity e && (e.hasStatusEffect(StatusEffects.BLINDNESS) || e.hasStatusEffect(StatusEffects.DARKNESS));
		active = wanted() && load();
		depth(active);
		if (active) mc.getFramebuffer().beginWrite(true);
		Frame.aim(ctx.world(), delta);
		if (lights() && !blind) ShadowMap.update(ctx.world(), ctx.camera(), delta);
		else ShadowMap.drop();
		Frame.update(ctx.camera(), ctx.positionMatrix(), ctx.projectionMatrix(), delta);
		if (!active) return;
		Clouds.prepare();
		Materials.prepare();
		int white = Materials.white(), shade = Clouds.shadows();
		for (ShaderProgram p : programs.values()) {
			p.addSampler("Materials", Materials.texture());
			p.addSampler("ShadowMap", ShadowMap.ready() ? ShadowMap.texture() : white);
			p.addSampler("CloudShadow", shade);
			p.addSampler("Scene", SCENE.exists() ? SCENE.color() : white);
			p.addSampler("SceneDepth", SCENE.exists() ? SCENE.depthTexture : white);
		}
		mc.getEntityRenderDispatcher().setRenderShadows(!ShadowMap.ready());
		drawing = true;
	}

	private static final Program SKY = Program.screen("sky");

	/** Over the plain sky of the game, under its sun and stars. The caller goes on with its own settings. */
	public static void sky() {
		if (!active || Frame.place != Frame.Place.EARTH || !SKY.use()) return;
		Gl.flat(false);
		Gl.screen();
		Gl.restore();
		RenderSystem.enableBlend();
		RenderSystem.depthMask(false);
	}

	/** Settings with which the sky is left to the game. */
	public static void back() {
		RenderSystem.enableDepthTest();
		RenderSystem.setShaderColor(1, 1, 1, 1);
	}

	/** Water looks through itself at what has been drawn before it. */
	public static void beforeWater() {
		if (!drawing) return;
		copy(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
	}

	private static final Program VOLUME = Program.screen("volume");
	private static final int[] STEPS = {14, 24, 42, 64}, RAYS = {0, 8, 14, 24}, TURNS = {12, 16, 26, 40}, FAR = {6000, 10000, 17000, 26000};
	private static final Program BLEND = Program.screen("volume_blend"), AIR = Program.screen("volume_compose");
	private static final Target now = new Target(false, false, GL30.GL_RGBA16F, GL30.GL_RG32F);
	private static final Target[] past = {new Target(false, true, GL30.GL_RGBA16F, GL30.GL_RG32F), new Target(false, true, GL30.GL_RGBA16F, GL30.GL_RG32F)};
	private static int turn;
	private static boolean known;

	private static void scene(Program p) {
		boolean far = Horizon.grid().drawn();
		p.texture("SceneDepth", SCENE.depthTexture).texture("FarDepth", far ? dev.orbitwright.client.horizon.Grid.PICTURE.depthTexture : SCENE.depthTexture).set("HasFar", far ? 1f : 0f);
	}

	/** After the world, before the hand: clouds and beams of light. */
	public static void air() {
		if (!drawing || Frame.place != Frame.Place.EARTH) {
			known = false;
			return;
		}
		boolean clouds = Clouds.amount() > 0;
		if (!clouds && !ShadowMap.ready()) {
			known = false;
			return;
		}
		copy(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
		OwConfig.Graphics g = OwConfig.get().graphics;
		int part = g.cloudQuality == 0 ? 3 : 2, w = Math.max(1, SCENE.width / part), h = Math.max(1, SCENE.height / part);
		if (now.size(w, h)) known = false;
		for (Target t : past) if (t.size(w, h)) known = false;
		Gl.flat(false);
		Program p = VOLUME;
		now.bind();
		if (p.use()) {
			Clouds.textures(p);
			scene(p);
			p.set("Steps", STEPS[g.cloudQuality]).set("Rays", RAYS[g.volumetric]).set("Turns", TURNS[Math.min(3, g.tornado)]).set("Far", (float) FAR[g.cloudDistance]);
			p.texture("ShadowMap", ShadowMap.ready() ? ShadowMap.texture() : Materials.white());
			Gl.screen();
		}
		Target was = past[turn], next = past[turn = 1 - turn];
		next.bind();
		if (BLEND.use()) {
			BLEND.texture("Now", now.color[0]).texture("NowPlace", now.color[1]).texture("Before", was.color[0]).texture("BeforePlace", was.color[1]).set("Trust", known ? .90f : 0);
			Gl.screen();
		}
		known = true;
		Gl.main();
		if (AIR.use()) {
			scene(AIR);
			AIR.texture("Volume", next.color[0]).texture("VolumePlace", next.color[1]).texture("Scene", SCENE.color());
			Gl.screen();
		}
		Gl.restore();
		Gl.main();
	}

	private static final Program DOWN = Program.screen("bloom_down"), UP = Program.screen("bloom_up"), FINAL = Program.screen("final");
	private static final Target[] halves = new Target[6];
	private static float exposure = 1;

	static {
		for (int i = 0; i < halves.length; i++) halves[i] = new Target(false, true, GL30.GL_R11F_G11F_B10F);
	}

	/** After the hand: glow, and back to the colours of a screen. */
	public static void finish() {
		if (!drawing) return;
		drawing = false;
		MinecraftClient mc = MinecraftClient.getInstance();
		mc.getEntityRenderDispatcher().setRenderShadows(true);
		Framebuffer f = mc.getFramebuffer();
		WHOLE.size(f.textureWidth, f.textureHeight);
		WHOLE.copy(f.fbo, f.textureWidth, f.textureHeight, GL11.GL_COLOR_BUFFER_BIT);
		Gl.main();
		boolean bloom = OwConfig.get().graphics.bloom;
		Gl.flat(false);
		if (bloom) {
			int w = WHOLE.width, h = WHOLE.height, from = WHOLE.color();
			for (int i = 0; i < halves.length; i++) {
				halves[i].size(w = Math.max(1, w / 2), h = Math.max(1, h / 2));
				halves[i].bind();
				if (!DOWN.use()) break;
				DOWN.texture("Source", from).set("First", i == 0 ? 1f : 0f);
				Gl.screen();
				from = halves[i].color();
			}
			RenderSystem.enableBlend();
			RenderSystem.blendFunc(GL11.GL_ONE, GL11.GL_ONE);
			for (int i = halves.length - 1; i > 0; i--) {
				halves[i - 1].bind();
				if (!UP.use()) break;
				UP.texture("Source", halves[i].color()).set("Much", .82f);
				Gl.screen();
			}
			RenderSystem.disableBlend();
		}
		Gl.main();
		if (FINAL.use()) {
			FINAL.texture("Scene", WHOLE.color()).texture("Bloom", bloom && halves[0].exists() ? halves[0].color() : Materials.black()).set("Strength", bloom ? .085f : 0).set("Exposure", exposure()).set("Vivid", Frame.place == Frame.Place.OTHER ? 0f : 1f);
			Gl.screen();
		}
		Gl.restore();
		Gl.main();
	}

	private static float exposure() {
		boolean under = MinecraftClient.getInstance().gameRenderer.getCamera().getSubmersionType() == CameraSubmersionType.WATER;
		float night = Frame.place == Frame.Place.EARTH ? 1 - Frame.dayness : 0, want = (Frame.place == Frame.Place.OTHER ? 1 : .66f * (1 + .95f * night * (1 - SpaceView.dark())) * (1 + .7f * (1 - Frame.eye()))) * (under ? 1.15f : 1);
		exposure += (want - exposure) * .06f;
		return exposure * (float) OwConfig.get().graphics.exposure;
	}

	private Pipeline() {}
}
