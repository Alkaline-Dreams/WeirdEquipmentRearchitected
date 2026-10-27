package systems.alkaline.weirdequipment.item;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/**
 * A bucket holding several bucketfuls, one per point of durability. It can be topped back up while
 * there's any left, but it's gone once the last one is used; the recipe already handed back the empty
 * buckets it was crafted from.
 */
public class LargeBucketItem extends ReusableBucketItem {
    public LargeBucketItem(Fluid content, Properties properties) {
        super(content, properties);
    }

    @Override
    public int bucketsAvailable(ItemStack stack) {
        return stack.getMaxDamage() - stack.getDamageValue();
    }

    @Override
    public ItemStack afterUse(ItemStack stack, int buckets) {
        int damage = stack.getDamageValue() + buckets;
        if (damage >= stack.getMaxDamage()) {
            return ItemStack.EMPTY;
        }
        ItemStack used = stack.copy();
        used.setDamageValue(damage);
        return used;
    }

    @Override
    public int bucketsMissing(ItemStack stack) {
        return stack.getDamageValue();
    }

    @Override
    public ItemStack afterFill(ItemStack stack, int buckets) {
        ItemStack filled = stack.copy();
        filled.setDamageValue(Math.max(0, stack.getDamageValue() - buckets));
        return filled;
    }
}
