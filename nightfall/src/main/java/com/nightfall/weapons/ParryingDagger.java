package com.nightfall.weapons;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Temporary off-hand action for testing. All damage is authoritative on the server. */
public final class ParryingDagger extends SwordItem {
    public static final int COOLDOWN = 10;
    public static final float OFFHAND_DAMAGE = 4.0F;
    public static final double REACH = 2.7D;
    public ParryingDagger(Tier tier, int attack, float speed, Item.Properties properties) {
        super(tier,attack,speed,properties);
    }
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack stack=p.getItemInHand(hand);
        // In either hand it remains a normal SwordItem on left-click; the test
        // offhand action is intentionally only active beside the rapier.
        if(hand!=InteractionHand.OFF_HAND || !p.getMainHandItem().is(NightfallWeaponsTest.RAPIER.get()))
            return InteractionResultHolder.pass(stack);
        if(p.getCooldowns().isOnCooldown(this))
            return InteractionResultHolder.fail(stack);
        if(!level.isClientSide) {
            p.getCooldowns().addCooldown(this,COOLDOWN);
            Entity target=findTarget(level,p);
            if(target instanceof LivingEntity living && living.hurt(com.nightfall.weapons.combat.CombatLogic.daggerSource(p),OFFHAND_DAMAGE)) {
                stack.hurtAndBreak(1,p,player -> player.broadcastBreakEvent(hand));
            }
        }
        // sidedSuccess makes the right click consume the input, allowing the
        // vanilla item-use handling to swing the offhand exactly once.
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
    public static Entity findTarget(Level level,Player p) {
        Vec3 eye=p.getEyePosition(), direction=p.getViewVector(1.0F);
        Vec3 end=eye.add(direction.scale(REACH));
        HitResult block=level.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        // Clip to the first block and use a server-side entity raycast. No attacks through walls.
        if(block.getType()!=HitResult.Type.MISS)end=block.getLocation();
        AABB box=p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(0.8D);
        EntityHitResult result=ProjectileUtil.getEntityHitResult(p,eye,end,box,
            e -> e instanceof LivingEntity && e.isAlive() && e.isPickable() && !e.isSpectator(),
            eye.distanceToSqr(end));
        if(result==null || result.getLocation().distanceToSqr(eye)>eye.distanceToSqr(end)+1e-7)return null;
        return result.getEntity();
    }
    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack,level,lines,flag);
        lines.add(Component.translatable("tooltip.nightfall_weapons_test.dagger"));
    }
}
