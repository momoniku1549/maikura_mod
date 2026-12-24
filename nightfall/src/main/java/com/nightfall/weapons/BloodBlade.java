package com.nightfall.weapons;
import com.google.common.collect.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
public final class BloodBlade extends SwordItem {
    private static final UUID REACH=UUID.fromString("588138bd-1c57-4a60-b98e-007109af23c9");
    public BloodBlade(){super(Tiers.NETHERITE,5,-2F,new Properties().fireResistant().rarity(Rarity.EPIC));}
    public static boolean open(ItemStack s){return s.hasTag()&&s.getTag().getBoolean("Crimson");}
    public static float progress(ItemStack s,long time,float partial){
        boolean active=open(s);
        if(!s.hasTag()||!s.getTag().contains("CrystalShift"))return active?1:0;
        long dt=time-s.getTag().getLong("CrystalShift");
        if(dt<0||dt>=16)return active?1:0;
        float f=(dt+partial)/16f;f=f*f*(3-2*f);
        return active?f:1-f;
    }
    public static void toggle(ServerPlayer p){
        ItemStack s=p.getMainHandItem();
        Item blood=NightfallWeaponsTest.BLOOD.get();
        boolean linked=BloodLink.linked(s);
        if((!s.is(blood)&&!linked)||p.getCooldowns().isOnCooldown(blood)||!p.isAlive()||p.isSpectator())return;
        boolean active=!linked&&!open(s);
        if(linked||(active&&BloodLink.enabled())){
            if(!BloodLink.switchForm(p,active))return;
        }else{
            s.getOrCreateTag().putBoolean("Crimson",active);
            s.getOrCreateTag().putLong("CrystalShift",p.level().getGameTime());
        }
        p.getCooldowns().addCooldown(blood,18);
        p.level().playSound(null,p.blockPosition(),SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1.1f,active?1.4f:.72f);
        p.level().playSound(null,p.blockPosition(),SoundEvents.TRIDENT_RETURN,SoundSource.PLAYERS,.5f,active?1.32f:.85f);
        p.displayClientMessage(linked||active&&BloodLink.enabled()?p.getMainHandItem().getHoverName():label(s),true);
    }
    private static Component label(ItemStack s){
        return Component.translatable(open(s)?"bloodcrystal.crimson":"bloodcrystal.amber").withStyle(open(s)?ChatFormatting.RED:ChatFormatting.GOLD);
    }
    @Override public Multimap<Attribute,AttributeModifier> getAttributeModifiers(EquipmentSlot slot,ItemStack s){
        if(slot!=EquipmentSlot.MAINHAND)return super.getAttributeModifiers(slot,s);
        return ImmutableMultimap.<Attribute,AttributeModifier>builder()
            .put(Attributes.ATTACK_DAMAGE,new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,"Weapon modifier",open(s)?14:9,AttributeModifier.Operation.ADDITION))
            .put(Attributes.ATTACK_SPEED,new AttributeModifier(BASE_ATTACK_SPEED_UUID,"Weapon modifier",-2,AttributeModifier.Operation.ADDITION))
            .put(ForgeMod.ENTITY_REACH.get(),new AttributeModifier(REACH,"Bloodcrystal reach",open(s)?3:1,AttributeModifier.Operation.ADDITION)).build();
    }
    @Override public boolean shouldCauseReequipAnimation(ItemStack old,ItemStack next,boolean changed){return changed||old.getItem()!=next.getItem();}
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag){
        lines.add(label(stack));
        if(level!=null&&level.isClientSide) lines.add(Component.translatable("bloodcrystal.hint",com.nightfall.weapons.client.WeaponClient.bloodKey()).withStyle(ChatFormatting.GRAY));
    }
    @Override public void initializeClient(Consumer<IClientItemExtensions> c){
        c.accept(new IClientItemExtensions(){
            @Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer(){
                return com.nightfall.weapons.client.BloodRenderer.instance();
            }
        });
    }
}
