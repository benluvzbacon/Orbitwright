package dev.orbitwright.client.gfx;

import dev.orbitwright.Orbitwright;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.Resource;
import org.joml.Matrix4f;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryStack;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A shader program of the mod's own, outside of the game's system: any number of textures of any kind, no json files.
 * Compiled when first used, again after a resource reload. If it does not compile it says so once and stays unusable.
 */
public final class Program {
	private static final List<Program> ALL = new ArrayList<>();
	private static Program bound;

	private final String vertex, fragment;
	private final String[] defines;
	private int id;
	private boolean broken;
	private final Map<String, Integer> places = new HashMap<>();
	private int unit;

	public Program(String vertex, String fragment, String... defines) {
		this.vertex = vertex;
		this.fragment = fragment;
		this.defines = defines;
		ALL.add(this);
	}

	/** Effects that cover the screen share one vertex shader. */
	public static Program screen(String fragment, String... defines) {
		return new Program("screen", fragment, defines);
	}

	public static void reload() {
		for (Program p : ALL) {
			if (p.id != 0) GL20.glDeleteProgram(p.id);
			p.id = 0;
			p.broken = false;
			p.places.clear();
		}
	}

	public static boolean anyBroken() {
		return ALL.stream().anyMatch(p -> p.broken);
	}

	private static String read(String path) throws IOException {
		Resource r = MinecraftClient.getInstance().getResourceManager().getResource(Orbitwright.id("shaders/gfx/" + path)).orElseThrow(() -> new IOException("no shader " + path));
		try (InputStream in = r.getInputStream()) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	/** Text of a shader with everything it includes. */
	private String source(String path) throws IOException {
		StringBuilder out = new StringBuilder("#version 150\n");
		for (String d : defines) out.append("#define ").append(d).append('\n');
		append(path, out);
		return out.toString();
	}

	private static void append(String path, StringBuilder out) throws IOException {
		for (String line : read(path).split("\n")) {
			if (line.startsWith("#include ")) append(line.substring(9).trim() + ".glsl", out);
			else out.append(line).append('\n');
		}
	}

	private static int compile(int type, String text, String name) {
		int s = GL20.glCreateShader(type);
		GL20.glShaderSource(s, text);
		GL20.glCompileShader(s);
		if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == GL11.GL_TRUE) return s;
		String log = GL20.glGetShaderInfoLog(s, 4000);
		GL20.glDeleteShader(s);
		throw new IllegalStateException(name + ": " + log);
	}

	/** Makes this the program in use. @return false when it cannot be used on this computer */
	public boolean use() {
		if (broken) return false;
		if (id == 0) try {
			int v = compile(GL20.GL_VERTEX_SHADER, source(vertex + ".vert"), vertex), f = compile(GL20.GL_FRAGMENT_SHADER, source(fragment + ".frag"), fragment);
			id = GL20.glCreateProgram();
			GL20.glAttachShader(id, v);
			GL20.glAttachShader(id, f);
			for (int i = 0; i < 4; i++) GL30.glBindFragDataLocation(id, i, "out" + i);
			GL20.glLinkProgram(id);
			GL20.glDeleteShader(v);
			GL20.glDeleteShader(f);
			if (GL20.glGetProgrami(id, GL20.GL_LINK_STATUS) != GL11.GL_TRUE) throw new IllegalStateException(fragment + ": " + GL20.glGetProgramInfoLog(id, 4000));
			Frame.attach(id);
		} catch (IOException | IllegalStateException e) {
			broken = true;
			Orbitwright.LOGGER.error("A shader of the mod does not work here, its effect is left out. {}", e.getMessage());
			return false;
		}
		GL20.glUseProgram(id);
		bound = this;
		unit = 0;
		return true;
	}

	private int at(String name) {
		return places.computeIfAbsent(name, n -> GL20.glGetUniformLocation(id, n));
	}

	public Program set(String name, float x) {
		GL20.glUniform1f(at(name), x);
		return this;
	}

	public Program set(String name, int x) {
		GL20.glUniform1i(at(name), x);
		return this;
	}

	public Program set(String name, float x, float y) {
		GL20.glUniform2f(at(name), x, y);
		return this;
	}

	public Program set(String name, int x, int y) {
		GL20.glUniform2i(at(name), x, y);
		return this;
	}

	public Program set(String name, float x, float y, float z) {
		GL20.glUniform3f(at(name), x, y, z);
		return this;
	}

	public Program set(String name, float x, float y, float z, float w) {
		GL20.glUniform4f(at(name), x, y, z, w);
		return this;
	}

	public Program set(String name, Matrix4f m) {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			GL20.glUniformMatrix4fv(at(name), false, m.get(stack.mallocFloat(16)));
		}
		return this;
	}

	/** Arrays of vec4. */
	public Program set(String name, java.nio.FloatBuffer vectors) {
		GL20.glUniform4fv(at(name), vectors);
		return this;
	}

	/** Gives a sampler the next free texture unit; {@link Gl#restore} clears them. */
	public Program texture(String name, int target, int texture) {
		int u = unit++;
		GL13.glActiveTexture(GL13.GL_TEXTURE0 + Gl.UNITS + u);
		GL11.glBindTexture(target, texture);
		GL20.glUniform1i(at(name), Gl.UNITS + u);
		Gl.used(u, target);
		return this;
	}

	public Program texture(String name, int texture) {
		return texture(name, GL11.GL_TEXTURE_2D, texture);
	}
}
