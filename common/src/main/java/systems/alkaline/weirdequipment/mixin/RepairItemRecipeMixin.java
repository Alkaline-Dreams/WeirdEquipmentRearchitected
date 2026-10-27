package systems.alkaline.weirdequipment.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import systems.alkaline.weirdequipment.item.ReusableBucketItem;

/**
 * Keeps reusable buckets out of the crafting-grid repair recipe. They store fluid as durability, so "repairing"
 * two of them merges their fluid while each input also leaves a one-use-less crafting leftover, duplicating both.
 */
@Mixin(RepairItemRecipe.class)
abstract class RepairItemRecipeMixin {
    @Inject(method = "canCombine", at = @At("HEAD"), cancellable = true)
    private static void weirdEquipment$skipReusableBuckets(ItemStack first, ItemStack second, CallbackInfoReturnable<Boolean> cir) {
        if (first.getItem() instanceof ReusableBucketItem || second.getItem() instanceof ReusableBucketItem) {
            cir.setReturnValue(false);
        }
    }
}
