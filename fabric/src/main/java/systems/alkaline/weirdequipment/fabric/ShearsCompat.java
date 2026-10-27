package systems.alkaline.weirdequipment.fabric;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import systems.alkaline.weirdequipment.registry.WeirdEquipmentModTags;

/**
 * Vanilla only accepts its own shears for shearing mobs, carving pumpkins, harvesting beehives, cutting leashes
 * and disarming tripwire. On Fabric, the mixins in {@code fabric.mixin} use this so any shears count.
 * (NeoForge already does this through its item abilities.)
 */
public final class ShearsCompat {
    /**
     * For wrapping a vanilla {@code stack.is(item)} check. Only changes the answer when vanilla is asking about
     * shears, so methods that check for other items too are left alone.
     */
    public static boolean is(ItemStack stack, Object item, boolean vanillaResult) {
        return vanillaResult || (item == Items.SHEARS && stack.is(WeirdEquipmentModTags.SHEARS));
    }

    private ShearsCompat() {
    }
}
