package com.nightfall.regalia.mixin;
import java.util.ArrayList;
import com.nightfall.regalia.mantle.MantleEquipment;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Only expand the iterable used for the protection enchantment calculation.
 * Do not expose a fifth vanilla EquipmentSlot or change other mods' armor iteration. */
@Mixin(value=LivingEntity.class,remap=false)
public abstract class OuterProtectionMixin {
    @Group(name="nightfallProtection",min=1,max=1)
    @ModifyArg(method="getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F",
      at=@At(value="INVOKE",target="Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getDamageProtection(Ljava/lang/Iterable;Lnet/minecraft/world/damagesource/DamageSource;)I",remap=false),index=0,require=0,remap=false)
    private Iterable<ItemStack> nightfall$protectionDev(Iterable<ItemStack> armor){return nightfall$addOuter(armor);}
    @Group(name="nightfallProtection",min=1,max=1)
    @ModifyArg(method="m_6515_(Lnet/minecraft/world/damagesource/DamageSource;F)F",
      at=@At(value="INVOKE",target="Lnet/minecraft/world/item/enchantment/EnchantmentHelper;m_44856_(Ljava/lang/Iterable;Lnet/minecraft/world/damagesource/DamageSource;)I",remap=false),index=0,require=0,remap=false)
    private Iterable<ItemStack> nightfall$protectionSrg(Iterable<ItemStack> armor){return nightfall$addOuter(armor);}
    @Unique private Iterable<ItemStack> nightfall$addOuter(Iterable<ItemStack> armor){
        if(!((Object)this instanceof Player p))return armor;
        ItemStack item=MantleEquipment.get(p);
        if(!MantleEquipment.accepts(item))return armor;
        ArrayList<ItemStack> combined=new ArrayList<>(5);
        armor.forEach(combined::add);combined.add(item);return combined;
    }
}
