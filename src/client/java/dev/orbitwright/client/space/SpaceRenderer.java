package dev.orbitwright.client.space;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.orbitwright.Orbitwright;
import dev.orbitwright.space.Cosmos;
import dev.orbitwright.space.Voyage;
import net.fabricmc.fabric.api.client.rendering.v1.DimensionRenderingRegistry;
import net.minecraft.client.render.DimensionEffects;
import net.minecraft.registry.RegistryKey;
import net.minecraft.world.World;
import dev.orbitwright.client.gfx.Pipeline;
import dev.orbitwright.client.horizon.Horizon;
import dev.orbitwright.client.mixin.WorldRendererAccessor;
import dev.orbitwright.space.Cosmos;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.Random;

import static dev.orbitwright.space.Cosmos.smooth;

/** Draws what {@link SpaceView} has placed: the black sky with its stars, the sun, the Moon and the Earth, behind everything else. */
public final class SpaceRenderer {
	private static final float SUN = .021f;

	private static final Identifier GLOW = Orbitwright.id("textures/misc/glow.png");

	private static VertexBuffer stars, bright;
	/** Water and clouds of this frame were drawn before the map covered them, so the game must not draw them again. */
	private static boolean early, inside;

	public static void init() {
		SpaceShaders.init();
		Luna.init();
		for (RegistryKey<World> key : List.of(Voyage.DEEP, Voyage.MOON)) {
			DimensionRenderingRegistry.registerSkyRenderer(key, ctx -> sky(ctx.positionMatrix(), ctx.projectionMatrix(), ctx.tickCounter().getTickDelta(false)));
			DimensionRenderingRegistry.registerDimensionEffects(key.getValue(), new Vacuum());
		}
		WorldRenderEvents.START.register(ctx -> {
			early = false;
			Horizon.update(ctx.camera().getPos());
			SpaceView.update(ctx.camera(), ctx.tickCounter().getTickDelta(false));
			OtherEarths.update(ctx.world(), ctx.tickCounter().getTickDelta(false));
			Pipeline.begin(ctx);
		});
		WorldRenderEvents.BEFORE_ENTITIES.register(SpaceRenderer::cover);
		WorldRenderEvents.END.register(ctx -> Pipeline.air());
	}

	/** No clouds, no fog, no glow at the horizon. */
	private static final class Vacuum extends DimensionEffects {
		Vacuum() {
			super(Float.NaN, false, SkyType.NONE, false, false);
		}

		@Override
		public Vec3d adjustFogColor(Vec3d color, float sunHeight) {
			return Vec3d.ZERO;
		}

		@Override
		public boolean useThickFog(int x, int z) {
			return false;
		}
	}

	/** Is this terrain layer hidden (or already drawn) in this frame? */
	public static boolean skips(RenderLayer layer) {
		if (SpaceView.mode == SpaceView.Mode.DEEP || SpaceView.mode == SpaceView.Mode.MOON) return SpaceView.hide;
		return !inside && (SpaceView.melt >= 1 || early && layer == RenderLayer.getTranslucent());
	}

	public static boolean skipsClouds() {
		return !inside && (SpaceView.melt >= 1 || early);
	}

	public static boolean skipsWeather() {
		return SpaceView.open > .5f;
	}

	/** Pushes the fog that hides distant terrain out of the way. */
	public static void openFog() {
		float open = SpaceView.mode == SpaceView.Mode.DEEP || SpaceView.mode == SpaceView.Mode.MOON ? 1 : SpaceView.open, land = SpaceView.mode == SpaceView.Mode.ORBIT ? Horizon.grid().presence() : 0;
		if (land > 0) {
			// real blocks fade no more than the land behind them does
			RenderSystem.setShaderFogStart(MathHelper.lerp(land, RenderSystem.getShaderFogStart(), 0));
			RenderSystem.setShaderFogEnd(MathHelper.lerp(land * land, RenderSystem.getShaderFogEnd(), 7000));
			RenderSystem.setShaderFogShape(net.minecraft.client.render.FogShape.SPHERE);
		}
		if (open <= 0) return;
		float k = 1 / (1 - .98f * open);
		RenderSystem.setShaderFogStart(RenderSystem.getShaderFogStart() * k);
		RenderSystem.setShaderFogEnd(RenderSystem.getShaderFogEnd() * k);
	}

	// ------------------------------------------------------------------ sky

	public static void sky(Matrix4f view, Matrix4f projection, float delta) {
		ClientWorld world = MinecraftClient.getInstance().world;
		cosmos(world, view, projection, delta);
		land();
		// the globe comes in over the land, so that at no moment the stars shine through
		if (SpaceView.mode == SpaceView.Mode.ORBIT && SpaceView.open > 0 && SkyTextures.ready()) {
			boolean behind = OtherEarths.beyond();
			if (behind) OtherEarths.draw(world, view, projection, delta);
			begin();
			RenderSystem.disableDepthTest();
			ours(rays(projection, view));
			end();
			if (behind) return;
		}
		if (SpaceView.mode == SpaceView.Mode.ORBIT || SpaceView.mode == SpaceView.Mode.NONE) OtherEarths.draw(world, view, projection, delta);
	}

	/** The distant land, as far as the globe has not taken over. */
	private static void land() {
		Horizon.grid().forget();
		float alpha = SpaceView.mode == SpaceView.Mode.MOON ? 1 : SpaceView.mode == SpaceView.Mode.ORBIT ? SpaceView.open >= 1 ? 0 : Horizon.grid().presence() : 0;
		if (alpha <= 0) return;
		Horizon.grid().draw(SpaceView.over > 0 || SpaceView.hide);
		Horizon.grid().compose(alpha);
		Pipeline.back();
	}

	/** Our Earth, whole or not. */
	private static void ours(Matrix4f inverse) {
		if (OtherEarths.homeShown < 1) earth(inverse, null, SpaceView.open);
		OtherEarths.home(inverse);
	}

	private static void cosmos(ClientWorld world, Matrix4f view, Matrix4f projection, float delta) {
		if (SpaceView.open <= 0 && SpaceView.dark <= 0 || world == null || !SkyTextures.ready()) return;
		begin();
		RenderSystem.disableDepthTest();
		Matrix4f inverse = rays(projection, view);
		if (SpaceView.dark > 0) {
			cosmos(inverse);
			stars(view, projection);
			// the nearer one last
			boolean moonFirst = SpaceView.mode == SpaceView.Mode.ORBIT || SpaceView.earth.length() * Cosmos.EARTH < SpaceView.moon.length() * Cosmos.MOON;
			if (moonFirst) moon(inverse, SpaceView.dark);
			if (SpaceView.open > 0 && SpaceView.mode != SpaceView.Mode.ORBIT) {
				boolean behind = OtherEarths.beyond();
				if (behind) another(world, view, projection, delta);
				ours(inverse);
				if (!behind) another(world, view, projection, delta);
			}
			if (!moonFirst && SpaceView.mode != SpaceView.Mode.MOON) moon(inverse, SpaceView.dark);
		}
		if (SpaceView.landShown > 0) LunarLand.draw(new Matrix4f(view).mul(SpaceView.landing), projection, SpaceView.landX, SpaceView.landZ, SpaceView.landEye, SpaceView.landMidX, SpaceView.landMidZ, SpaceView.landHalf, SpaceView.landShown);
		end();
	}

	private static void another(ClientWorld world, Matrix4f view, Matrix4f projection, float delta) {
		OtherEarths.draw(world, view, projection, delta);
		begin();
		RenderSystem.disableDepthTest();
	}

	static void begin() {
		RenderSystem.depthMask(false);
		RenderSystem.enableBlend();
		RenderSystem.blendFunc(GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
		RenderSystem.disableCull();
		RenderSystem.setShaderColor(1, 1, 1, 1);
	}

	static void end() {
		RenderSystem.enableDepthTest();
		RenderSystem.disableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.setShaderColor(1, 1, 1, 1);
	}

	/** Place on the screen (-1..1, -1..1, 1) -> direction of view, for things so far away that a step of the eye makes no difference to them. */
	static Matrix4f rays(Matrix4f projection, Matrix4f view) {
		org.joml.Matrix4d m = new org.joml.Matrix4d(projection).mul(new org.joml.Matrix4d(view));
		org.joml.Matrix3d r = new org.joml.Matrix3d(m.m00(), m.m01(), m.m03(), m.m10(), m.m11(), m.m13(), m.m20(), m.m21(), m.m23()).invert();
		return new Matrix4f(new org.joml.Matrix4d(r));
	}

	/** Runs a program for every pixel of the screen. */
	static void screen(ShaderProgram program, Matrix4f inverse, int... textures) {
		program.getUniformOrDefault("Inv").set(inverse);
		for (int i = 0; i < textures.length; i++) RenderSystem.setShaderTexture(i, textures[i]);
		RenderSystem.setShader(() -> program);
		BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION);
		b.vertex(-1, -1, 0);
		b.vertex(1, -1, 0);
		b.vertex(1, 1, 0);
		b.vertex(-1, 1, 0);
		BufferRenderer.drawWithGlobalProgram(b.end());
	}

	static void set(ShaderProgram p, String name, Vector3f v) {
		p.getUniformOrDefault(name).set(v.x, v.y, v.z);
	}

	static void set(ShaderProgram p, String name, float x, float y, float z, float w) {
		p.getUniformOrDefault(name).set(x, y, z, w);
	}

	/** Position of the camera and the square of its distance less one. */
	static void eye(ShaderProgram p, Vector3f v) {
		double l = Math.sqrt((double) v.x * v.x + (double) v.y * v.y + (double) v.z * v.z);
		set(p, "Eye", v.x, v.y, v.z, (float) ((l - 1) * (l + 1)));
	}

	/** Angle of one pixel. */
	static float pixel() {
		MinecraftClient mc = MinecraftClient.getInstance();
		return (float) Math.toRadians(mc.options.getFov().getValue()) / Math.max(1, mc.getWindow().getFramebufferHeight());
	}

	private static void cosmos(Matrix4f inverse) {
		ShaderProgram p = SpaceShaders.cosmos;
		p.getUniformOrDefault("Heaven").set(SpaceView.heaven);
		set(p, "Sun", SpaceView.sun);
		float d = SpaceView.dark, blue = 1 - smooth(.30f, .95f, d), day = .12f + .88f * smooth(-.25f, .2f, SpaceView.sun.y);
		set(p, "Fade", d, smooth(.35f, 1, d), smooth(0, .5f, d), SUN);
		set(p, "Tint", .030f * blue * day + .0012f, .125f * blue * day + .0016f, .48f * blue * day + .0035f, 0);
		screen(p, inverse, SkyTextures.galaxy.id);
	}

	private static void stars(Matrix4f view, Matrix4f projection) {
		float s = smooth(.25f, 1, SpaceView.dark);
		if (s <= 0) return;
		if (stars == null) field();
		RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
		RenderSystem.setShaderColor(1, 1, 1, s);
		RenderSystem.setShader(GameRenderer::getPositionColorProgram);
		stars.bind();
		Matrix4f turned = new Matrix4f(view).mul(new Matrix4f(SpaceView.heaven).transpose());
		stars.draw(turned, projection, GameRenderer.getPositionColorProgram());
		RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
		RenderSystem.setShaderTexture(0, GLOW);
		bright.bind();
		bright.draw(turned, projection, GameRenderer.getPositionTexColorProgram());
		VertexBuffer.unbind();
		RenderSystem.setShaderColor(1, 1, 1, 1);
		RenderSystem.blendFunc(GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
	}

	private static void moon(Matrix4f inverse, float alpha) {
		ShaderProgram p = SpaceShaders.moon;
		eye(p, SpaceView.moon);
		p.getUniformOrDefault("Spin").set(SpaceView.moonSpin);
		set(p, "Sun", SpaceView.sun);
		set(p, "Earth", new Vector3f(SpaceView.moon).normalize());
		set(p, "Fade", alpha, pixel(), .035f, 0);
		screen(p, inverse, SkyTextures.moon.id, SkyTextures.noise.id);
	}

	/** @param cover null behind the terrain, else: amount everywhere, begins at, complete at, depth factor */
	private static void earth(Matrix4f inverse, float[] cover, float alpha) {
		ShaderProgram p = SpaceShaders.globe;
		Planet now = Planet.now, old = Planet.before == null ? now : Planet.before;
		eye(p, SpaceView.earth);
		p.getUniformOrDefault("Spin").set(SpaceView.spin);
		p.getUniformOrDefault("Shift").set(SpaceView.shift.x, SpaceView.shift.y, SpaceView.shift.z, SpaceView.shift.w);
		set(p, "Sun", SpaceView.sun);
		set(p, "Fade", alpha, SpaceView.fresh(), SpaceView.space, smooth(.5f, 1, SpaceView.melt));
		if (cover == null) set(p, "Cover", -1, 0, 0, 1);
		else set(p, "Cover", cover[0], cover[1], cover[2], cover[3]);
		float[] fog = RenderSystem.getShaderFogColor();
		float k = SpaceView.dark * .8f;
		set(p, "Haze", MathHelper.lerp(k, fog[0], .086f), MathHelper.lerp(k, fog[1], .21f), MathHelper.lerp(k, fog[2], .48f), SpaceView.haze);
		set(p, "Extra", .4f * SpaceView.reach, 2300, pixel(), 0);
		set(p, "Light", SpaceView.light, SpaceView.drift, 1, MathHelper.lerp(SpaceView.space, .63f, 1));
		screen(p, inverse, now.land.id, now.globe.id, old.land.id, old.globe.id, SkyTextures.clouds.id, SkyTextures.noise.id);
	}

	/** After the solid terrain: fades it into the map, from the edge of the render distance inwards. */
	private static void cover(WorldRenderContext ctx) {
		if (SpaceView.mode == SpaceView.Mode.ORBIT && SpaceView.over > 0 && SpaceView.over < 1) Horizon.grid().compose(SpaceView.over);
		if (SpaceView.mode != SpaceView.Mode.ORBIT || SpaceView.open <= 0 || SpaceView.melt >= 1 || SpaceView.over > 0) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		Vec3d cam = ctx.camera().getPos();
		Matrix4f view = ctx.positionMatrix(), projection = ctx.projectionMatrix();
		if (!MinecraftClient.isFabulousGraphicsOrBetter()) {
			inside = true;
			((WorldRendererAccessor) ctx.worldRenderer()).orbitwright$renderLayer(RenderLayer.getTranslucent(), cam.x, cam.y, cam.z, view, projection);
			if (mc.options.getCloudRenderModeValue() != CloudRenderMode.OFF) ctx.worldRenderer().renderClouds(new MatrixStack(), view, projection, ctx.tickCounter().getTickDelta(false), cam.x, cam.y, cam.z);
			inside = false;
			early = true;
		}
		// as if at sea level, but nearer than any mountain; whatever stands higher than that stays visible
		float level = Math.min(326, (float) cam.y - 20), factor = Math.min(1, ((float) cam.y - level) / SpaceView.above), r = SpaceView.reach;
		begin();
		RenderSystem.enableDepthTest();
		Matrix4f both = new Matrix4f(projection).mul(view);
		SpaceShaders.globe.getUniformOrDefault("PV").set(both);
		earth(rays(projection, view), new float[]{SpaceView.melt, .62f * r, .92f * r, factor}, SpaceView.open);
		end();
	}

	// ------------------------------------------------------------------ stars

	private static int argb(int rgb, float alpha) {
		return (int) (MathHelper.clamp(alpha, 0, 1) * 255) << 24 | rgb & 0xFFFFFF;
	}

	/** A square on the sky, with the corners of a texture if there is one. */
	private static void star(BufferBuilder b, Vector3f d, float size, int color, boolean soft) {
		Vector3f u = new Vector3f(d).cross(Math.abs(d.y) > .9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize(size), w = new Vector3f(d).cross(u).normalize(size);
		for (int i = 0; i < 4; i++) {
			float p = i == 1 || i == 2 ? 1 : -1, q = i > 1 ? 1 : -1;
			VertexConsumer v = b.vertex(d.x * 98 + u.x * p + w.x * q, d.y * 98 + u.y * p + w.y * q, d.z * 98 + u.z * p + w.z * q);
			(soft ? v.texture(p * .5f + .5f, q * .5f + .5f) : v).color(color);
		}
	}

	/** Some nine thousand stars; the faint ones crowd along the galaxy, the bright ones shine softly. */
	private static void field() {
		Random rnd = new Random(1970);
		int[] tints = {0xFFFFFF, 0xFFFFFF, 0xF2F6FF, 0xCFE0FF, 0xA9C8FF, 0xFFF1DC, 0xFFDDB4, 0xFFC08A};
		Vector3f[] at = new Vector3f[9000];
		float[] much = new float[at.length];
		int[] tint = new int[at.length];
		for (int i = 0; i < at.length; i++) {
			Vector3f d = new Vector3f((float) rnd.nextGaussian(), (float) rnd.nextGaussian(), (float) rnd.nextGaussian()).normalize();
			if (i % 5 < 3) d.sub(new Vector3f(SkyTextures.POLE).mul(d.dot(SkyTextures.POLE) * (float) (1 - Math.abs(rnd.nextGaussian()) * .24))).normalize();
			at[i] = d;
			much[i] = (float) Math.pow(rnd.nextFloat(), i % 5 < 3 ? 13 : 8);       // few bright, many faint
			tint[i] = tints[rnd.nextInt(tints.length)];
		}
		BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
		for (int i = 0; i < at.length; i++) star(b, at[i], .085f + .06f * much[i], argb(tint[i], .14f + .34f * rnd.nextFloat() + .6f * much[i]), false);
		stars = upload(b);
		b = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
		for (int i = 0; i < at.length; i++) if (much[i] > .12f) {
			star(b, at[i], .30f + .75f * much[i], argb(tint[i], .30f + .70f * much[i]), true);
			if (much[i] > .7f) star(b, at[i], 2.6f * much[i], argb(0x9FC2FF, .16f), true);
		}
		// wanderers: small discs, no twinkle
		float[][] planets = {{.86f, .12f, .49f, .62f, 0xFF9A6A}, {-.62f, .28f, .73f, .85f, 0xFFE9C6}, {.30f, -.18f, .94f, .74f, 0xFFF9EC}, {-.80f, -.22f, -.55f, .58f, 0xE8D3A0}};
		for (float[] p : planets) {
			Vector3f d = new Vector3f(p[0], p[1], p[2]).normalize();
			for (int h = 0; h < 3; h++) star(b, d, p[3], argb((int) p[4], 1), true);
			star(b, d, p[3] * 3.4f, argb((int) p[4], .22f), true);
		}
		bright = upload(b);
	}

	private static VertexBuffer upload(BufferBuilder b) {
		VertexBuffer out = new VertexBuffer(VertexBuffer.Usage.STATIC);
		out.bind();
		out.upload(b.end());
		VertexBuffer.unbind();
		return out;
	}
}
