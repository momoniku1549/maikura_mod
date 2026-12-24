package com.nightfall.regalia.mixin;
import com.nightfall.regalia.mantle.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=Player.class,remap=false)
public abstract class PlayerMantleMixin implements MantleAccess {
    // InventoryMenu is constructed from Player's constructor, before injected field
    // initializers could run. Initialize lazily, exactly once.
    @Unique private SimpleContainer nightfall$outerArmor;
    @Unique private boolean nightfall$outerHidden;
    @Override public boolean nightfall$hidden(){return nightfall$outerHidden;}
    @Override public void nightfall$hidden(boolean hidden){nightfall$outerHidden=hidden;}
    @Override public SimpleContainer nightfall$mantleInventory(){
        if(nightfall$outerArmor==null)nightfall$outerArmor=new SimpleContainer(1){
            @Override public boolean canPlaceItem(int index,ItemStack stack){return index==0&&MantleEquipment.accepts(stack);}
            @Override public int getMaxStackSize(){return 1;}
        };
        return nightfall$outerArmor;
    }
    @Inject(method={"addAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V","m_7380_(Lnet/minecraft/nbt/CompoundTag;)V"},at=@At("TAIL"),remap=false,require=1)
    private void nightfall$save(CompoundTag tag,CallbackInfo ci){
        tag.putBoolean("NightfallOuterHidden",nightfall$outerHidden);
        ItemStack item=nightfall$mantleInventory().getItem(0);
        if(!item.isEmpty())tag.put(MantleEquipment.SAVE_KEY,item.save(new CompoundTag()));
    }
    @Inject(method={"readAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V","m_7378_(Lnet/minecraft/nbt/CompoundTag;)V"},at=@At("TAIL"),remap=false,require=1)
    private void nightfall$load(CompoundTag tag,CallbackInfo ci){
        nightfall$outerHidden=tag.getBoolean("NightfallOuterHidden");
        ItemStack item=tag.contains(MantleEquipment.SAVE_KEY,10)?ItemStack.of(tag.getCompound(MantleEquipment.SAVE_KEY)):ItemStack.EMPTY;
        MantleEquipment.set((Player)(Object)this,MantleEquipment.accepts(item)?item:ItemStack.EMPTY);
    }
}
