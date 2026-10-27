package systems.alkaline.weirdequipment.mixin;

import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Opens up vanilla's package-private way of adding an item's cauldron interaction. */
@Mixin(CauldronInteraction.Dispatcher.class)
public interface CauldronDispatcherAccessor {
    @Invoker("put")
    void weirdEquipment$put(Item item, CauldronInteraction interaction);
}
