package com.nightfall.regalia.client;

import com.nightfall.regalia.NightfallRegalia;
import com.nightfall.regalia.RegaliaConfig;
import com.nightfall.regalia.mantle.MantleEquipment;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Visual-only guard. Never changes movement, combat, equipment, or first-person rendering. */
@Mod.EventBusSubscriber(modid = NightfallRegalia.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MantleArmControl {
    private MantleArmControl() {}
    private record Saved(boolean right, boolean left, boolean rightSleeve, boolean leftSleeve,
                        HumanoidModel.ArmPose rightPose, HumanoidModel.ArmPose leftPose) {}
    private static final Map<PlayerModel<?>, Saved> VISIBILITY = new IdentityHashMap<>();
    private static final Map<PlayerModel<?>, Player> THIRD_PERSON = new IdentityHashMap<>();

    public static boolean stowing(Player p) {
        return !p.isSpectator() && !MantleEquipment.hidden(p)
            && (MantleEquipment.hasShroud(MantleEquipment.get(p))
                || MantleEquipment.hasShroud(p.getItemBySlot(EquipmentSlot.CHEST)));
    }

    public static boolean shouldStow(boolean visibleMantle, HumanoidArm main, HumanoidArm drawn) {
        return visibleMantle && drawn == main.getOpposite();
    }

    public static boolean stowArm(Player p, HumanoidArm arm) {
        return shouldStow(stowing(p), p.getMainArm(), arm);
    }

    public static HumanoidArm stowedArm(PlayerModel<?> model) {
        Player player = THIRD_PERSON.get(model);
        return player == null ? null : player.getMainArm().getOpposite();
    }

    public static boolean ordinaryPose(Player p) {
        return stowing(p) && RegaliaConfig.MANTLE_TUCK_ARMS.get()
            && !p.isUsingItem() && !p.swinging && !p.isFallFlying() && !p.isSwimming()
            && !p.isVisuallySwimming() && !p.isSleeping() && !p.isPassenger();
    }

    private static boolean ordinaryArm(HumanoidModel.ArmPose pose) {
        return pose == HumanoidModel.ArmPose.EMPTY || pose == HumanoidModel.ArmPose.ITEM;
    }

    public static void tuckPose(PlayerModel<?> model, Player player) {
        // Only inside a third-person living renderer. The first-person hand
        // renderer also calls setupAnim, but never enters this event scope.
        if (THIRD_PERSON.get(model) != player) return;
        HumanoidArm off = player.getMainArm().getOpposite();
        boolean lockBoth = ordinaryPose(player) && ordinaryArm(model.rightArmPose)
                && ordinaryArm(model.leftArmPose);
        if (lockBoth || off == HumanoidArm.RIGHT) {
            tuck(model.rightArm, model.body);
            model.rightSleeve.copyFrom(model.rightArm);
        }
        if (lockBoth || off == HumanoidArm.LEFT) {
            tuck(model.leftArm, model.body);
            model.leftSleeve.copyFrom(model.leftArm);
        }
        hideOffhand(model, off);
    }

    static void hideOffhand(PlayerModel<?> model, HumanoidArm off) {
        if (off == HumanoidArm.LEFT) {
            model.leftArm.visible = false;
            model.leftSleeve.visible = false;
        } else {
            model.rightArm.visible = false;
            model.rightSleeve.visible = false;
        }
    }

    private static void tuck(ModelPart arm, ModelPart body) {
        arm.xRot = body.xRot;
        arm.yRot = body.yRot;
        arm.zRot = body.zRot;
    }

    // PlayerRenderer sets arm poses before LivingEntityRenderer.Pre.
    // Scope this purely cosmetic stow to the third-person render only.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforePlayer(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof Player player)
                || !(event.getRenderer().getModel() instanceof PlayerModel<?> model)) return;
        VISIBILITY.remove(model);
        THIRD_PERSON.remove(model);
        if (!stowing(player)) return;
        THIRD_PERSON.put(model, player);
        VISIBILITY.put(model, new Saved(model.rightArm.visible, model.leftArm.visible,
                model.rightSleeve.visible, model.leftSleeve.visible,
                model.rightArmPose, model.leftArmPose));
        HumanoidArm off = player.getMainArm().getOpposite();
        if (off == HumanoidArm.LEFT) model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        else model.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        hideOffhand(model, off);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void afterPlayer(RenderLivingEvent.Post<?, ?> event) {
        if (event.getRenderer().getModel() instanceof PlayerModel<?> model) restore(model);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void afterPlayerOuter(RenderPlayerEvent.Post event) {
        restore(event.getRenderer().getModel());
    }

    private static void restore(PlayerModel<?> model) {
        THIRD_PERSON.remove(model);
        Saved saved = VISIBILITY.remove(model);
        if (saved != null) {
            model.rightArm.visible = saved.right(); model.leftArm.visible = saved.left();
            model.rightSleeve.visible = saved.rightSleeve(); model.leftSleeve.visible = saved.leftSleeve();
            model.rightArmPose = saved.rightPose(); model.leftArmPose = saved.leftPose();
        }
    }
}
