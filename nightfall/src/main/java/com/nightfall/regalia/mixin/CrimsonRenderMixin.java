package com.nightfall.regalia.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nightfall.weapons.client.NativeCrimson;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="mods.flammpfeil.slashblade.client.renderer.entity.SlashEffectRenderer",remap=false)
abstract class CrimsonRenderMixin {
    @Inject(method="render(Lmods/flammpfeil/slashblade/entity/EntitySlashEffect;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at=@At("HEAD"),cancellable=true,remap=false,require=0)
    private void nightfall$crimson(@Coerce Object slash,float yaw,float partial,PoseStack poses,
                                   MultiBufferSource buffers,int light,CallbackInfo ci){
        if(NativeCrimson.draw(this,slash,yaw,partial,poses,buffers,light))ci.cancel();
    }
}
