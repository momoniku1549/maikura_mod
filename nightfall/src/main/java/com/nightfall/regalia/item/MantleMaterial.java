package com.nightfall.regalia.item;

import com.nightfall.regalia.NightfallRegalia;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/** Provisional light cloth material; easily replaced once balance is decided. */
public enum MantleMaterial implements ArmorMaterial {
    INSTANCE;

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return switch (type) {
            case HELMET -> 55;
            case CHESTPLATE -> 80;
            case LEGGINGS -> 75;
            case BOOTS -> 65;
        };
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return switch (type) {
            case HELMET, BOOTS -> 1;
            case CHESTPLATE -> 3;
            case LEGGINGS -> 2;
        };
    }

    @Override public int getEnchantmentValue() { return 15; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_LEATHER; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(NightfallRegalia.DUSK_CLOTH.get()); }
    @Override public String getName() { return NightfallRegalia.MOD_ID + ":mantle"; }
    @Override public float getToughness() { return 0.0f; }
    @Override public float getKnockbackResistance() { return 0.0f; }
}
