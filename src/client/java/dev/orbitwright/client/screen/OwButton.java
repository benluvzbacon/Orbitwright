package dev.orbitwright.client.screen;

import dev.orbitwright.registry.ModSounds;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public class OwButton extends PressableWidget {
	private final Runnable action;
	private final Supplier<Text> label;
	private final BooleanSupplier enabled, shown;
	private final int color;
	private float glow;

	public OwButton(int x, int y, int w, int h, Supplier<Text> label, int color, BooleanSupplier shown, BooleanSupplier enabled, Runnable action) {
		super(x, y, w, h, label.get());
		this.label = label;
		this.color = color | 0xFF000000;
		this.shown = shown;
		this.enabled = enabled;
		this.action = action;
		update();
	}

	/** Called every frame so buttons follow the machine's state. */
	public void update() {
		visible = shown.getAsBoolean();
		active = enabled.getAsBoolean();
		setMessage(label.get());
	}

	@Override
	public void onPress() {
		action.run();
	}

	@Override
	public void playDownSound(SoundManager sounds) {
		sounds.play(PositionedSoundInstance.master(ModSounds.UI_CLICK, 1f));
	}

	@Override
	protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
		glow += ((active && isSelected() ? 1 : 0) - glow) * .25f;
		int c = active ? color : 0xFF4A6472;
		Ui.panel(ctx, getX(), getY(), width, height, 4, Ui.mix(0xC0081824, Ui.fade(c, .45f), glow * .8f + (active ? .12f : 0)), Ui.fade(c, .55f + .45f * glow));
		Ui.centred(ctx, getMessage(), getX() + width / 2f, getY() + height / 2f - 4, active ? Ui.mix(c, 0xFFFFFFFF, .35f + glow * .5f) : 0xFF607884, 1);
	}

	@Override
	protected void appendClickableNarrations(NarrationMessageBuilder builder) {
		appendDefaultNarrations(builder);
	}
}
