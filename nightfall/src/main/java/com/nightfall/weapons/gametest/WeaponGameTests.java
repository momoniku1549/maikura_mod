package com.nightfall.weapons.gametest;
import com.nightfall.weapons.*;
import com.nightfall.weapons.combat.*;
import static com.nightfall.weapons.combat.WeaponState.*;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NightfallWeaponsTest.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WeaponGameTests {
    static class ChargedPlayer extends FakePlayer {
        ChargedPlayer(net.minecraft.server.level.ServerLevel l,GameProfile profile){super(l,profile);}
        void fullAttack(){attackStrengthTicker=100;}
    }
    static ChargedPlayer player(GameTestHelper h) {
        ChargedPlayer p=new ChargedPlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"WeaponsTest"));
        Vec3 pos=h.absoluteVec(new Vec3(2.5,1,1.5));
        p.setPos(pos.x,pos.y,pos.z);
        // Structures can have rotation; orient to the actual absolute target position.
        Vec3 target=h.absoluteVec(new Vec3(2.5,1,3.5));
        Vec3 delta=target.subtract(pos);
        float yaw=(float)(Math.atan2(-delta.x,delta.z)*180/Math.PI);
        p.setYRot(yaw);p.yRotO=yaw;p.setYHeadRot(yaw);p.setXRot(0);p.xRotO=0;
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(NightfallWeaponsTest.RAPIER.get()));
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(NightfallWeaponsTest.DAGGER.get()));
        return p;
    }
    static Husk target(GameTestHelper h) {
        var mob=h.spawnWithNoFreeWill(EntityType.HUSK,new Vec3(2.5,1,3.5));
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        for(var slot:EquipmentSlot.values()) mob.setItemSlot(slot,ItemStack.EMPTY);
        return mob;
    }
    @GameTest(template="empty")
    public static void registryAndNormalAttack(GameTestHelper h) {
        var p=player(h);
        var rapier=p.getMainHandItem();var dagger=p.getOffhandItem();
        h.assertTrue(rapier.is(NightfallWeaponsTest.RAPIER.get())&&dagger.is(NightfallWeaponsTest.DAGGER.get()),"both items equipped");
        h.assertTrue(rapier.getMaxDamage()>0&&dagger.getMaxDamage()>0,"durability available");
        var rmod=rapier.getAttributeModifiers(EquipmentSlot.MAINHAND);
        var dmod=dagger.getAttributeModifiers(EquipmentSlot.MAINHAND);
        h.assertTrue(rmod.get(Attributes.ATTACK_DAMAGE).stream().mapToDouble(x->x.getAmount()).sum()==8D,"rapier damage modifier 8");
        h.assertTrue(dmod.get(Attributes.ATTACK_DAMAGE).stream().mapToDouble(x->x.getAmount()).sum()==3D,"dagger damage modifier 3");
        p.getAttributes().addTransientAttributeModifiers(rmod);
        Husk mob=target(h);
        float before=mob.getHealth();
        p.attack(mob);
        h.assertTrue(mob.getHealth()<before,"vanilla rapier attack deals damage");
        h.assertTrue(rapier.getDamageValue()==1,"rapier attack consumes durability");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void daggerOffhandAndCooldown(GameTestHelper h) {
        var p=player(h);var dagger=p.getOffhandItem();
        Husk mob=target(h);
        h.assertTrue(ParryingDagger.findTarget(h.getLevel(),p)==mob,"server-side ray sees target");
        float before=mob.getHealth();
        var r=NightfallWeaponsTest.DAGGER.get().use(h.getLevel(),p,InteractionHand.OFF_HAND);
        h.assertTrue(r.getResult().consumesAction(),"right click consumed with paired rapier");
        h.assertTrue(Math.abs(before-mob.getHealth()-4.0F)<0.001,"offhand deals 4 test damage");
        h.assertTrue(dagger.getDamageValue()==1,"offhand durability");
        h.assertTrue(p.getCooldowns().isOnCooldown(dagger.getItem()),"cooldown active");
        float after=mob.getHealth();
        var again=NightfallWeaponsTest.DAGGER.get().use(h.getLevel(),p,InteractionHand.OFF_HAND);
        h.assertTrue(!again.getResult().consumesAction()&&mob.getHealth()==after&&dagger.getDamageValue()==1,"cannot spam");
        h.setBlock(new BlockPos(2,2,2),Blocks.STONE);
        p.getCooldowns().removeCooldown(dagger.getItem());
        h.assertTrue(ParryingDagger.findTarget(h.getLevel(),p)==null,"wall blocks ray");
        NightfallWeaponsTest.DAGGER.get().use(h.getLevel(),p,InteractionHand.OFF_HAND);
        h.assertTrue(dagger.getDamageValue()==1,"miss does not damage item");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.STICK));
        p.getCooldowns().removeCooldown(dagger.getItem());
        h.assertTrue(!NightfallWeaponsTest.DAGGER.get().use(h.getLevel(),p,InteractionHand.OFF_HAND).getResult().consumesAction(),"not paired: action passes");
        h.succeed();
    }
    @GameTest(template="empty",batch="isolated_charge_finisher")
    public static void catalystChargeAndAbilities(GameTestHelper h) {
        var p=player(h);var catalyst=new ItemStack(NightfallWeaponsTest.CATALYST.get());p.setItemInHand(InteractionHand.OFF_HAND,catalyst);
        long t=CombatLogic.now(p);
        h.assertTrue(!CombatLogic.useCatalyst(p,false)&&charge(catalyst)==0,"reject insufficient mana");
        for(int i=0;i<6;i++)h.assertTrue(CombatLogic.gain(p,catalyst,t),"charge gain "+i);
        h.assertTrue(charge(catalyst)==6&&!CombatLogic.gain(p,catalyst,t),"cap");
        h.assertTrue(CombatLogic.useCatalyst(p,false)&&charge(catalyst)==4&&time(catalyst,IMBUE_END)==t+300,"imbue costs 2");
        h.assertTrue(!CombatLogic.useCatalyst(p,false)&&charge(catalyst)==4,"cooldown");
        h.assertTrue(CombatLogic.useCatalyst(p,true)&&charge(catalyst)==0&&time(catalyst,TIME_END)==t+160,"temporal costs 4");
        put(catalyst,CHARGE,6);CombatLogic.activateUltimate(p);
        h.assertTrue(upper(catalyst,t)&&charge(catalyst)==0&&time(catalyst,BROKEN_END)==t+3000,"ultimate lockout");
        h.assertTrue(!CombatLogic.gain(p,catalyst,t)&&!CombatLogic.useCatalyst(p,false),"no recharge or abilities during ultimate");
        h.runAfterDelay(11,()->{
            CombatLogic.activateUltimate(p);long n=CombatLogic.now(p);
            h.assertTrue(finisher(catalyst,n)==FIN_GATHER&&!starVisible(catalyst,n),"gather phase");
            h.assertTrue(!CombatLogic.gain(p,catalyst,n)&&!CombatLogic.startFinisher(p,false),"cannot recharge or cast prematurely");
        });
        h.runAfterDelay(30,()->{
            tick(p);long n=CombatLogic.now(p);
            h.assertTrue(finisher(catalyst,n)==FIN_READY&&starVisible(catalyst,n)&&p.getOffhandItem()==catalyst,"same catalyst visual dagger");
            h.assertTrue(CombatLogic.startFinisher(p,false)&&!CombatLogic.startFinisher(p,true),"one choice only");
        });
        h.runAfterDelay(41,()->{
            tick(p);h.assertTrue(finisher(catalyst,CombatLogic.now(p))==FIN_SLASH_RECOVERY,"slash recovery");
        });
        h.runAfterDelay(50,()->{
            tick(p);long n=CombatLogic.now(p);
            h.assertTrue(broken(catalyst,n)&&!upper(catalyst,n)&&time(catalyst,BROKEN_END)==n+2400,"finisher breaks");
            h.assertTrue(!CombatLogic.gain(p,catalyst,n),"broken cannot charge");
            var copy=catalyst.copy();h.assertTrue(broken(copy,n)&&charge(copy)==0&&get(copy,FIN_PHASE)==FIN_NONE,"state persists in copy");
            h.succeed();
        });
    }
    private static void tick(FakePlayer p){CombatLogic.playerTick(new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END,p));}

    private static boolean upper(ItemStack s,long t){return WeaponState.ultimate(s,t);}
    @GameTest(template="empty")
    public static void masteryComboAndSkill(GameTestHelper h){
        var p=player(h);var sword=p.getMainHandItem();
        h.assertTrue(level(sword)==1&&base(sword)==9&&sword.getMaxDamage()==2500,"base rapier");
        xp(sword,threshold(50));h.assertTrue(level(sword)==50&&Math.abs(base(sword)-13.9)<.001,"mastery");
        xp(sword,100000);h.assertTrue(level(sword)==100&&Math.abs(base(sword)-18.9)<.001,"level cap");
        put(sword,COMBO_UP,5);put(sword,SKILL_UP,5);
        var mob=target(h);p.getAttributes().addTransientAttributeModifiers(sword.getAttributeModifiers(EquipmentSlot.MAINHAND));
        long t=CombatLogic.now(p);
        put(sword,COMBO,5);putTime(sword,COMBO_END,t+160);
        h.assertTrue(Math.abs(comboBonus(sword,t)-1)<.001&&skillMultiplier(sword)==7.5,"max upgrade");
        CombatLogic.voidStrike(p);
        h.assertTrue(combo(sword,t)==0&&!mob.isAlive(),"skill consumes 5 and hits target");
        h.assertTrue(level(sword.copy())==100,"mastery persists");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void upgrades(GameTestHelper h){
        var p=player(h);var device=new ItemStack(NightfallWeaponsTest.CATALYST.get());
        p.setItemInHand(InteractionHand.OFF_HAND,device);
        var token=new ItemStack(NightfallWeaponsTest.UPGRADE1.get());p.setItemInHand(InteractionHand.MAIN_HAND,token);
        h.assertTrue(NightfallWeaponsTest.UPGRADE1.get().use(h.getLevel(),p,InteractionHand.MAIN_HAND).getResult().consumesAction()&&upgrade(device)==1&&token.isEmpty(),"stage one consumed");
        var wrong=new ItemStack(NightfallWeaponsTest.UPGRADE3.get());p.setItemInHand(InteractionHand.MAIN_HAND,wrong);
        h.assertTrue(!NightfallWeaponsTest.UPGRADE3.get().use(h.getLevel(),p,InteractionHand.MAIN_HAND).getResult().consumesAction()&&upgrade(device)==1&&!wrong.isEmpty(),"no skipping stages");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=140)
    public static void naturalRechargeAndStarter(GameTestHelper h){
        var p=player(h);p.getInventory().clearContent();
        h.assertTrue(CombatLogic.grantStarter(p)&&!CombatLogic.grantStarter(p),"starter exactly once");
        h.assertTrue(p.getInventory().countItem(NightfallWeaponsTest.RAPIER.get())==1,"one starter");
        var s=new ItemStack(NightfallWeaponsTest.CATALYST.get());put(s,UPGRADE,4);p.setItemInHand(InteractionHand.OFF_HAND,s);
        CombatLogic.playerTick(new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END,p));
        h.runAfterDelay(61,()->{
            CombatLogic.playerTick(new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END,p));
            h.assertTrue(charge(s)==1,"natural recharge at +4 after three seconds");
            h.succeed();
        });
    }
    @GameTest(template="empty")
    public static void recipeRegistrationAndHitCharge(GameTestHelper h){
        var p=player(h);var s=new ItemStack(NightfallWeaponsTest.CATALYST.get());p.setItemInHand(InteractionHand.OFF_HAND,s);
        var sword=p.getMainHandItem();p.getAttributes().addTransientAttributeModifiers(sword.getAttributeModifiers(EquipmentSlot.MAINHAND));
        var mob=target(h);p.attack(mob);
        h.assertTrue(charge(s)==1&&combo(sword,CombatLogic.now(p))==1&&xp(sword)>0,"normal attack grants both resources");
        for(String name:java.util.List.of("rapier","catalyst","night_shard","night_steel","night_core","eternal_core","combo_crystal","void_crystal","catalyst_upgrade_1","catalyst_upgrade_2","catalyst_upgrade_3","catalyst_upgrade_4")){
            h.assertTrue(h.getLevel().getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(NightfallWeaponsTest.MOD_ID,name)).isPresent(),"recipe "+name);
        }
        h.succeed();
    }

    static java.util.List<SummonedBladeEntity> blades(GameTestHelper h,FakePlayer p) {
        return h.getLevel().getEntitiesOfClass(SummonedBladeEntity.class,p.getBoundingBox().inflate(35),b->b.ownerId()==p.getId()&&!b.isRemoved());
    }
    @GameTest(template="empty",timeoutTicks=140,batch="isolated_blade_flight")
    public static void summonedBladesFlightAndCleanup(GameTestHelper h){
        var p=player(h);
        // Keep this test's target close and durable enough to observe the first volley.
        var mob=target(h);mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(800);mob.setHealth(800);
        var s=new ItemStack(NightfallWeaponsTest.CATALYST.get());put(s,CHARGE,6);p.setItemInHand(InteractionHand.OFF_HAND,s);
        float[] after=new float[1];
        long t=CombatLogic.now(p);CombatLogic.activateUltimate(p);
        h.assertTrue(blades(h,p).size()==6,"six actual entities spawned");
        h.assertTrue(blades(h,p).stream().allMatch(b->!b.isAttackable()&&!b.isPickable()&&!b.shouldBeSaved()),"non-collidable transient entities");
        h.runAfterDelay(16,()->{
            CombatLogic.playerTick(new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END,p));
            h.assertTrue(mob.getHealth()==800,"launch does not instantly damage");
            h.assertTrue(blades(h,p).stream().allMatch(b->b.phase()==SummonedBladeEntity.FLYING),"all six blades fly");
        });
        h.runAfterDelay(28,()->{
            h.assertTrue(mob.getHealth()<800&&mob.getHealth()>=728,"damage on arrival (at most 72): HP="+mob.getHealth()+" mob="+mob.position()+" blades="+blades(h,p).stream().map(b->b.phase()+":"+b.position()).toList());
            h.assertTrue(blades(h,p).size()==6&&blades(h,p).stream().allMatch(b->b.phase()==SummonedBladeEntity.RETURNING),"six blades return");
        });
        h.runAfterDelay(40,()->{
            h.assertTrue(blades(h,p).size()==6&&blades(h,p).stream().allMatch(b->b.phase()==SummonedBladeEntity.IDLE),"six blades back in formation");
            float before=mob.getHealth();after[0]=before;
            CombatLogic.activateUltimate(p);
            h.assertTrue(finisher(s,CombatLogic.now(p))==FIN_GATHER&&mob.getHealth()==before,"gather has no damage");
            h.assertTrue(blades(h,p).stream().allMatch(b->b.phase()==SummonedBladeEntity.GATHERING),"six blades gather");
        });
        h.runAfterDelay(59,()->{
            tick(p);h.assertTrue(blades(h,p).isEmpty()&&starVisible(s,CombatLogic.now(p)),"six blades replaced by dagger");
            h.assertTrue(CombatLogic.startFinisher(p,false),"slash selected");
        });
        h.runAfterDelay(70,()->{
            tick(p);h.assertTrue(Math.abs(mob.getHealth()-(after[0]-300))<.02,"exact slash impact: HP="+mob.getHealth()+" before="+after[0]);
            h.assertTrue(!CombatLogic.startFinisher(p,true),"cannot cast again");
        });
        h.runAfterDelay(79,()->{
            tick(p);h.assertTrue(blades(h,p).isEmpty()&&broken(s,CombatLogic.now(p)),"finisher cleanup");
            h.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=120,batch="isolated_thrust_armor")
    public static void starThrustAndArmor(GameTestHelper h){
        var p=player(h);var s=new ItemStack(NightfallWeaponsTest.CATALYST.get());
        put(s,UPGRADE,5);put(s,CHARGE,6);p.setItemInHand(InteractionHand.OFF_HAND,s);
        var mob=target(h);mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);mob.setHealth(1000);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(20);
        CombatLogic.activateUltimate(p);
        h.runAfterDelay(11,()->CombatLogic.activateUltimate(p));
        h.runAfterDelay(30,()->{
            tick(p);long n=CombatLogic.now(p);
            h.assertTrue(finisher(s,n)==FIN_READY,"thrust ready");
            h.assertTrue(!CombatLogic.gain(p,s,n),"no recharge");
            CombatLogic.voidStrike(p);
            h.assertTrue(finisher(s,n)==FIN_THRUST&&!CombatLogic.startFinisher(p,false),"V selects thrust only");
            h.assertTrue(mob.getHealth()==1000,"no premature damage");
        });
        h.runAfterDelay(61,()->{
            h.assertTrue(mob.getHealth()==1000,"no other damage before thrust");tick(p);h.assertTrue(Math.abs(mob.getHealth()-500)<.02,"thrust ignores armor: "+mob.getHealth());
            h.assertTrue(finisher(s,CombatLogic.now(p))==FIN_THRUST_RECOVERY,"thrust recovery");
        });
        h.runAfterDelay(70,()->{
            tick(p);long n=CombatLogic.now(p);
            h.assertTrue(broken(s,n)&&upgrade(s)==5&&charge(s)==0&&p.getOffhandItem()==s&&time(s,BROKEN_END)==n+repairTicks(s),"repair lock and upgrades persist");
            h.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=120,batch="isolated_thrust_wall")
    public static void starThrustWall(GameTestHelper h){
        var p=player(h);var s=new ItemStack(NightfallWeaponsTest.CATALYST.get());
        put(s,CHARGE,6);p.setItemInHand(InteractionHand.OFF_HAND,s);
        var mob=target(h);mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);mob.setHealth(1000);
        h.setBlock(new BlockPos(2,2,2),Blocks.STONE);
        h.setBlock(new BlockPos(2,1,2),Blocks.STONE);
        CombatLogic.activateUltimate(p);
        h.runAfterDelay(11,()->CombatLogic.activateUltimate(p));
        h.runAfterDelay(30,()->{tick(p);CombatLogic.voidStrike(p);});
        h.runAfterDelay(61,()->{
            tick(p);h.assertTrue(mob.getHealth()==1000,"wall blocks thrust");
            h.assertTrue(h.getBlockState(new BlockPos(2,2,2)).is(Blocks.STONE),"wall intact");
            h.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=1320)
    public static void starSelectionTimeout(GameTestHelper h){
        var p=player(h);var s=new ItemStack(NightfallWeaponsTest.CATALYST.get());
        put(s,CHARGE,6);p.setItemInHand(InteractionHand.OFF_HAND,s);CombatLogic.activateUltimate(p);
        h.runAfterDelay(11,()->CombatLogic.activateUltimate(p));
        h.runAfterDelay(30,()->{
            tick(p);long t=CombatLogic.now(p);
            h.assertTrue(dualActive(s,t)&&time(s,FIN_END)==t+1200,"second form lasts 60 seconds");
        });
        h.runAfterDelay(231,()->{tick(p);h.assertTrue(dualActive(s,CombatLogic.now(p)),"old 10 second deadline no longer applies");});
        h.runAfterDelay(1231,()->{
            tick(p);long n=CombatLogic.now(p);h.assertTrue(broken(s,n)&&finisher(s,n)==FIN_NONE,"selection timeout and break");
            h.assertTrue(!CombatLogic.startFinisher(p,false)&&blades(h,p).isEmpty(),"late packet cannot cast");h.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=160,batch="isolated_dual_damage")
    public static void starDualStrikeAndResonance(GameTestHelper h){
        var p=player(h);var sword=p.getMainHandItem();var s=new ItemStack(NightfallWeaponsTest.CATALYST.get());
        p.getAttributes().addTransientAttributeModifiers(sword.getAttributeModifiers(EquipmentSlot.MAINHAND));
        put(s,CHARGE,6);p.setItemInHand(InteractionHand.OFF_HAND,s);
        var mob=target(h);mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);mob.setHealth(1000);
        var pos=mob.position();Husk[] finalTarget=new Husk[1];float[] first=new float[1];int[] exp=new int[1],durability=new int[1],combos=new int[1];
        CombatLogic.activateUltimate(p);
        h.runAfterDelay(11,()->CombatLogic.activateUltimate(p));
        h.runAfterDelay(30,()->{
            tick(p);long t=CombatLogic.now(p);
            h.assertTrue(dualActive(s,t)&&time(s,FIN_END)==t+1200&&charge(s)==0,"60-sec second form");
            h.assertTrue(Math.abs(p.getAttributeValue(Attributes.ATTACK_DAMAGE)-30)<.01,"+150 percent second-form attack");
            h.assertTrue(Math.abs(p.getAttributeValue(Attributes.ATTACK_SPEED)-4.55)<.01,"+75 percent second-form speed");
            p.fullAttack();p.attack(mob);first[0]=1000-mob.getHealth();
            exp[0]=xp(sword);durability[0]=sword.getDamageValue();combos[0]=combo(sword,t);
            h.assertTrue(first[0]>0&&resonance(s,t)==0,"first strike before followup");
            h.assertTrue(finisher(s,t)==FIN_READY,"normal left click not a finisher");
        });
        h.runAfterDelay(31,()->{tick(p);h.assertTrue(Math.abs(mob.getHealth()-(1000-first[0]))<.01,"no early follow-up");});
        h.runAfterDelay(32,()->{
            tick(p);long t=CombatLogic.now(p);
            h.assertTrue(Math.abs(mob.getHealth()-(1000-1.75F*first[0]))<.05,"75 percent followup through hurt cooldown: "+mob.getHealth()+" first:"+first[0]);
            h.assertTrue(resonance(s,t)==1&&xp(sword)==exp[0]&&sword.getDamageValue()==durability[0]&&combo(sword,t)==combos[0],"one resonance, no duplicate mastery/combo/durability");
            h.assertTrue(charge(s)==0,"no mana from two hits");
            h.assertTrue(Math.abs(p.getAttributeValue(Attributes.ATTACK_DAMAGE)-33)<.01,"resonance boosts attack");
        });
        // Five additional independent charged attacks; 14 ticks exceeds hurt cooldown.
        for(int i=0;i<5;i++){
            final int count=i+2,at=47+i*14;
            h.runAfterDelay(at,()->{mob.setPos(pos.x,pos.y,pos.z);mob.setDeltaMovement(Vec3.ZERO);p.fullAttack();p.attack(mob);});
            h.runAfterDelay(at+2,()->{tick(p);h.assertTrue(resonance(s,CombatLogic.now(p))==count,"one stack per successful double hit: "+count);});
        }
        h.runAfterDelay(120,()->{
            tick(p);long t=CombatLogic.now(p);
            h.assertTrue(resonance(s,t)==6&&Math.abs(resonancePower(s,t)-1.6F)<.001,"six stack cap");
            mob.discard();finalTarget[0]=target(h);finalTarget[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);finalTarget[0].setHealth(1000);
            h.assertTrue(CombatLogic.useCatalyst(p,false)&&finisher(s,t)==FIN_SLASH,"right click initiates terminus instead of imbue");
            h.assertTrue(!CombatLogic.startFinisher(p,true),"cannot double cast");
        });
        h.runAfterDelay(131,()->{tick(p);h.assertTrue(Math.abs(finalTarget[0].getHealth()-520)<.04,"480 damage max-resonance slash: "+finalTarget[0].getHealth());});
        h.runAfterDelay(140,()->{tick(p);h.assertTrue(broken(s,CombatLogic.now(p))&&resonance(s,CombatLogic.now(p))==0,"recover, break, clear resonance");h.succeed();});
    }
    @GameTest(template="empty",timeoutTicks=300,batch="isolated_resonance_expire")
    public static void starResonanceTimeoutAndNoSpam(GameTestHelper h){
        var p=player(h);var sword=p.getMainHandItem();var s=new ItemStack(NightfallWeaponsTest.CATALYST.get());
        p.getAttributes().addTransientAttributeModifiers(sword.getAttributeModifiers(EquipmentSlot.MAINHAND));
        put(s,CHARGE,6);p.setItemInHand(InteractionHand.OFF_HAND,s);
        var mob=target(h);mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);mob.setHealth(1000);
        var pos=mob.position();float[] hp=new float[1];
        CombatLogic.activateUltimate(p);h.runAfterDelay(11,()->CombatLogic.activateUltimate(p));
        h.runAfterDelay(30,()->{tick(p);p.fullAttack();p.attack(mob);});
        h.runAfterDelay(32,()->{tick(p);h.assertTrue(resonance(s,CombatLogic.now(p))==1,"resonance earned");});
        h.runAfterDelay(50,()->{
            mob.setPos(pos.x,pos.y,pos.z);mob.setDeltaMovement(Vec3.ZERO);p.resetAttackStrengthTicker();p.attack(mob);hp[0]=mob.getHealth();
        });
        h.runAfterDelay(52,()->{tick(p);h.assertTrue(mob.getHealth()==hp[0]&&resonance(s,CombatLogic.now(p))==1,"low-charge spam cannot trigger follow-up");});
        h.runAfterDelay(60,()->{
            mob.setPos(pos.x,pos.y,pos.z);mob.setDeltaMovement(Vec3.ZERO);p.fullAttack();p.attack(mob);hp[0]=mob.getHealth();
            h.setBlock(new BlockPos(2,2,2),Blocks.STONE);h.setBlock(new BlockPos(2,1,2),Blocks.STONE);
        });
        h.runAfterDelay(62,()->{tick(p);h.assertTrue(mob.getHealth()==hp[0]&&resonance(s,CombatLogic.now(p))==1,"followup cannot go through a new wall");});
        h.runAfterDelay(193,()->{tick(p);long t=CombatLogic.now(p);h.assertTrue(resonance(s,t)==0&&dualActive(s,t),"only resonance expires after eight seconds");h.succeed();});
    }
    @GameTest(template="empty",timeoutTicks=120,batch="isolated_resonance_thrust")
    public static void starMaxResonanceThrust(GameTestHelper h){
        var p=player(h);var s=new ItemStack(NightfallWeaponsTest.CATALYST.get());
        put(s,CHARGE,6);p.setItemInHand(InteractionHand.OFF_HAND,s);
        var mob=target(h);mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);mob.setHealth(1000);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(20);
        CombatLogic.activateUltimate(p);h.runAfterDelay(11,()->CombatLogic.activateUltimate(p));
        h.runAfterDelay(30,()->{
            tick(p);long t=CombatLogic.now(p);put(s,RESONANCE,6);putTime(s,RESONANCE_END,t+1);
            CombatLogic.voidStrike(p);h.assertTrue(finisher(s,t)==FIN_THRUST,"V cast");
        });
        h.runAfterDelay(61,()->{
            tick(p);h.assertTrue(Math.abs(mob.getHealth()-200)<.03,"800 damage at max resonance: "+mob.getHealth());h.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=120,batch="isolated_followup_swap")
    public static void starFollowupCancelOnSwap(GameTestHelper h){
        var p=player(h);var sword=p.getMainHandItem();var s=new ItemStack(NightfallWeaponsTest.CATALYST.get());
        p.getAttributes().addTransientAttributeModifiers(sword.getAttributeModifiers(EquipmentSlot.MAINHAND));
        put(s,CHARGE,6);p.setItemInHand(InteractionHand.OFF_HAND,s);
        var mob=target(h);mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);mob.setHealth(1000);
        float[] hp=new float[1];CombatLogic.activateUltimate(p);h.runAfterDelay(11,()->CombatLogic.activateUltimate(p));
        h.runAfterDelay(30,()->{tick(p);p.fullAttack();p.attack(mob);hp[0]=mob.getHealth();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.STICK));});
        h.runAfterDelay(32,()->{tick(p);h.assertTrue(mob.getHealth()==hp[0]&&broken(s,CombatLogic.now(p)),"swap cancels pending strike and breaks");h.succeed();});
    }
    @GameTest(template="empty",timeoutTicks=100)
    public static void starCancelOnRapierSwap(GameTestHelper h){
        var p=player(h);var s=new ItemStack(NightfallWeaponsTest.CATALYST.get());
        put(s,CHARGE,6);put(s,UPGRADE,3);p.setItemInHand(InteractionHand.OFF_HAND,s);CombatLogic.activateUltimate(p);
        h.runAfterDelay(11,()->CombatLogic.activateUltimate(p));
        h.runAfterDelay(30,()->{
            tick(p);h.assertTrue(starVisible(s,CombatLogic.now(p)),"ready");
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(NightfallWeaponsTest.RAPIER.get()));
            h.assertTrue(!CombatLogic.startFinisher(p,true),"different rapier cannot cast");tick(p);
            h.assertTrue(broken(s,CombatLogic.now(p))&&upgrade(s)==3&&p.getOffhandItem()==s&&blades(h,p).isEmpty(),"swap triggers safe break");
            h.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=80)
    public static void summonedBladesCancelOnUnequip(GameTestHelper h){
        var p=player(h);var s=new ItemStack(NightfallWeaponsTest.CATALYST.get());put(s,CHARGE,6);p.setItemInHand(InteractionHand.OFF_HAND,s);
        CombatLogic.activateUltimate(p);
        h.assertTrue(blades(h,p).size()==6,"six swords before unequip");
        p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        CombatLogic.playerTick(new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END,p));
        h.runAfterDelay(3,()->{
            h.assertTrue(blades(h,p).isEmpty(),"unequipping leaves no entities");
            h.succeed();
        });
    }

    @GameTest(template="empty")
    public static void catalystUseResultNoSwing(GameTestHelper h){
        var p=player(h);var s=new ItemStack(NightfallWeaponsTest.CATALYST.get());p.setItemInHand(InteractionHand.OFF_HAND,s);
        var item=NightfallWeaponsTest.CATALYST.get();
        var empty=item.use(h.getLevel(),p,InteractionHand.OFF_HAND);
        h.assertTrue(!empty.getResult().consumesAction()&&!empty.getResult().shouldSwing(),"insufficient charge does not animate");
        put(s,CHARGE,6);
        var cast=item.use(h.getLevel(),p,InteractionHand.OFF_HAND);
        h.assertTrue(cast.getResult().consumesAction()&&!cast.getResult().shouldSwing()&&charge(s)==4,"successful cast consumes two without swing");
        var retry=item.use(h.getLevel(),p,InteractionHand.OFF_HAND);
        h.assertTrue(!retry.getResult().consumesAction()&&!retry.getResult().shouldSwing()&&charge(s)==4,"cooldown fails silently visually without cost");
        p.setShiftKeyDown(true);
        var temporal=item.use(h.getLevel(),p,InteractionHand.OFF_HAND);
        h.assertTrue(temporal.getResult().consumesAction()&&!temporal.getResult().shouldSwing()&&charge(s)==0,"sneak temporal remains usable and costs four");
        h.succeed();
    }
}
