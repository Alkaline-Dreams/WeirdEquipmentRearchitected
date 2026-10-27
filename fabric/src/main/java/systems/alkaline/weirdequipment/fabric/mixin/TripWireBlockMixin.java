package systems.alkaline.weirdequipment.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.TripWireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import systems.alkaline.weirdequipment.fabric.ShearsCompat;

/** Lets any shears disarm tripwire, not just vanilla's. */
@Mixin(TripWireBlock.class)
abstract class TripWireBlockMixin {
    // ItemStack.is(Item) is the generic TypedInstance.is(T), so it compiles to is(Object).
    @WrapOperation(method = "playerWillDestroy",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Ljava/lang/Object;)Z"))
    private boolean weirdEquipment$anyShears(ItemStack stack, Object item, Operation<Boolean> original) {
        return ShearsCompat.is(stack, item, original.call(stack, item));
    }
}
