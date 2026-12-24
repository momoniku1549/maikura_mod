package com.nightfall.weapons.gametest;
import com.nightfall.weapons.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.gametest.*;
@GameTestHolder(NightfallWeaponsTest.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BloodGameTests {
 @GameTest(template="empty") public static void bloodForms(GameTestHelper h){
    var p=WeaponGameTests.player(h);var s=new ItemStack(NightfallWeaponsTest.BLOOD.get());
    var prev=p.getMainHandItem().copy();BloodBlade.toggle(p);h.assertTrue(ItemStack.matches(prev,p.getMainHandItem()),"unrelated item unchanged");
    p.setItemInHand(InteractionHand.MAIN_HAND,s);
    h.assertTrue(!com.nightfall.weapons.combat.BloodTrail.swingFlame(s),"No amber flame");
    var m=s.getAttributeModifiers(EquipmentSlot.MAINHAND);
    h.assertTrue(m.get(Attributes.ATTACK_DAMAGE).iterator().next().getAmount()==9,"amber");
    if(net.minecraftforge.fml.ModList.get().isLoaded("slashblade")){
        testLink(h,p,s);
        return;
    }
    BloodBlade.toggle(p);long t=p.level().getGameTime();
    h.assertTrue(com.nightfall.weapons.combat.BloodTrail.swingFlame(s),"Standalone katana flame");
    h.assertTrue(BloodBlade.open(s)&&BloodBlade.progress(s,t+8,0)==.5f&&BloodBlade.progress(s,t+16,0)==1,"transform");
    BloodBlade.toggle(p);h.assertTrue(BloodBlade.open(s),"cooldown");
    var n=s.getAttributeModifiers(EquipmentSlot.MAINHAND);
    h.assertTrue(n.get(ForgeMod.ENTITY_REACH.get()).iterator().next().getAmount()==3,"reach");
    p.getAttributes().addTransientAttributeModifiers(n);
    var mob=WeaponGameTests.target(h);p.fullAttack();float before=mob.getHealth();p.attack(mob);
    h.assertTrue(mob.getHealth()<before&&s.getDamageValue()==1,"melee and durability");
    p.getCooldowns().removeCooldown(s.getItem());BloodBlade.toggle(p);
    h.assertTrue(!BloodBlade.open(s)&&BloodBlade.progress(s,t+17,0)==0&&s.getDamageValue()==1,"return");
    h.succeed();
 }

 private static Object state(ItemStack s) throws ReflectiveOperationException {
    var type=Class.forName("mods.flammpfeil.slashblade.item.ItemSlashBlade");
    var key=(net.minecraftforge.common.capabilities.Capability<?>)type.getField("BLADESTATE").get(null);
    return s.getCapability(key).resolve().orElseThrow();
 }
 private static void testLink(GameTestHelper h,net.minecraft.server.level.ServerPlayer p,ItemStack s) {
    try {
        s.setDamageValue(7);
        s.setHoverName(net.minecraft.network.chat.Component.literal("My Sword"));
        var api=Class.forName("mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState");
        var blood=s.getItem();
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(NightfallWeaponsTest.CATALYST.get()));
        int size=0;
        for(int i=0;i<4;i++){
            BloodBlade.toggle(p);
            ItemStack blade=p.getMainHandItem();
            h.assertTrue(BloodLink.linked(blade),"SlashBlade conversion: "+blade);
            h.assertTrue(BloodLink.linked(ItemStack.of(blade.save(new net.minecraft.nbt.CompoundTag()))),"save link");
            h.assertTrue(blade.getShareTag().contains("NightfallBloodOrigin"),"client marker");
            var cap=state(blade);
            h.assertTrue(api.getMethod("getColorCode").invoke(cap).equals(0xffdc082d),"blood colour");
            h.assertTrue(api.getMethod("getSlashArtsKey").invoke(cap).toString().equals("slashblade:void_slash"),"Slash art");
            h.assertTrue(api.getMethod("getSlashArts").invoke(cap)!=null,"registered art");
            h.assertTrue(api.getMethod("getComboRoot").invoke(cap)!=null,"combo root");
            h.assertTrue(api.getMethod("getModel").invoke(cap).toString().contains("crimson.obj"),"model");
            if(i==0){
                api.getMethod("setColorCode",int.class).invoke(cap,0xff3333ff);
                api.getMethod("setKillCount",int.class).invoke(cap,37);
                api.getMethod("setDamage",int.class).invoke(cap,11);
            }
            h.assertTrue(api.getMethod("getKillCount").invoke(cap).equals(37),"kill count");
            h.assertTrue(api.getMethod("getDamage").invoke(cap).equals(11),"damage");
            BloodBlade.toggle(p);
            h.assertTrue(p.getMainHandItem()==blade,"cooldown");
            p.getCooldowns().removeCooldown(blood);
            BloodBlade.toggle(p);
            var restored=p.getMainHandItem();
            h.assertTrue(!com.nightfall.weapons.combat.BloodTrail.swingFlame(restored),"No restored sword flame");
            h.assertTrue(restored.is(blood)&&restored.getDamageValue()==7&&restored.getHoverName().getString().equals("My Sword"),"restore original");
            var data=restored.save(new net.minecraft.nbt.CompoundTag());
            if(i==0)size=data.toString().length();
            h.assertTrue(data.toString().length()<=size+64,"nested state");
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.of(data));
            p.getCooldowns().removeCooldown(blood);
        }
        BloodBlade.toggle(p);
        var blade=p.getMainHandItem();
        var cap=state(blade);
            h.assertTrue(api.getMethod("getColorCode").invoke(cap).equals(0xffdc082d),"blood colour");
        p.setOnGround(true);
        var arts=api.getMethod("getSlashArts").invoke(cap);
        var artCombo=arts.getClass().getMethod("getComboState",net.minecraft.world.entity.LivingEntity.class).invoke(arts,p);
        blade.use(p.level(),p,InteractionHand.MAIN_HAND);
        var combo=api.getMethod("getComboSeq").invoke(cap);
        h.assertTrue(!combo.toString().endsWith(":none")&&!artCombo.toString().endsWith(":none"),"native combo with catalyst");
        com.mojang.logging.LogUtils.getLogger().info("Nightfall link verified: combo={} art={}",combo,artCombo);
        h.assertTrue(blade.isEnchanted(),"charged attacks require enchantment");
        h.runAfterDelay(32,()->{
            try {
                blade.releaseUsing(p.level(),p,blade.getUseDuration()-32);
                var special=api.getMethod("getComboSeq").invoke(cap);
                com.mojang.logging.LogUtils.getLogger().info("Nightfall charge release: {}",special);
                h.assertTrue(special.equals(artCombo),"release triggered "+special+" expected "+artCombo);
                p.stopUsingItem();
                h.succeed();
            }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        });
    }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
 }
}
