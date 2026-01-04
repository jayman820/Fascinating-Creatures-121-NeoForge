package net.jayman820.fascinating_creatures.entity;

import net.jayman820.fascinating_creatures.FascinatingCreaturesMod;
import net.jayman820.fascinating_creatures.entity.custom.WungusEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, FascinatingCreaturesMod.MOD_ID);

    public static final Supplier<EntityType<WungusEntity>> WUNGUS =
            ENTITY_TYPES.register("wungus", () -> EntityType.Builder.of(WungusEntity::new, MobCategory.CREATURE)
                    .sized(0.75f, 0.95f).build("wungus"));

    public static void register(IEventBus eventBus) {
        ENTITY_TYPES.register(eventBus);
    }
}
