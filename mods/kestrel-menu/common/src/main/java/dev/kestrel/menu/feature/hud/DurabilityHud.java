package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.ui.Draw;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Warns before a tool or piece of armour breaks. Shows nothing while everything is fine. */
public final class DurabilityHud extends HudFeature {
	private static final EquipmentSlot[] SLOTS = {
		EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
	};
	private final Setting.Slider below = add(new Setting.Slider("below", "Warn below", 10, 1, 50, 1, "%"));
	private final Setting.Toggle flash = add(new Setting.Toggle("flash", "Flash when almost broken", true));

	public DurabilityHud() {
		super("durability", "Durability Alert", "Warns you before a tool or piece of armour breaks.", "durability", false, 0.5f, 0.72f);
	}

	private record Worn(ItemStack stack, int percent) {}

	private List<Worn> worn() {
		return perTick(this::collect);
	}

	private List<Worn> collect() {
		List<Worn> out = new ArrayList<>();
		var player = mc().player;
		if (player != null) {
			for (EquipmentSlot slot : SLOTS) {
				ItemStack stack = player.getItemBySlot(slot);
				if (stack.isEmpty() || !stack.isDamageableItem() || stack.getMaxDamage() <= 0) continue;
				int percent = Math.round(100f * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage());
				if (percent < get(below)) out.add(new Worn(stack, percent));
			}
		}
		if (out.isEmpty() && (player == null || KestrelMenu.get().editingHud())) {
			out.add(new Worn(new ItemStack(Items.DIAMOND_PICKAXE), 4));
		}
		return out;
	}

	private String line(Worn worn) {
		return worn.stack().getHoverName().getString() + " " + worn.percent() + "%";
	}

	@Override
	public int width(Canvas c) {
		int widest = c.textWidth("Iron Pickaxe 10%");
		for (Worn worn : worn()) widest = Math.max(widest, c.textWidth(line(worn)));
		return widest + 30;
	}

	@Override
	public int height(Canvas c) {
		return Math.max(1, worn().size()) * 20;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		List<Worn> list = worn();
		if (list.isEmpty()) return;
		boolean blinkOff = get(flash) && (System.currentTimeMillis() / 400) % 2 == 0;
		int w = width(c);
		for (int i = 0; i < list.size(); i++) {
			Worn worn = list.get(i);
			int y = i * 20;
			boolean critical = worn.percent() <= 3;
			int tone = critical && blinkOff ? 0xFFF2B84B : 0xFFF2555A;
			if (get(background)) Draw.round(c, 0, y, w, y + 18, radius(), Draw.alpha(Draw.mix(get(backgroundColor), tone, 0.35f), 1f - get(backgroundOpacity).floatValue() / 100f));
			c.item(worn.stack(), 1, y + 1);
			c.text(line(worn), 22, y + 5, tone, get(shadow));
		}
	}
}
