package com.nightfall.weapons;

import com.nightfall.weapons.combat.WeaponState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import java.util.List;

public final class UpgradeItem extends Item {
    private final String key; private final int required;
    public UpgradeItem(String key,int required){super(new Item.Properties());this.key=key;this.required=required;}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){
        ItemStack token=p.getItemInHand(hand),target=p.getItemInHand(hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
        boolean catalyst=key.equals(WeaponState.UPGRADE);
        if(catalyst?!target.is(NightfallWeaponsTest.CATALYST.get()):!target.is(NightfallWeaponsTest.RAPIER.get()))return InteractionResultHolder.pass(token);
        int n=WeaponState.get(target,key);
        if(n>=5||(required>=0&&n!=required)||catalyst&&(WeaponState.ultimate(target,level.getGameTime())||WeaponState.broken(target,level.getGameTime()))){
            if(!level.isClientSide)p.displayClientMessage(Component.translatable("msg.nightfall.upgrade_fail"),true);
            return InteractionResultHolder.fail(token);
        }
        if(!level.isClientSide){
            WeaponState.put(target,key,n+1);if(!p.getAbilities().instabuild)token.shrink(1);
            level.playSound(null,p.blockPosition(),SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1,1.3F);
            p.displayClientMessage(Component.translatable("msg.nightfall.upgrade",n+1),true);
        }
        return InteractionResultHolder.sidedSuccess(token,level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack s,Level level,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable("tooltip.nightfall.upgrade").withStyle(ChatFormatting.GRAY));
        String effect=required>=0?"catalyst_"+(required+1):key.equals(WeaponState.COMBO_UP)?"combo":"void";
        lines.add(Component.translatable("tooltip.nightfall.upgrade."+effect+".name").withStyle(ChatFormatting.LIGHT_PURPLE));
        lines.add(Component.translatable("tooltip.nightfall.upgrade."+effect+".effect").withStyle(ChatFormatting.GREEN));
        if(required>=0)lines.add(Component.translatable("tooltip.nightfall.stage",required,required+1).withStyle(ChatFormatting.GOLD));
        else lines.add(Component.translatable("tooltip.nightfall.upgrade.max").withStyle(ChatFormatting.GOLD));
    }
}
