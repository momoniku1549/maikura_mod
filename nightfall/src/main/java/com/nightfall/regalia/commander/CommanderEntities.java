package com.nightfall.regalia.commander;

import com.nightfall.regalia.NightfallRegalia;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

public final class CommanderEntities {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,NightfallRegalia.MOD_ID);
    public static final RegistryObject<EntityType<CommanderSpirit>> SPIRIT=TYPES.register("commander_spirit",
        ()->EntityType.Builder.of(CommanderSpirit::new,MobCategory.MISC).sized(.6f,1.9f).clientTrackingRange(8).updateInterval(3).build("nightfall:commander_spirit"));
    public static void register(IEventBus bus){
        TYPES.register(bus);
        bus.addListener(CommanderEntities::attributes);
    }
    private static void attributes(EntityAttributeCreationEvent e){
        e.put(SPIRIT.get(),Mob.createMobAttributes().add(Attributes.MAX_HEALTH,32).add(Attributes.MOVEMENT_SPEED,.32)
          .add(Attributes.FOLLOW_RANGE,24).add(Attributes.ATTACK_DAMAGE,8).add(Attributes.ATTACK_SPEED,1.6).add(Attributes.ARMOR_TOUGHNESS,0).add(Attributes.ARMOR,5).add(Attributes.KNOCKBACK_RESISTANCE,.4).build());
    }
}
