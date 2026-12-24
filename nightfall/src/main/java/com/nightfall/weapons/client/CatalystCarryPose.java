package com.nightfall.weapons.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.HumanoidArm;

/** One-handed Forge-native pose. A rigid Minecraft arm reaches forward;
 * the vanilla ItemInHandLayer then places the catalyst on its actual hand. */
public final class CatalystCarryPose {
    private CatalystCarryPose(){}
    public static final float PITCH=(float)(-Math.PI/3), ROLL=.045F;
    public static final HumanoidModel.ArmPose CARRY=HumanoidModel.ArmPose.create("NIGHTFALL_CATALYST_CARRY",false,(model,entity,side)->{
        var arm=side==HumanoidArm.LEFT?model.leftArm:model.rightArm;
        arm.xRot=PITCH;
        arm.yRot=0F;
        arm.zRot=side==HumanoidArm.LEFT?-ROLL:ROLL;
    });
}
