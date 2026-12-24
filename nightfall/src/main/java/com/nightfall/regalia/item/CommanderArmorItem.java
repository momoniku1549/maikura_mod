package com.nightfall.regalia.item;

import com.nightfall.regalia.client.WearableArmorModel;
import java.util.function.Consumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Independent four-piece trial armor. Keeps the original Regalia items unchanged. */
public final class CommanderArmorItem extends ArmorItem {
    public CommanderArmorItem(Type type,Properties props){super(CommanderMaterial.INSTANCE,type,props);}
    @Override public <T extends LivingEntity> int damageItem(ItemStack stack,int amount,T entity,Consumer<T> onBreak){
        if(entity instanceof net.minecraft.server.level.ServerPlayer p&&com.nightfall.regalia.commander.CommanderProgress.rank(p)==5
                &&com.nightfall.regalia.commander.CommanderProgress.full(p)&&amount>0){
            // Stochastic rounding maintains exactly 50% expected durability cost even for 1-point hits.
            return amount/2+(amount%2==1&&p.getRandom().nextBoolean()?1:0);
        }
        return amount;
    }
    @Override public void appendHoverText(ItemStack stack,net.minecraft.world.level.Level level,java.util.List<net.minecraft.network.chat.Component> tooltip,net.minecraft.world.item.TooltipFlag flag){
        tooltip.add(net.minecraft.network.chat.Component.translatable("commander.tooltip.rank").withStyle(net.minecraft.ChatFormatting.GRAY));
        tooltip.add(net.minecraft.network.chat.Component.translatable("commander.tooltip."+getType().getName()).withStyle(net.minecraft.ChatFormatting.DARK_AQUA));
    }
    @Override public String getArmorTexture(ItemStack stack,Entity entity,EquipmentSlot slot,String type){
        return "nightfall:textures/armor/commander.png";
    }
    @Override public void initializeClient(Consumer<IClientItemExtensions> consumer){
        consumer.accept(new IClientItemExtensions(){
            private WearableArmorModel model;
            @Override public Model getGenericArmorModel(LivingEntity entity,ItemStack stack,EquipmentSlot slot,HumanoidModel<?> original){
                if(model==null)model=new WearableArmorModel(false);
                return model.prepare(entity,slot,original);
            }
        });
    }
}
