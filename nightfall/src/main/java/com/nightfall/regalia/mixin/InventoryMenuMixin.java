package com.nightfall.regalia.mixin;
import com.nightfall.regalia.mantle.*;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=InventoryMenu.class,remap=false)
public abstract class InventoryMenuMixin extends AbstractContainerMenu {
    protected InventoryMenuMixin(MenuType<?> type,int id){super(type,id);}
    @Inject(method="<init>(Lnet/minecraft/world/entity/player/Inventory;ZLnet/minecraft/world/entity/player/Player;)V",at=@At("TAIL"),remap=false,require=1)
    private void nightfall$addFifthSlot(Inventory inv,boolean active,Player owner,CallbackInfo ci){
        // Append, never renumber the original 46 slots. The vanilla offhand is below.
        addSlot(new MantleSlot(MantleEquipment.inventory(owner),MantleSlotLayout.SURVIVAL_X,MantleSlotLayout.SURVIVAL_Y));
    }
    @Inject(method={"quickMoveStack(Lnet/minecraft/world/entity/player/Player;I)Lnet/minecraft/world/item/ItemStack;","m_7648_(Lnet/minecraft/world/entity/player/Player;I)Lnet/minecraft/world/item/ItemStack;"},at=@At("HEAD"),cancellable=true,remap=false,require=1)
    private void nightfall$quickMove(Player player,int index,CallbackInfoReturnable<ItemStack> ci){
        if(index<0||index>=slots.size())return;
        Slot source=slots.get(index);
        if(!source.hasItem())return;
        int outer=-1;
        for(int i=0;i<slots.size();i++)if(slots.get(i) instanceof MantleSlot){outer=i;break;}
        if(outer<0)return;
        boolean fromMantle=source instanceof MantleSlot;
        // Inventory/hotbar/offhand or worn legacy mantle -> fifth slot, never force a chest swap.
        if(!fromMantle&&(!(index>=5&&index<=45)||!MantleEquipment.accepts(source.getItem())))return;
        if(!source.mayPickup(player)){ci.setReturnValue(ItemStack.EMPTY);return;}
        ItemStack in=source.getItem(),original=in.copy();
        boolean moved;
        if(fromMantle)moved=moveItemStackTo(in,9,45,false);
        else if(!slots.get(outer).hasItem())moved=moveItemStackTo(in,outer,outer+1,false);
        else if(index>=9&&index<36)moved=moveItemStackTo(in,36,45,false);
        else if(index>=36&&index<45)moved=moveItemStackTo(in,9,36,false);
        else moved=false;
        if(!moved){ci.setReturnValue(ItemStack.EMPTY);return;}
        if(in.isEmpty())source.setByPlayer(ItemStack.EMPTY);else source.setChanged();
        source.onTake(player,in);
        ci.setReturnValue(original);
    }
}
