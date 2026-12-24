package com.nightfall.regalia.mixin;
import com.nightfall.regalia.mantle.MantleNet;
import com.nightfall.regalia.mantle.MantleEquipment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=MultiPlayerGameMode.class,remap=false)
public abstract class CreativeSlotPacketMixin {
    // Vanilla creative packet accepts slots up to 45 only. The server validates
    // creative privileges before processing this single, dedicated slot action.
    @Inject(method={"handleCreativeModeItemAdd(Lnet/minecraft/world/item/ItemStack;I)V","m_105241_(Lnet/minecraft/world/item/ItemStack;I)V"},
      at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void nightfall$creativePacket(ItemStack item,int index,CallbackInfo ci){
        var p=Minecraft.getInstance().player;
        if(p!=null&&index>=0&&index==MantleEquipment.menuSlot(p)){
            if(p.isCreative()&&(item.isEmpty()||MantleEquipment.accepts(item)))MantleNet.CHANNEL.sendToServer(new MantleNet.CreativeEdit(item.copy()));
            ci.cancel();
        }
    }
}
