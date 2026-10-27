package systems.alkaline.weirdequipment.fabric;

import net.fabricmc.api.ModInitializer;
import systems.alkaline.weirdequipment.WeirdEquipment;
import systems.alkaline.weirdequipment.registry.WeirdEquipmentItems;

public class WeirdEquipmentFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        WeirdEquipment.init();
        WeirdEquipmentItems.reusableBuckets().forEach(ReusableBucketFluidStorage::register);
    }
}
