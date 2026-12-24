package com.nightfall.weapons.combat;
import com.nightfall.weapons.NightfallWeaponsTest;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;
public final class WeaponEffects {
    private static final DeferredRegister<MobEffect> EFFECTS=DeferredRegister.create(ForgeRegistries.MOB_EFFECTS,NightfallWeaponsTest.MOD_ID);
    public static final RegistryObject<MobEffect> TRANSCEND=EFFECTS.register("transcendence",()->new MobEffect(MobEffectCategory.BENEFICIAL,0x9B54DF){});
    public static final RegistryObject<MobEffect> IMBUE=EFFECTS.register("imbued",()->new MobEffect(MobEffectCategory.BENEFICIAL,0xAE6BEE){});
    public static final RegistryObject<MobEffect> TEMPORAL=EFFECTS.register("temporal",()->new MobEffect(MobEffectCategory.HARMFUL,0x6945B0){}
        .addAttributeModifier(Attributes.MOVEMENT_SPEED,"1ab6dcfd-63a1-4267-8828-f3787caf92a1",-0.8,AttributeModifier.Operation.MULTIPLY_TOTAL)
        .addAttributeModifier(Attributes.ATTACK_SPEED,"8b8c48e3-e009-4d85-8dbb-b6dc59328a11",-0.8,AttributeModifier.Operation.MULTIPLY_TOTAL));
    public static void register(IEventBus b){EFFECTS.register(b);}
}
