package com.nightfall.regalia.mantle;

import com.nightfall.regalia.item.MantleArmorItem;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class MantleEquipment {
    private MantleEquipment(){}
    public static final String SAVE_KEY="NightfallOuterArmor";
    public static boolean accepts(ItemStack stack){return !stack.isEmpty() && stack.getItem() instanceof MantleArmorItem;}
    public static boolean hasShroud(ItemStack stack){return stack.getItem() instanceof MantleArmorItem m && m.hasShroud();}
    public static SimpleContainer inventory(Player p){return ((MantleAccess)p).nightfall$mantleInventory();}
    public static boolean hidden(Player p){return ((MantleAccess)p).nightfall$hidden();}
    public static void hidden(Player p,boolean hidden){((MantleAccess)p).nightfall$hidden(hidden);}
    public static ItemStack get(Player p){return inventory(p).getItem(0);}
    public static void set(Player p,ItemStack stack){
        if(!stack.isEmpty()&&!accepts(stack))return;
        ItemStack copy=stack.copy();
        if(!copy.isEmpty())copy.setCount(1);
        inventory(p).setItem(0,copy);
    }
    public static int menuSlot(Player p){
        for(int i=0;i<p.inventoryMenu.slots.size();i++)if(p.inventoryMenu.slots.get(i) instanceof MantleSlot)return i;
        return -1;
    }
}
