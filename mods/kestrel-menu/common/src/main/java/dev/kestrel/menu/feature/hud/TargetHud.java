package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.ui.Draw;
import java.util.Locale;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** The name of the block or creature under your crosshair, with its health. */
public final class TargetHud extends HudFeature {
	private final Setting.Toggle blocks = add(new Setting.Toggle("blocks", "Show blocks", true));
	private final Setting.Toggle health = add(new Setting.Toggle("health", "Show health", true));

	public TargetHud() {
		super("target", "Looking At", "Shows the block or creature under your crosshair, with its health.", "target", false, 0.5f, 0.22f);
	}

	private record Target(String name, ItemStack icon, float health, float max) {}

	private Target target() {
		return perTick(this::find);
	}

	private Target find() {
		var mc = mc();
		HitResult hit = mc.hitResult;
		if (mc.player == null || mc.level == null) return new Target("Zombie", new ItemStack(Items.ZOMBIE_HEAD), 14, 20);
		if (hit instanceof EntityHitResult entityHit) {
			var entity = entityHit.getEntity();
			if (entity instanceof LivingEntity living) {
				return new Target(entity.getDisplayName().getString(), ItemStack.EMPTY, living.getHealth(), living.getMaxHealth());
			}
			return new Target(entity.getDisplayName().getString(), ItemStack.EMPTY, -1, -1);
		}
		if (get(blocks) && hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
			var state = mc.level.getBlockState(blockHit.getBlockPos());
			if (state.isAir()) return null;
			return new Target(state.getBlock().getName().getString(), new ItemStack(state.getBlock().asItem()), -1, -1);
		}
		return null;
	}

	private String line(Target t) {
		if (!get(health) || t.health() < 0) return t.name();
		return t.name() + "  " + String.format(Locale.ROOT, "%.0f", Math.ceil(t.health())) + " ♥";
	}

	@Override
	public int width(Canvas c) {
		Target t = target();
		return Math.max(90, (t == null ? c.textWidth("Zombie  20 ♥") : c.textWidth(line(t))) + 30);
	}

	@Override
	public int height(Canvas c) {
		return 20;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		Target t = target();
		if (t == null) return;
		int w = width(c);
		box(c, 0, 0, w, 20);
		int textX = 6;
		if (!t.icon().isEmpty()) {
			c.item(t.icon(), 2, 2);
			textX = 22;
		}
		boolean bar = get(health) && t.max() > 0;
		c.text(line(t), textX, bar ? 4 : 6, textColor(), get(shadow));
		if (bar) {
			float part = Math.max(0, Math.min(1, t.health() / t.max()));
			int x0 = textX;
			int x1 = w - 6;
			c.fill(x0, 15, x1, 17, 0x60000000);
			int tone = part > 0.5f ? 0xFF46C37B : part > 0.25f ? 0xFFF2B84B : 0xFFF2555A;
			c.fill(x0, 15, x0 + Math.round((x1 - x0) * part), 17, Draw.alpha(tone, 1));
		}
	}
}
