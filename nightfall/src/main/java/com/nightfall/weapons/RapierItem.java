package com.nightfall.weapons;

import com.nightfall.weapons.combat.WeaponState;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeMod;
import java.util.List;
import java.util.UUID;

public final class RapierItem extends SwordItem {
    private static final UUID REACH=UUID.fromString("aa7aabb1-9de0-4725-b8f3-ad8d86ada2f7");
    private static final Tier NIGHT=new Tier(){
        public int getUses(){return 2500;} public float getSpeed(){return 9;}
        public float getAttackDamageBonus(){return 4;} public int getLevel(){return 4;}
        public int getEnchantmentValue(){return 18;}
        public Ingredient getRepairIngredient(){return Ingredient.of(NightfallWeaponsTest.STEEL.get());}
    };
    public RapierItem(){super(NIGHT,4,-2.0F,new Item.Properties().fireResistant());}
    @Override public Multimap<Attribute,AttributeModifier> getAttributeModifiers(EquipmentSlot slot,ItemStack stack){
        if(slot!=EquipmentSlot.MAINHAND)return super.getAttributeModifiers(slot,stack);
        return ImmutableMultimap.<Attribute,AttributeModifier>builder()
            .put(Attributes.ATTACK_DAMAGE,new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,"Weapon modifier",WeaponState.base(stack)-1,AttributeModifier.Operation.ADDITION))
            .put(Attributes.ATTACK_SPEED,new AttributeModifier(BASE_ATTACK_SPEED_UUID,"Weapon modifier",-2,AttributeModifier.Operation.ADDITION))
            .put(ForgeMod.ENTITY_REACH.get(),new AttributeModifier(REACH,"Nightfall rapier reach",.5,AttributeModifier.Operation.ADDITION)).build();
    }
    public static boolean broken(ItemStack s){return s.getDamageValue()>=s.getMaxDamage()-1;}
    @Override public <T extends net.minecraft.world.entity.LivingEntity> int damageItem(ItemStack s,int amount,T entity,java.util.function.Consumer<T> brokenCallback){
        return Math.min(amount,Math.max(0,s.getMaxDamage()-1-s.getDamageValue()));
    }
    @Override public boolean onLeftClickEntity(ItemStack s,net.minecraft.world.entity.player.Player p,net.minecraft.world.entity.Entity target){
        if(!broken(s))return false;
        if(!p.level().isClientSide)p.displayClientMessage(Component.translatable("tooltip.nightfall.rapier_broken"),true);
        return true;
    }
    @Override public int getEntityLifespan(ItemStack stack,Level level){return Integer.MAX_VALUE;}
    @Override public boolean shouldCauseReequipAnimation(ItemStack old,ItemStack next,boolean slotChanged){return slotChanged||old.getItem()!=next.getItem();}
    @Override public void appendHoverText(ItemStack s,Level level,List<Component> lines,TooltipFlag flag){
        if(broken(s))lines.add(Component.translatable("tooltip.nightfall.rapier_broken").withStyle(ChatFormatting.RED));
        int l=WeaponState.level(s);
        lines.add(Component.translatable("tooltip.nightfall.level",l,WeaponState.xp(s),WeaponState.threshold(Math.min(100,l+1))).withStyle(ChatFormatting.LIGHT_PURPLE));
        lines.add(Component.translatable("tooltip.nightfall.skills",WeaponState.comboUp(s),WeaponState.skillUp(s)).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.nightfall.rapier").withStyle(ChatFormatting.GRAY));
    }
}
