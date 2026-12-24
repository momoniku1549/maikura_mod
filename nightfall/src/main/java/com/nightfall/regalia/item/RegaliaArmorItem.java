package com.nightfall.regalia.item;

import com.nightfall.regalia.RegaliaConfig;
import com.nightfall.regalia.client.RegaliaArmorRenderer;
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
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class RegaliaArmorItem extends ArmorItem implements GeoItem {
    private static final RawAnimation SWAY_TEST =
        RawAnimation.begin().thenLoop("animation.nightfall_regalia.coat_sway_test");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Type regaliaType;

    public RegaliaArmorItem(ArmorMaterial material, Type type, Properties properties) {
        super(material, type, properties);
        this.regaliaType = type;
    }

    // Forge invokes this hook on clients. Never instantiate the renderer on the dedicated server.
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private RegaliaArmorRenderer renderer;

            @Override
            public HumanoidModel<?> getHumanoidArmorModel(
                    LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                if (renderer == null) {
                    renderer = new RegaliaArmorRenderer();
                }
                renderer.prepForRender(entity, stack, slot, original);
                return renderer;
            }
        });
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        if (regaliaType == Type.CHESTPLATE) {
            controllers.add(new AnimationController<RegaliaArmorItem>(this, "coat_sway_test", 6, state -> {
                if (!RegaliaConfig.CLOTH_MOTION.get() && RegaliaConfig.PREVIEW_COAT_ANIMATION.get()) {
                    return state.setAndContinue(SWAY_TEST);
                }
                return PlayState.STOP;
            }));
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
