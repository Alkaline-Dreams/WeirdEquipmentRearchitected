package systems.alkaline.weirdequipment.neoforge;

import dev.architectury.platform.Platform;
import dev.architectury.utils.Env;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import systems.alkaline.weirdequipment.WeirdEquipment;

@Mod(WeirdEquipment.MOD_ID)
public final class WeirdEquipmentNeoForge {
    public WeirdEquipmentNeoForge(IEventBus modBus, ModContainer container) {
        WeirdEquipment.init();
        modBus.addListener(RegisterCapabilitiesEvent.class, ReusableBucketFluidHandler::register);
        if (Platform.getEnvironment() == Env.CLIENT) {
            WeirdEquipmentNeoForgeClient.init(container);
        }
    }
}
