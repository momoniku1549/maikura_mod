package com.nightfall.regalia.item;

import com.nightfall.regalia.client.MantleArmorRenderer;
import com.nightfall.regalia.mantle.MantleEquipment;
import com.nightfall.regalia.enchantment.MantleEnchantments;
import net.minecraft.ChatFormatting;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.TooltipFlag;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class MantleArmorItem extends ArmorItem implements GeoItem {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public MantleArmorItem(ArmorMaterial material, Properties properties) {
        super(material, Type.CHESTPLATE, properties);
    }
    public boolean hasShroud(){return true;}

    @Override public boolean canEquip(ItemStack stack,EquipmentSlot slot,net.minecraft.world.entity.Entity entity){return false;}
    // ArmorItem retains standard armor enchantability and repair, but its vanilla
    // chest attributes must not be applied: the fifth slot manages its own armor.
    @Override public Multimap<Attribute,AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot){
        return ImmutableMultimap.of();
    }
    @Override public boolean canApplyAtEnchantingTable(ItemStack stack,net.minecraft.world.item.enchantment.Enchantment e){
        return e!=net.minecraft.world.item.enchantment.Enchantments.THORNS&&e.category.canEnchant(this);
    }
    @Override public boolean isBookEnchantable(ItemStack stack,ItemStack book){
        return !net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(book).containsKey(net.minecraft.world.item.enchantment.Enchantments.THORNS);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack held=player.getItemInHand(hand);
        if(!MantleEquipment.get(player).isEmpty())return InteractionResultHolder.pass(held);
        if(!level.isClientSide){
            MantleEquipment.set(player,held);
            held.shrink(1);
            player.playSound(getMaterial().getEquipSound(),1f,1f);
        }
        return InteractionResultHolder.sidedSuccess(held,level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag){
        super.appendHoverText(stack,level,lines,flag);
        lines.add(Component.translatable("tooltip.nightfall.outer_defense",getDefense()));
        lines.add(Component.translatable("tooltip.nightfall.shroud"));
        int shadow=MantleEnchantments.level(stack,MantleEnchantments.SHADOWSTEP);
        int after=MantleEnchantments.level(stack,MantleEnchantments.AFTERIMAGE);
        int phantom=MantleEnchantments.level(stack,MantleEnchantments.PHANTOM);
        int ambush=MantleEnchantments.level(stack,MantleEnchantments.AMBUSH);
        if(shadow>0)lines.add(Component.translatable("tooltip.nightfall.shadowstep",shadow*10).withStyle(ChatFormatting.GRAY));
        if(after>0)lines.add(Component.translatable("tooltip.nightfall.afterimage",after*2).withStyle(ChatFormatting.GRAY));
        if(phantom>0)lines.add(Component.translatable("tooltip.nightfall.phantom",13-3*phantom).withStyle(ChatFormatting.GRAY));
        if(ambush>0)lines.add(Component.translatable("tooltip.nightfall.ambush",5+15*ambush).withStyle(ChatFormatting.GRAY));
    }

    // Forge invokes this hook on clients. Never instantiate the renderer on the dedicated server.
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private MantleArmorRenderer renderer;

            @Override
            public HumanoidModel<?> getHumanoidArmorModel(
                    LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                if (renderer == null) {
                    renderer = new MantleArmorRenderer();
                }
                renderer.prepForRender(entity, stack, slot, original);
                return renderer;
            }
        });
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // All motion is applied to the baked bones by the client renderer.
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
