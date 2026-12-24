package com.nightfall.weapons;

import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** Optional SlashBlade Resharped bridge. Never replace an unrelated named blade. */
public final class BloodLink {
    private static final String BACK = "NightfallBloodOrigin", SAVED = "NightfallCrimsonState";
    private static final ResourceLocation KATANA = new ResourceLocation("slashblade","slashblade");
    private static final ResourceLocation NAME = new ResourceLocation("nightfall_weapons_test","bloodcrystal_crimson");
    private static final ResourceKey<Registry<Object>> KEY = ResourceKey.createRegistryKey(
        new ResourceLocation("slashblade","named_blades"));
    private static boolean katana(ItemStack stack) {
        return KATANA.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }
    public static boolean linked(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains(BACK,10) && katana(stack);
    }
    private static ItemStack create(ServerPlayer p) throws ReflectiveOperationException {
        Object definition=p.level().registryAccess().registryOrThrow(KEY).get(NAME);
        if(definition==null)throw new IllegalStateException("Missing "+NAME);
        // getBlade initializes SlashBlade's own capabilities, effects, model and combo state.
        return (ItemStack)definition.getClass().getMethod("getBlade").invoke(definition);
    }
    private static CompoundTag snapshot(ItemStack stack,String omit) {
        ItemStack copy=stack.copy();
        copy.removeTagKey(omit);
        return copy.save(new CompoundTag()).copy();
    }
    static boolean enabled(){return ModList.get().isLoaded("slashblade");}
    static boolean switchForm(ServerPlayer p,boolean draw){
        ItemStack current=p.getMainHandItem();
        if(current.getCount()!=1||p.isUsingItem())return false;
        try{
            String stored=draw?SAVED:BACK;
            ItemStack next;
            if(draw&&(!current.hasTag()||!current.getTag().contains(stored)))next=create(p);
            else next=ItemStack.of(current.getOrCreateTag().getCompound(stored).copy());
            if(next.getCount()!=1||(draw?!katana(next):!next.is(NightfallWeaponsTest.BLOOD.get())))
                throw new IllegalStateException("Invalid form");
            next.getOrCreateTag().put(draw?BACK:SAVED,snapshot(current,stored));
            if(draw)com.nightfall.weapons.combat.BloodTrail.tint(next);
            if(!draw){
                next.removeTagKey("Crimson");
                next.removeTagKey("CrystalShift");
            }
            p.setItemInHand(InteractionHand.MAIN_HAND,next);
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            com.mojang.logging.LogUtils.getLogger().warn("Unable to switch Bloodcrystal form",ex);
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("bloodcrystal.link_error"),true);
            return false;
        }
    }
}
