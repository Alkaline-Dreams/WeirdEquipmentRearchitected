package systems.alkaline.weirdequipment.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.monster.cubemob.SulfurCube;
import net.minecraft.world.entity.monster.skeleton.Bogged;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import systems.alkaline.weirdequipment.fabric.ShearsCompat;

/** Lets any shears shear mobs, not just vanilla's. */
@Mixin({Sheep.class, MushroomCow.class, SnowGolem.class, CopperGolem.class, Bogged.class, SulfurCube.class})
abstract class ShearableMobMixin {
    // ItemStack.is(Item) is the generic TypedInstance.is(T), so it compiles to is(Object).
    @WrapOperation(method = "mobInteract",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Ljava/lang/Object;)Z"))
    private boolean weirdEquipment$anyShears(ItemStack stack, Object item, Operation<Boolean> original) {
        return ShearsCompat.is(stack, item, original.call(stack, item));
    }
}
