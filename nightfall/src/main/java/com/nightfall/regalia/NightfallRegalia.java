package com.nightfall.regalia;

import com.nightfall.regalia.item.RegaliaArmorItem;
import com.nightfall.regalia.item.CommanderArmorItem;
import com.nightfall.regalia.item.MantleArmorItem;
import com.nightfall.regalia.item.MantleMaterial;
import com.nightfall.regalia.item.RegaliaMaterial;
import net.minecraft.network.chat.Component;
import com.nightfall.regalia.enchantment.MantleEnchantments;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.core.registries.Registries;
import software.bernie.geckolib.GeckoLib;

@Mod(NightfallRegalia.MOD_ID)
public final class NightfallRegalia {
    public static final String MOD_ID = "nightfall";

    private static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final RegistryObject<Item> BERET = armor("regalia_beret", ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> COAT = armor("regalia_coat", ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> TROUSERS = armor("regalia_trousers", ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> BOOTS = armor("regalia_boots", ArmorItem.Type.BOOTS);

    public static final RegistryObject<Item> BLACK_SILK = ITEMS.register("black_silk",()->new Item(new Item.Properties()));

    public static final RegistryObject<Item> DUSK_CLOTH = ITEMS.register("dusk_cloth",()->new Item(new Item.Properties()));

    public static final RegistryObject<Item> MANTLE = ITEMS.register("hooded_mantle", () ->
        new MantleArmorItem(MantleMaterial.INSTANCE, new Item.Properties()));

    public static final RegistryObject<Item> COMMANDER_CAP = commander("commander_cap", ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> COMMANDER_JACKET = commander("commander_jacket", ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> COMMANDER_TROUSERS = commander("commander_trousers", ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> COMMANDER_BOOTS = commander("commander_boots", ArmorItem.Type.BOOTS);
    public static final RegistryObject<CreativeModeTab> REGALIA_TAB = TABS.register("regalia", () ->
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.nightfall.regalia"))
            .icon(() -> COAT.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(BERET.get());
                output.accept(COAT.get());
                output.accept(TROUSERS.get());
                output.accept(BOOTS.get());
                output.accept(MANTLE.get());
                output.accept(COMMANDER_CAP.get());
                output.accept(COMMANDER_JACKET.get());
                output.accept(COMMANDER_TROUSERS.get());
                output.accept(COMMANDER_BOOTS.get());
                output.accept(DUSK_CLOTH.get());
                output.accept(BLACK_SILK.get());
                for(var enchantment:java.util.List.of(MantleEnchantments.SHADOWSTEP,MantleEnchantments.AFTERIMAGE,MantleEnchantments.PHANTOM,MantleEnchantments.AMBUSH))
                    for(int level=1;level<=3;level++)output.accept(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment.get(),level)));

            })
            .build());

    public NightfallRegalia() {
        GeckoLib.initialize();
        com.nightfall.regalia.mantle.MantleNet.register();
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        com.nightfall.regalia.commander.CommanderEntities.register(bus);
        com.nightfall.regalia.commander.CommanderNet.register();
        MantleEnchantments.register(bus);
        TABS.register(bus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, RegaliaConfig.CLIENT_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, com.nightfall.regalia.commander.CommanderRules.SPEC, "nightfall-commander-server.toml");
    }

    private static RegistryObject<Item> commander(String name,ArmorItem.Type type) {
        return ITEMS.register(name,()->new CommanderArmorItem(type,new Item.Properties()));
    }
    private static RegistryObject<Item> armor(String name, ArmorItem.Type type) {
        return ITEMS.register(name, () ->
            new RegaliaArmorItem(RegaliaMaterial.INSTANCE, type, new Item.Properties()));
    }
}
