package com.nightfall.weapons;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.*;
import com.nightfall.weapons.combat.SummonedBladeEntity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;
import com.nightfall.weapons.combat.WeaponNetwork;
import com.nightfall.weapons.combat.WeaponEffects;

@Mod(NightfallWeaponsTest.MOD_ID)
public final class NightfallWeaponsTest {
    public static final String MOD_ID = "nightfall_weapons_test";
    private static final DeferredRegister<net.minecraft.world.level.block.Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,MOD_ID);
    public static final RegistryObject<com.nightfall.weapons.light.CatalystLightBlock> CATALYST_LIGHT=BLOCKS.register("catalyst_light",com.nightfall.weapons.light.CatalystLightBlock::new);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);
    public static final RegistryObject<EntityType<SummonedBladeEntity>> BLADE_ENTITY = ENTITIES.register("summoned_blade", () -> EntityType.Builder.<SummonedBladeEntity>of(SummonedBladeEntity::new, MobCategory.MISC).sized(.28F,.28F).noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(1).setShouldReceiveVelocityUpdates(false).build(MOD_ID+":summoned_blade"));
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
    public static final RegistryObject<Item> SHARD=material("night_shard"), STEEL=material("night_steel"), CORE=material("night_core");
    public static final RegistryObject<Item> UPGRADE1=upgrade("catalyst_upgrade_1","Upgrade",0), UPGRADE2=upgrade("catalyst_upgrade_2","Upgrade",1),
        UPGRADE3=upgrade("catalyst_upgrade_3","Upgrade",2), UPGRADE4=upgrade("catalyst_upgrade_4","Upgrade",3), ETERNAL=upgrade("eternal_core","Upgrade",4),
        COMBO=upgrade("combo_crystal","ComboUpgrade",-1), VOID=upgrade("void_crystal","SkillUpgrade",-1);
    public static final RegistryObject<BloodBlade> BLOOD=ITEMS.register("bloodcrystal",BloodBlade::new);
    public static final RegistryObject<RapierItem> RAPIER = ITEMS.register("rapier",RapierItem::new);
    public static final RegistryObject<ParryingDagger> DAGGER = ITEMS.register("dagger",
        () -> new ParryingDagger(Tiers.IRON, 1, -1.4F, new Item.Properties()));
    public static final RegistryObject<CatalystItem> CATALYST = ITEMS.register("catalyst",
        () -> new CatalystItem(new Item.Properties().stacksTo(1)));
    // Rendering-only item; omitted from creative tab, no recipe.
    public static final RegistryObject<Item> SUMMONED_BLADE=ITEMS.register("summoned_blade",SummonedBladeItem::new);
    private static RegistryObject<Item> material(String id){return ITEMS.register(id,()->new Item(new Item.Properties()));}
    private static RegistryObject<Item> upgrade(String id,String key,int stage){return ITEMS.register(id,()->new UpgradeItem(key,stage));}
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("weapons", () ->
        CreativeModeTab.builder().title(Component.translatable("itemGroup.nightfall_weapons_test.weapons"))
        .icon(() -> RAPIER.get().getDefaultInstance())
        .displayItems((parameters, output) -> {
            for(var v:java.util.List.of(RAPIER,BLOOD,CATALYST,DAGGER,SHARD,STEEL,CORE,UPGRADE1,UPGRADE2,UPGRADE3,UPGRADE4,ETERNAL,COMBO,VOID))output.accept(v.get());
        }).build());
    public NightfallWeaponsTest() {
        IEventBus bus=FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);ITEMS.register(bus);ENTITIES.register(bus);TABS.register(bus);WeaponEffects.register(bus);WeaponNetwork.init();
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(net.minecraftforge.fml.config.ModConfig.Type.CLIENT,com.nightfall.weapons.client.CrystalOptions.SPEC,"nightfall-crystals-client.toml");
    }
}
