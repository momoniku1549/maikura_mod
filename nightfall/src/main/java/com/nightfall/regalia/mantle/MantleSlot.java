package com.nightfall.regalia.mantle;
import com.nightfall.regalia.NightfallRegalia;
import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

public final class MantleSlot extends Slot {
    public static final ResourceLocation ICON=new ResourceLocation(NightfallRegalia.MOD_ID,"item/empty_armor_slot_mantle");
    public MantleSlot(Container c,int x,int y){super(c,0,x,y);}
    @Override public boolean mayPlace(ItemStack stack){return MantleEquipment.accepts(stack);}
    @Override public boolean mayPickup(Player player){return !hasItem()||player.isCreative()||!EnchantmentHelper.hasBindingCurse(getItem());}
    @Override public int getMaxStackSize(){return 1;}
    @Override public Pair<ResourceLocation,ResourceLocation> getNoItemIcon(){return Pair.of(InventoryMenu.BLOCK_ATLAS,ICON);}
}
