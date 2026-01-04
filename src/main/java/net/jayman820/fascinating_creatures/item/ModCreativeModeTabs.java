package net.jayman820.fascinating_creatures.item;

import net.jayman820.fascinating_creatures.FascinatingCreaturesMod;
import net.jayman820.fascinating_creatures.block.ModBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModCreativeModeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, FascinatingCreaturesMod.MOD_ID);

    public static final Supplier<CreativeModeTab> BLOCKS_TAB =
            CREATIVE_MODE_TABS.register("blocks_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.fascinating_creatures.blocks_tab"))
                    .icon(() -> new ItemStack(Items.OAK_PLANKS))
                    .displayItems((pParameters, pOutput) -> {


                    }).build());

    public static final Supplier<CreativeModeTab> WUNGUS_TAB =
            CREATIVE_MODE_TABS.register("wungus_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.mccourse.wungus_tab"))
                    .icon(() -> new ItemStack(Items.DIRT))
                    .withTabsBefore(ResourceLocation.fromNamespaceAndPath(FascinatingCreaturesMod.MOD_ID, "blocks_tab"))
                    .displayItems((pParameters, pOutput) -> {


                    }).build());



    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TABS.register(eventBus);
    }
}
