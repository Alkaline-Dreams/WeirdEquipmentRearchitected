package systems.alkaline.weirdequipment.item;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/** A bucket that never runs out. */
public class BottomlessBucketItem extends ReusableBucketItem {
    public BottomlessBucketItem(Fluid content, Properties properties) {
        super(content, properties);
    }

    /** One bucket at a time, as often as you like. */
    @Override
    public int bucketsAvailable(ItemStack stack) {
        return 1;
    }

    @Override
    public ItemStack afterUse(ItemStack stack, int buckets) {
        return stack;
    }
}
