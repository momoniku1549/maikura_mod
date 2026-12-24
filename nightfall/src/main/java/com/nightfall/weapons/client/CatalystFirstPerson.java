package com.nightfall.weapons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nightfall.weapons.CatalystItem;
import com.nightfall.weapons.NightfallWeaponsTest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Replaces only the catalyst hand's vanilla first-person drawing. The other
 * hand, camera bob, skin/sleeve texture, and all item/gameplay logic are retained. */
@Mod.EventBusSubscriber(modid=NightfallWeaponsTest.MOD_ID, value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class CatalystFirstPerson {
    private CatalystFirstPerson() {}

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void render(RenderHandEvent event) {
        if (!(event.getItemStack().getItem() instanceof CatalystItem)) return;
        Minecraft mc=Minecraft.getInstance();
        LocalPlayer player=mc.player;
        if (player==null || player.isScoping() || mc.level==null) return;
        if (!(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        boolean left=(event.getHand()==InteractionHand.MAIN_HAND?player.getMainArm():player.getMainArm().getOpposite())==HumanoidArm.LEFT;
        // A condensed star dagger is an ordinary weapon, not a floating item.
        // Leave RenderHandEvent uncanceled so vanilla handles its held rendering.
        if(com.nightfall.weapons.combat.WeaponState.starVisible(event.getItemStack(),mc.level.getGameTime()))return;
        PoseStack pose=event.getPoseStack();
        pose.pushPose();
        try {
            CatalystHandPose.anchor(pose,left,event.getEquipProgress(),event.getSwingProgress());
            if (!player.isInvisible()) {
                pose.pushPose();
                try {
                    CatalystHandPose.arm(pose,left);
                    if(left) renderer.renderLeftHand(pose,event.getMultiBufferSource(),event.getPackedLight(),player);
                    else renderer.renderRightHand(pose,event.getMultiBufferSource(),event.getPackedLight(),player);
                } finally { pose.popPose(); }
            }
            var context=left?ItemDisplayContext.FIRST_PERSON_LEFT_HAND:ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
            mc.getItemRenderer().renderStatic(player,event.getItemStack(),context,left,pose,
                event.getMultiBufferSource(),player.level(),event.getPackedLight(),
                OverlayTexture.NO_OVERLAY,player.getId()+context.ordinal());
        } finally { pose.popPose(); }
        event.setCanceled(true);
    }
}
