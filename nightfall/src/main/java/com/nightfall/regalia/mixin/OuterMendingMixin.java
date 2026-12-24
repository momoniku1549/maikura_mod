package com.nightfall.regalia.mixin;
import java.util.Map;
import java.util.function.Predicate;
import com.nightfall.regalia.mantle.MantleEquipment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Group;

/** The XP orb consumes XP using the vanilla repair algorithm. Include the outer
 * mantle in the random candidate set without changing the reported vanilla slots. */
@Mixin(value=ExperienceOrb.class,remap=false)
public abstract class OuterMendingMixin {
    @Group(name="outerMending",min=1,max=1)
    @Redirect(method="repairPlayerItems(Lnet/minecraft/world/entity/player/Player;I)I",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getRandomItemWith(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Predicate;)Ljava/util/Map$Entry;",remap=false),remap=false,require=0)
    private Map.Entry<EquipmentSlot,ItemStack> nightfall$mendDev(Enchantment e,LivingEntity living,Predicate<ItemStack> test){return nightfall$choose(e,living,test);}
    @Group(name="outerMending",min=1,max=1)
    @Redirect(method="m_147092_(Lnet/minecraft/world/entity/player/Player;I)I",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/enchantment/EnchantmentHelper;m_44839_(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Predicate;)Ljava/util/Map$Entry;",remap=false),remap=false,require=0)
    private Map.Entry<EquipmentSlot,ItemStack> nightfall$mendSrg(Enchantment e,LivingEntity living,Predicate<ItemStack> test){return nightfall$choose(e,living,test);}
    @Unique private Map.Entry<EquipmentSlot,ItemStack> nightfall$choose(Enchantment e,LivingEntity living,Predicate<ItemStack> test){
        Map.Entry<EquipmentSlot,ItemStack> vanilla=EnchantmentHelper.getRandomItemWith(e,living,test);
        if(e!=Enchantments.MENDING||!(living instanceof Player p))return vanilla;
        ItemStack outer=MantleEquipment.get(p);
        if(!MantleEquipment.accepts(outer)||EnchantmentHelper.getItemEnchantmentLevel(e,outer)<=0||!test.test(outer))return vanilla;
        int n=0;
        for(ItemStack stack:e.getSlotItems(living).values())
            if(!stack.isEmpty()&&EnchantmentHelper.getItemEnchantmentLevel(e,stack)>0&&test.test(stack))n++;
        // XP orb only reads Entry.getValue and never writes to the slot key.
        if(vanilla==null||living.getRandom().nextInt(n+1)==0)return Map.entry(EquipmentSlot.CHEST,outer);
        return vanilla;
    }
}
