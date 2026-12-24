package com.nightfall.regalia.enchantment;

import com.nightfall.regalia.NightfallRegalia;
import com.nightfall.regalia.item.MantleArmorItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class MantleEnchantments {
    public static final EnchantmentCategory CATEGORY=EnchantmentCategory.create("nightfall_outer_mantle",item->item instanceof MantleArmorItem mantle&&mantle.hasShroud());
    private static final DeferredRegister<Enchantment> REGISTER=DeferredRegister.create(ForgeRegistries.ENCHANTMENTS,NightfallRegalia.MOD_ID);
    public static final RegistryObject<Enchantment> SHADOWSTEP=register("shadowstep",Enchantment.Rarity.RARE,10);
    public static final RegistryObject<Enchantment> AFTERIMAGE=register("afterimage",Enchantment.Rarity.RARE,12);
    public static final RegistryObject<Enchantment> PHANTOM=register("phantom",Enchantment.Rarity.VERY_RARE,16);
    public static final RegistryObject<Enchantment> AMBUSH=register("ambush",Enchantment.Rarity.RARE,14);
    private static RegistryObject<Enchantment> register(String name,Enchantment.Rarity rarity,int base){
        return REGISTER.register(name,()->new OuterEnchantment(rarity,base));
    }
    public static void register(IEventBus bus){REGISTER.register(bus);}
    public static int level(ItemStack stack,RegistryObject<Enchantment> enchantment){
        return com.nightfall.regalia.mantle.MantleEquipment.hasShroud(stack) ? Math.max(0,Math.min(3,EnchantmentHelper.getItemEnchantmentLevel(enchantment.get(),stack))) : 0;
    }
    private static final class OuterEnchantment extends Enchantment{
        private final int base;
        OuterEnchantment(Rarity rarity,int base){super(rarity,CATEGORY,new EquipmentSlot[]{EquipmentSlot.CHEST});this.base=base;}
        @Override public int getMaxLevel(){return 3;}
        @Override public int getMinCost(int level){return base+8*(level-1);}
        @Override public int getMaxCost(int level){return getMinCost(level)+25;}
        @Override public boolean canEnchant(ItemStack stack){return com.nightfall.regalia.mantle.MantleEquipment.hasShroud(stack);}
    }
    private MantleEnchantments(){}
}
