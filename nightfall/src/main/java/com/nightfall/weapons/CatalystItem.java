package com.nightfall.weapons;

import java.util.List;
import com.nightfall.weapons.combat.CombatLogic;
import com.nightfall.weapons.combat.WeaponState;
import net.minecraft.ChatFormatting;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import java.util.function.Consumer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import com.nightfall.weapons.client.CatalystRenderer;

/** Offhand catalyst: server-authoritative charge and ability management. */
public final class CatalystItem extends Item {
    public CatalystItem(Properties p) { super(p); }

    @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(
                    net.minecraft.world.entity.LivingEntity entity,InteractionHand hand,ItemStack stack){
                if(hand==InteractionHand.OFF_HAND && entity instanceof Player p
                        && com.nightfall.regalia.client.MantleArmControl.stowing(p))
                    return net.minecraft.client.model.HumanoidModel.ArmPose.EMPTY;
                if(WeaponState.starVisible(stack,entity.level().getGameTime()))
                    return null; // condensed dagger keeps its ordinary weapon pose
                return com.nightfall.weapons.client.CatalystCarryPose.CARRY;
            }
            @Override public boolean applyForgeHandTransform(
                    com.mojang.blaze3d.vertex.PoseStack pose,net.minecraft.client.player.LocalPlayer player,
                    net.minecraft.world.entity.HumanoidArm arm,ItemStack stack,float partial,float equip,float swing){
                return com.nightfall.weapons.client.StandardDaggerGrip.followup(pose,player,arm,stack,partial,equip,swing);
            }
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return CatalystRenderer.instance();
            }
        });
    }

    @Override public boolean shouldCauseReequipAnimation(ItemStack old,ItemStack next,boolean slotChanged){return slotChanged||old.getItem()!=next.getItem();}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){
        ItemStack s=p.getItemInHand(hand);
        if(hand!=InteractionHand.OFF_HAND)return InteractionResultHolder.pass(s);
        boolean temporal=p.isShiftKeyDown();
        if(p instanceof ServerPlayer server){
            // CONSUME never requests a vanilla hand swing. Invalid casts do not
            // consume the action and still get the existing server feedback.
            return CombatLogic.useCatalyst(server,temporal)?InteractionResultHolder.consume(s):InteractionResultHolder.fail(s);
        }
        // The ordinary use-item packet is still sent even on failed prediction.
        // Avoid itemUsed() dip/swing during known cooldown/insufficient charge.
        long now=level.getGameTime();
        boolean ready=WeaponState.dualActive(s,now)||!WeaponState.broken(s,now)&&!WeaponState.ultimate(s,now)
                &&WeaponState.charge(s)>=(temporal?4:2)
                &&WeaponState.time(s,temporal?WeaponState.TIME_CD:WeaponState.IMBUE_CD)<=now;
        return ready?InteractionResultHolder.consume(s):InteractionResultHolder.fail(s);
    }
    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, level, lines, flag);
        lines.add(Component.translatable("tooltip.nightfall_weapons_test.catalyst"));
        lines.add(Component.translatable("tooltip.nightfall.catalyst_vision").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.nightfall.star").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.nightfall.charge",WeaponState.charge(stack),WeaponState.upgrade(stack)).withStyle(ChatFormatting.LIGHT_PURPLE));
        if(level!=null&&WeaponState.broken(stack,level.getGameTime()))lines.add(Component.translatable("tooltip.nightfall.broken",Math.max(0,(WeaponState.time(stack,WeaponState.BROKEN_END)-level.getGameTime()+19)/20)).withStyle(ChatFormatting.RED));
    }
}
