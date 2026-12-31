package dev.orbitwright.harness.mixin;

import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Mouse.class)
public interface MouseInvoker {
	@Invoker("onMouseButton")
	void harness$button(long window, int button, int action, int mods);

	@Accessor("x")
	void harness$x(double x);

	@Accessor("y")
	void harness$y(double y);

	@Accessor("cursorLocked")
	void harness$locked(boolean locked);
}
