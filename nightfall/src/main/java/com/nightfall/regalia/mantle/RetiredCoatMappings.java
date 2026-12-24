package com.nightfall.regalia.mantle;
import com.nightfall.regalia.NightfallRegalia;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.MissingMappingsEvent;

@Mod.EventBusSubscriber(modid=NightfallRegalia.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class RetiredCoatMappings {
    public static boolean retired(ResourceLocation id) {
        return id.getNamespace().equals(NightfallRegalia.MOD_ID)
            && (id.getPath().equals("dusk_overcoat") || id.getPath().matches("coat_upgrade_[1-5]"));
    }
    @SubscribeEvent public static void missing(MissingMappingsEvent event) {
        for(var mapping:event.getMappings(Registries.ITEM,NightfallRegalia.MOD_ID))
            if(retired(mapping.getKey()))mapping.ignore();
    }
}
