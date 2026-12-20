package com.mobabsorb;

import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

import com.mobabsorb.network.Network;

@Mod(MobAbsorb.MODID)
public class MobAbsorb {
    public static final String MODID = "mobabsorb";

    /** Сколько тиков надо держать C на мобе (20 тиков = 1 секунда). */
    public static final int ABSORB_TICKS = 40;

    /** Нужный уровень прав: 2 = "читы включены" (оператор). */
    public static final int PERMISSION_LEVEL = 2;

    public MobAbsorb() {
        // Всё регистрируется через @Mod.EventBusSubscriber в остальных классах.
    }

    @Mod.EventBusSubscriber(modid = MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {
        }

        @SubscribeEvent
        public static void onCommonSetup(FMLCommonSetupEvent event) {
            event.enqueueWork(Network::register);
        }
    }
}
