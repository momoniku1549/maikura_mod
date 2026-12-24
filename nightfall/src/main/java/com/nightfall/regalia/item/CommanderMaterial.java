package com.nightfall.regalia.item;
import com.nightfall.regalia.NightfallRegalia;
import net.minecraft.sounds.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;

public enum CommanderMaterial implements ArmorMaterial {
    INSTANCE;
    public int getDurabilityForType(ArmorItem.Type type){return switch(type){case HELMET->550;case CHESTPLATE->800;case LEGGINGS->750;case BOOTS->650;};}
    public int getDefenseForType(ArmorItem.Type type){return switch(type){case HELMET,BOOTS->1;case CHESTPLATE->3;case LEGGINGS->2;};}
    public int getEnchantmentValue(){return 15;}
    public SoundEvent getEquipSound(){return SoundEvents.ARMOR_EQUIP_LEATHER;}
    public Ingredient getRepairIngredient(){return Ingredient.of(NightfallRegalia.BLACK_SILK.get());}
    public String getName(){return "nightfall:commander";}
    public float getToughness(){return 0;}
    public float getKnockbackResistance(){return 0;}
}
