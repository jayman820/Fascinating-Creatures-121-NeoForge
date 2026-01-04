package net.jayman820.fascinating_creatures.event;

import net.jayman820.fascinating_creatures.FascinatingCreaturesMod;
import net.jayman820.fascinating_creatures.entity.custom.WungusEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

@EventBusSubscriber(modid = FascinatingCreaturesMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public class ModEventBusClientEvents {
    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.WUNGUS.get(), WungusEntity.createAttributes().build());
    }
}
