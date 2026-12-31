package dev.orbitwright.client.mesh;

import dev.orbitwright.Orbitwright;
import dev.orbitwright.suit.SuitType;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.util.HashMap;
import java.util.Map;

/** Loads every .smesh; resource packs may replace meshes and their textures. */
public final class Meshes implements SimpleSynchronousResourceReloadListener {
	private static Map<String, Mesh> loaded = Map.of();

	public static void init() {
		ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new Meshes());
	}

	/** Null only when a resource pack broke the file; callers then simply draw nothing. */
	public static Mesh get(String name) {
		return loaded.get(name);
	}

	public static Mesh get(SuitType suit) {
		return loaded.get(suit.key);
	}

	public static int count() {
		return loaded.size();
	}

	@Override
	public Identifier getFabricId() {
		return Orbitwright.id("meshes");
	}

	@Override
	public void reload(ResourceManager manager) {
		Map<String, Mesh> map = new HashMap<>();
		for (Map.Entry<Identifier, Resource> e : manager.findResources("meshes", id -> id.getNamespace().equals(Orbitwright.ID) && id.getPath().endsWith(".smesh")).entrySet()) {
			String path = e.getKey().getPath(), name = path.substring("meshes/".length(), path.length() - ".smesh".length());
			try (DataInputStream in = new DataInputStream(new BufferedInputStream(e.getValue().getInputStream()))) {
				map.put(name, Mesh.read(in, Orbitwright.id("textures/mesh/" + name + ".png")));
			} catch (Exception ex) {
				Orbitwright.LOGGER.error("Could not load mesh {}", e.getKey(), ex);
			}
		}
		loaded = map;
		Orbitwright.LOGGER.info("Loaded {} meshes with {} quads", map.size(), map.values().stream().mapToInt(m -> m.quads).sum());
	}
}
