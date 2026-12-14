package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.KestrelMenu;
import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import dev.kestrel.menu.ui.Draw;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ArmorHud extends HudFeature {
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
	private final Setting.Choice layout = add(new Setting.Choice("layout", "Layout", "Vertical", List.of("Vertical", "Horizontal")));
	private final Setting.Toggle reverse = add(new Setting.Toggle("reverse", "Boots first", false));
	private final Setting.Choice display = add(new Setting.Choice("display", "Show durability as", "Number", List.of("Number", "Percent", "Hidden")));
	private final Setting.Toggle showHand = add(new Setting.Toggle("show_hand", "Show the item in your hand", true));
	private final Setting.Toggle colorByDamage = add(new Setting.Toggle("color_by_damage", "Colour by how worn it is", true));

	public ArmorHud() {
		super("armor", "Armour", "Shows your armour and how much durability it has left.", "armor", false, 0.99f, 0.5f);
	}

	private List<ItemStack> items() {
		return perTick(this::collect);
	}

	private List<ItemStack> collect() {
		List<ItemStack> items = new ArrayList<>();
		LocalPlayer player = mc().player;
		if (player != null) {
			for (EquipmentSlot slot : SLOTS) {
				if (slot == EquipmentSlot.MAINHAND && !get(showHand)) continue;
				ItemStack stack = player.getItemBySlot(slot);
				if (!stack.isEmpty()) items.add(stack);
			}
		}
		// While moving it in the HUD editor, show example armour so there is something to see and drag.
		if (items.isEmpty() && (player == null || KestrelMenu.get().editingHud())) {
			items.add(new ItemStack(Items.DIAMOND_HELMET));
			items.add(new ItemStack(Items.DIAMOND_CHESTPLATE));
			items.add(new ItemStack(Items.DIAMOND_LEGGINGS));
			items.add(new ItemStack(Items.DIAMOND_BOOTS));
			if (get(showHand)) items.add(new ItemStack(Items.DIAMOND_SWORD));
		}
		if (get(reverse)) java.util.Collections.reverse(items);
		return items;
	}

	private boolean horizontal() {
		return get(layout).equals("Horizontal");
	}

	/** Width of one item's column in horizontal layout. */
	private int cell(Canvas c) {
		return Math.max(18, get(display).equals("Hidden") ? 18 : c.textWidth("2031")) + 4;
	}

	private String label(ItemStack stack) {
		if (!stack.isDamageableItem() || get(display).equals("Hidden")) return "";
		int left = stack.getMaxDamage() - stack.getDamageValue();
		return get(display).equals("Percent") ? Math.round(100f * left / stack.getMaxDamage()) + "%" : String.valueOf(left);
	}

	private int color(ItemStack stack) {
		if (!get(colorByDamage) || !stack.isDamageableItem()) return textColor();
		float left = 1f - (float) stack.getDamageValue() / stack.getMaxDamage();
		return left > 0.5f ? Draw.mix(0xFFF2B84B, 0xFF46C37B, (left - 0.5f) * 2) : Draw.mix(0xFFF2555A, 0xFFF2B84B, left * 2);
	}

	@Override
	public int width(Canvas c) {
		if (horizontal()) return Math.max(1, items().size()) * cell(c) + 4;
		return 22 + (get(display).equals("Hidden") ? 0 : c.textWidth("2031"));
	}

	@Override
	public int height(Canvas c) {
		if (horizontal()) return get(display).equals("Hidden") ? 22 : 32;
		return Math.max(18, items().size() * 18) + 4;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		List<ItemStack> items = items();
		if (items.isEmpty()) return;
		box(c, 0, 0, width(c), height(c));
		if (horizontal()) {
			int cell = cell(c);
			for (int i = 0; i < items.size(); i++) {
				ItemStack stack = items.get(i);
				int x = 2 + i * cell;
				c.item(stack, x + (cell - 16) / 2, 3);
				String label = label(stack);
				c.text(label, x + (cell - c.textWidth(label)) / 2, 21, color(stack), get(shadow));
			}
			return;
		}
		for (int i = 0; i < items.size(); i++) {
			ItemStack stack = items.get(i);
			c.item(stack, 2, 2 + i * 18);
			c.text(label(stack), 21, 6 + i * 18, color(stack), get(shadow));
		}
	}
}
