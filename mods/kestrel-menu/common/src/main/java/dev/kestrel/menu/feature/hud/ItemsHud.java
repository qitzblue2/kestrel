package dev.kestrel.menu.feature.hud;

import dev.kestrel.menu.feature.Setting;
import dev.kestrel.menu.platform.Canvas;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** How many arrows, totems, pearls and golden apples you carry. */
public final class ItemsHud extends HudFeature {
	private final Setting.Toggle arrows = add(new Setting.Toggle("arrows", "Arrows", true));
	private final Setting.Toggle totems = add(new Setting.Toggle("totems", "Totems", true));
	private final Setting.Toggle pearls = add(new Setting.Toggle("pearls", "Ender pearls", true));
	private final Setting.Toggle apples = add(new Setting.Toggle("apples", "Golden apples", true));
	private final Setting.Toggle rockets = add(new Setting.Toggle("rockets", "Firework rockets", false));
	private final Setting.Toggle hideNone = add(new Setting.Toggle("hide_none", "Hide items you have none of", true));
	private final Setting.Choice layout = add(new Setting.Choice("layout", "Layout", "Down", List.of("Down", "Across")));

	public ItemsHud() {
		super("items", "Item Counter", "Counts the arrows, totems, ender pearls and golden apples you carry.", "items", false, 0.99f, 0.93f);
	}

	private record Count(ItemStack icon, int count) {}

	/** The icon is made when first drawn: items can't be made while the game is still starting. */
	private record Kind(Setting.Toggle on, java.util.function.Supplier<net.minecraft.world.item.Item> icon, Predicate<ItemStack> matches) {}

	private final List<Kind> kinds = List.of(
		new Kind(arrows, () -> Items.ARROW, stack -> stack.is(ItemTags.ARROWS)),
		new Kind(totems, () -> Items.TOTEM_OF_UNDYING, stack -> stack.is(Items.TOTEM_OF_UNDYING)),
		new Kind(pearls, () -> Items.ENDER_PEARL, stack -> stack.is(Items.ENDER_PEARL)),
		new Kind(apples, () -> Items.GOLDEN_APPLE, stack -> stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE)),
		new Kind(rockets, () -> Items.FIREWORK_ROCKET, stack -> stack.is(Items.FIREWORK_ROCKET))
	);

	private List<Count> counts() {
		return perTick(this::collect);
	}

	private List<Count> collect() {
		var player = mc().player;
		List<Count> out = new ArrayList<>();
		for (Kind kind : kinds) {
			if (!get(kind.on())) continue;
			int count = 0;
			if (player == null) {
				count = 16;
			} else {
				var inventory = player.getInventory();
				for (int i = 0; i < inventory.getContainerSize(); i++) {
					ItemStack stack = inventory.getItem(i);
					if (!stack.isEmpty() && kind.matches().test(stack)) count += stack.getCount();
				}
			}
			if (count > 0 || !get(hideNone) || dev.kestrel.menu.KestrelMenu.get().editingHud()) out.add(new Count(new ItemStack(kind.icon().get()), count));
		}
		return out;
	}

	private boolean across() {
		return get(layout).equals("Across");
	}

	private static final int CELL = 38;

	@Override
	public int width(Canvas c) {
		int n = Math.max(1, counts().size());
		return across() ? n * CELL : CELL;
	}

	@Override
	public int height(Canvas c) {
		int n = Math.max(1, counts().size());
		return across() ? 18 : n * 18;
	}

	@Override
	public void draw(Canvas c, boolean preview) {
		List<Count> list = counts();
		if (list.isEmpty()) return;
		box(c, 0, 0, width(c), height(c));
		for (int i = 0; i < list.size(); i++) {
			Count count = list.get(i);
			int x = across() ? i * CELL : 0;
			int y = across() ? 0 : i * 18;
			c.item(count.icon(), x + 1, y + 1);
			c.text(String.valueOf(count.count()), x + 19, y + 5, count.count() == 0 ? 0xFFF2555A : textColor(i * 0.1f), get(shadow));
		}
	}
}
