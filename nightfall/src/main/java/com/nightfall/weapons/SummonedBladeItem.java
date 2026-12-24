package com.nightfall.weapons;
import java.util.function.Consumer;
import net.minecraft.world.item.Item;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
public final class SummonedBladeItem extends Item {
    public SummonedBladeItem(){super(new Item.Properties().stacksTo(1));}
    @Override public void initializeClient(Consumer<IClientItemExtensions> consumer){
        consumer.accept(new IClientItemExtensions(){
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer(){return com.nightfall.weapons.client.SummonedBladeItemRenderer.instance();}
        });
    }
}
