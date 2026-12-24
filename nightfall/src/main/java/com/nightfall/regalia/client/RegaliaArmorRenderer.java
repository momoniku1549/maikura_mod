package com.nightfall.regalia.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nightfall.regalia.RegaliaConfig;
import com.nightfall.regalia.item.RegaliaArmorItem;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

/** Live cloth transforms are applied after GeckoLib's animation processing, at the body subtree. */
public final class RegaliaArmorRenderer extends GeoArmorRenderer<RegaliaArmorItem> {
    // Gecko armor renderer instances are shared; never share motion state between wearers.
    private final Map<LivingEntity, CoatMotion> clothByWearer = new WeakHashMap<>();

    public RegaliaArmorRenderer() {
        super(new RegaliaArmorModel());
    }

    @Override
    public void renderRecursively(PoseStack poseStack, RegaliaArmorItem animatable, GeoBone bone,
                                  RenderType renderType, MultiBufferSource bufferSource,
                                  VertexConsumer buffer, boolean isReRender, float partialTick,
                                  int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha) {
        if(currentSlot==EquipmentSlot.CHEST && currentEntity instanceof net.minecraft.world.entity.player.Player p
                && MantleArmControl.stowing(p)){
            String name=bone.getName();
            var off=p.getMainArm().getOpposite();
            if(off==net.minecraft.world.entity.HumanoidArm.LEFT && ("bipedLeftArm".equals(name)||"armorLeftArm".equals(name))
                ||off==net.minecraft.world.entity.HumanoidArm.RIGHT && ("bipedRightArm".equals(name)||"armorRightArm".equals(name)))return;
        }
        // The fit child pivot sits on the inner sleeve edge, so narrowing for a slim
        // skin does not move its shoulder attachment or change the biped arm rotation.
        if ("sleeveFitRight".equals(bone.getName()) || "sleeveFitLeft".equals(bone.getName())) {
            boolean slim = currentEntity instanceof AbstractClientPlayer player && "slim".equals(player.getModelName());
            bone.setScaleX(slim ? .755f : 1f);
        }
        // This hook runs after GeoModel.handleAnimations and before the child bones are drawn.
        // The late update is important: earlier changes can be reset by the animation processor.
        if ("armorBody".equals(bone.getName()) && currentSlot == EquipmentSlot.CHEST
                && currentEntity instanceof LivingEntity wearer && baseModel != null) {
            if (RegaliaConfig.CLOTH_MOTION.get()) {
                CoatMotion motion = clothByWearer.computeIfAbsent(wearer, ignored -> new CoatMotion());
                motion.update(inputFor(wearer, partialTick));
                applyJointPose(bone, motion);
            } else if (!RegaliaConfig.PREVIEW_COAT_ANIMATION.get()) {
                // No live or preview animation: clear previous live values on the shared model.
                resetJointPose(bone);
            }
        }
        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender,
                                partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    private CoatMotion.Input inputFor(LivingEntity wearer, float partialTick) {
        Vec3 delta = wearer.getDeltaMovement();
        double dx = wearer.getX() - wearer.xo;
        double dz = wearer.getZ() - wearer.zo;
        double dy = wearer.getY() - wearer.yo;
        double length = Math.hypot(dx, dz);
        // Remote players often have zero getDeltaMovement because their positions are interpolated.
        // Prefer actual per-tick position change; ignore large discontinuities/teleports.
        if (!Double.isFinite(length) || length > 1.5 || length < .0001) {
            dx = delta.x;
            dz = delta.z;
        }
        if (!Double.isFinite(dy) || Math.abs(dy) > 1.5 || Math.abs(dy) < .0001) dy = delta.y;
        double yaw = Math.toRadians(Mth.rotLerp(partialTick, wearer.yBodyRotO, wearer.yBodyRot));
        double forward = -dx * Math.sin(yaw) + dz * Math.cos(yaw);
        double strafe = dx * Math.cos(yaw) + dz * Math.sin(yaw);
        double yawChange = Mth.wrapDegrees(wearer.yBodyRot - wearer.yBodyRotO);
        return new CoatMotion.Input(wearer.tickCount + (double)partialTick, forward, strafe, dy, yawChange,
            Math.toDegrees(baseModel.rightLeg.xRot), Math.toDegrees(baseModel.leftLeg.xRot),
            Math.toDegrees(baseModel.body.xRot), wearer.isSprinting(), wearer.isCrouching(), wearer.onGround(),
            wearer.isFallFlying(), wearer.isSwimming(), wearer.isSleeping(), wearer.getId() * .381,
            RegaliaConfig.CLOTH_STRENGTH.get());
    }

    private static void applyJointPose(GeoBone bone, CoatMotion motion) {
        int joint = CoatMotion.jointIndex(bone.getName());
        if (joint >= 0) {
            bone.setRotX(motion.radians(joint, 0));
            bone.setRotY(motion.radians(joint, 1));
            bone.setRotZ(motion.radians(joint, 2));
        }
        for (GeoBone child : bone.getChildBones()) applyJointPose(child, motion);
    }

    private static void resetJointPose(GeoBone bone) {
        if (CoatMotion.jointIndex(bone.getName()) >= 0) {
            bone.setRotX(0);
            bone.setRotY(0);
            bone.setRotZ(0);
        }
        for (GeoBone child : bone.getChildBones()) resetJointPose(child);
    }
}
