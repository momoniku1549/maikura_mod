package com.nightfall.regalia.gametest;

import com.nightfall.regalia.NightfallRegalia;
import com.nightfall.regalia.commander.*;
import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.gametest.*;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder(NightfallRegalia.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CommanderGameTests {
    private static ServerPlayer player(GameTestHelper h){
        var level=h.getLevel();
        ServerPlayer p=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"commander-test")){
            @Override public void displayClientMessage(Component message,boolean overlay){}
            @Override public void playSound(SoundEvent sound,float volume,float pitch){}
        };
        var pos=h.absolutePos(new BlockPos(0,2,0));p.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        var items=List.of(NightfallRegalia.COMMANDER_CAP.get(),NightfallRegalia.COMMANDER_JACKET.get(),NightfallRegalia.COMMANDER_TROUSERS.get(),NightfallRegalia.COMMANDER_BOOTS.get());
        for(int i=0;i<4;i++){
            var stack=new ItemStack(items.get(i));var slot=CommanderProgress.SLOTS[i];
            p.setItemSlot(slot,stack);
            // Mock server players do not receive regular entity ticks: apply the
            // same vanilla equipment modifiers explicitly, once, for the assertion.
            p.getAttributes().addTransientAttributeModifiers(stack.getAttributeModifiers(slot));
        }
        CommanderCombat.refresh(p);return p;
    }
    private static void approx(GameTestHelper h,double actual,double expected,String message){
        h.assertTrue(Math.abs(actual-expected)<.01,message+" got "+actual+" expected "+expected);
    }
    @GameTest(template="empty")
    public static void commanderPromotion(GameTestHelper h){
        ServerPlayer p=player(h);
        h.assertTrue(CommanderProgress.full(p)&&CommanderProgress.rank(p)==0,"new player begins rank zero");
        approx(h,p.getAttributeValue(Attributes.ARMOR),7,"cadet armor");
        var jacket=p.getItemBySlot(EquipmentSlot.CHEST);jacket.enchant(Enchantments.MENDING,1);jacket.setDamageValue(19);
        h.assertTrue(!CommanderProgress.promote(p),"unearned promotion rejected");
        for(int target=1;target<=5;target++){
            CommanderProgress.ready(p);var req=CommanderRules.requirement(target);
            h.assertTrue(CommanderProgress.enough(p,req),"ready sets all requirements rank "+target);
            if(target==1){
                var mat=req.materials().get(0);var item=CommanderRules.item(mat.id());
                for(var stack:p.getInventory().items)if(stack.is(item)){stack.shrink(1);break;}
                int gold=CommanderProgress.count(p,Items.GOLD_INGOT);
                h.assertTrue(!CommanderProgress.promote(p)&&CommanderProgress.rank(p)==0,"missing material rejected");
                h.assertTrue(CommanderProgress.count(p,Items.GOLD_INGOT)==gold,"failed promotion never consumes other materials");
                CommanderProgress.ready(p);
            }
            int[] before=req.materials().stream().mapToInt(m->CommanderProgress.count(p,CommanderRules.item(m.id()))).toArray();
            h.assertTrue(CommanderProgress.promote(p)&&CommanderProgress.rank(p)==target,"promotion "+target);
            for(int i=0;i<before.length;i++){
                var mat=req.materials().get(i);h.assertTrue(CommanderProgress.count(p,CommanderRules.item(mat.id()))==before[i]-mat.count(),"exact material debit "+target);
            }
            approx(h,p.getAttributeValue(Attributes.ARMOR),Arrays.stream(CommanderRules.DEFENSE[target]).sum(),"rank armor "+target);
            approx(h,p.getAttributeValue(Attributes.ARMOR_TOUGHNESS),4*CommanderRules.TOUGHNESS[target],"rank toughness "+target);
        }
        h.assertTrue(!CommanderProgress.promote(p),"maximum rank bounded");
        h.assertTrue(jacket.getDamageValue()==19&&net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(Enchantments.MENDING,jacket)==1,"item wear and enchantment not rewritten");
        approx(h,p.getMaxHealth(),40,"marshal extra health");
        approx(h,p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),1,"marshal knockback immunity");
        var copy=player(h);CommanderProgress.copy(p,copy);CommanderCombat.refresh(copy);
        h.assertTrue(CommanderProgress.rank(copy)==5&&CommanderProgress.kills(copy)==CommanderProgress.kills(p)&&CommanderProgress.types(copy).equals(CommanderProgress.types(p)),"clone retains rank and kills");
        var tag=new CompoundTag();p.saveWithoutId(tag);
        var saved=tag.getCompound("ForgeData").getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).getCompound("NightfallCommander");
        h.assertTrue(saved.getInt("Rank")==5&&saved.getInt("Kills")>=3000,"Forge persistence saves rank and records");
        p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);p.getAttributes().removeAttributeModifiers(jacket.getAttributeModifiers(EquipmentSlot.CHEST));CommanderCombat.refresh(p);
        h.assertTrue(!CommanderProgress.full(p)&&p.getMaxHealth()==20,"removal disables full-set HP");
        h.assertTrue(CommanderProgress.rank(p)==5,"removal does not demote");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void commanderCombat(GameTestHelper h){
        ServerPlayer p=player(h);CommanderProgress.testRank(p,3);p.setHealth(8);
        var zombie=EntityType.ZOMBIE.create(h.getLevel());var wither=EntityType.WITHER.create(h.getLevel());var cow=EntityType.COW.create(h.getLevel());
        h.assertTrue(zombie!=null&&wither!=null&&cow!=null,"test actors");
        h.assertTrue(!CommanderRules.isBoss(EntityType.ZOMBIE)&&CommanderRules.isBoss(EntityType.WITHER)&&CommanderRules.isBoss(EntityType.ENDER_DRAGON),"boss registry rules");
        h.assertTrue(CommanderRules.requirement(5).kinds()<=CommanderRules.installedBossIds().size(),"vanilla attainable distinct boss requirement");
        for(int i=0;i<11;i++)CommanderCombat.damage(new LivingDamageEvent(zombie,p.damageSources().playerAttack(p),1));
        h.assertTrue(CommanderProgress.stacks(p)==10,"battle stacks capped");
        h.assertTrue(CommanderProgress.desperate(p),"last stand low-health trigger");
        var strike=new LivingHurtEvent(zombie,p.damageSources().playerAttack(p),10);CommanderCombat.hurt(strike);
        approx(h,strike.getAmount(),10*1.18*1.2*1.5,"outgoing combat multiplier");
        var incoming=new LivingHurtEvent(p,zombie.damageSources().mobAttack(zombie),10);CommanderCombat.hurt(incoming);
        approx(h,incoming.getAmount(),10*.83*.7,"incoming reduction multiplied");
        int kills=CommanderProgress.kills(p);float before=p.getHealth();
        CommanderCombat.death(new LivingDeathEvent(zombie,p.damageSources().playerAttack(p)));
        h.assertTrue(CommanderProgress.kills(p)==kills+1&&p.getHealth()>before,"hostile kill credited and heals");
        CommanderCombat.death(new LivingDeathEvent(cow,p.damageSources().playerAttack(p)));
        h.assertTrue(CommanderProgress.kills(p)==kills+1,"passive livestock excluded");
        CommanderCombat.death(new LivingDeathEvent(wither,p.damageSources().playerAttack(p)));
        h.assertTrue(CommanderProgress.bosses(p)==1&&CommanderProgress.types(p).size()==1,"boss type recorded");
        approx(h,p.getHealth(),p.getMaxHealth(),"boss kill heals full");
        CommanderCombat.death(new LivingDeathEvent(wither,p.damageSources().playerAttack(p)));
        h.assertTrue(CommanderProgress.bosses(p)==2&&CommanderProgress.types(p).size()==1,"duplicate boss type not counted twice");
        h.assertTrue(!CommanderProgress.desperate(p),"last stand clears at high health");
        var fall=new LivingFallEvent(p,10,1);CommanderCombat.fall(fall);approx(h,fall.getDamageMultiplier(),.32,"rank 3 fall reduction");
        CommanderProgress.testRank(p,5);
        fall=new LivingFallEvent(p,10,1);CommanderCombat.fall(fall);h.assertTrue(fall.isCanceled(),"marshal fall immunity");
        var fire=new LivingAttackEvent(p,p.damageSources().lava(),10);CommanderCombat.attack(fire);h.assertTrue(fire.isCanceled(),"marshal fire immunity");
        p.setHealth(2);var damage=new LivingDamageEvent(p,zombie.damageSources().mobAttack(zombie),100);CommanderCombat.damage(damage);
        h.assertTrue(damage.getAmount()==0&&CommanderProgress.reviveCooldown(p)==3600&&CommanderProgress.invulnerable(p),"lethal attack prevented once");
        approx(h,p.getHealth(),p.getMaxHealth()*.5,"revival restores half health");
        var attack=new LivingAttackEvent(p,zombie.damageSources().mobAttack(zombie),10);CommanderCombat.attack(attack);h.assertTrue(attack.isCanceled(),"five-second immunity");
        CommanderProgress.data(p).putLong("InvulnerableUntil",0);
        var lethalAgain=new LivingDamageEvent(p,zombie.damageSources().mobAttack(zombie),200);CommanderCombat.damage(lethalAgain);
        h.assertTrue(lethalAgain.getAmount()==200,"revival cooldown cannot be bypassed");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void commanderSkills(GameTestHelper h){
        ServerPlayer p=player(h);CommanderProgress.testRank(p,4);
        h.assertTrue(!CommanderCombat.activate(p),"skills locked until rank five");
        CommanderProgress.testRank(p,5);p.setHealth(p.getMaxHealth());
        var zombie=EntityType.ZOMBIE.create(h.getLevel());zombie.moveTo(p.getX()+2,p.getY(),p.getZ(),0,0);h.getLevel().addFreshEntity(zombie);
        for(var skill:CommanderRules.Skill.values()){
            CommanderProgress.resetCooldowns(p);CommanderProgress.select(p,skill.ordinal());
            h.assertTrue(CommanderCombat.activate(p)&&CommanderProgress.active(p)==skill.ordinal(),"skill "+skill);
            h.assertTrue(CommanderProgress.activeTicks(p)==skill.seconds*20&&CommanderProgress.cooldown(p)==(skill.seconds+skill.cooldown)*20,"duration shared cooldown "+skill);
            CommanderProgress.select(p,(skill.ordinal()+1)%4);
            h.assertTrue(!CommanderCombat.activate(p)&&CommanderProgress.active(p)==skill.ordinal(),"switch cannot bypass cooldown");
            CommanderCombat.updateAuras(List.of(p));
            if(skill==CommanderRules.Skill.COMMAND){
                var hurt=new LivingHurtEvent(zombie,p.damageSources().playerAttack(p),10);CommanderCombat.hurt(hurt);
                approx(h,hurt.getAmount(),10*1.2*1.5*1.3,"command damage aura");
            }
            if(skill==CommanderRules.Skill.DOMAIN){
                var heal=new LivingHealEvent(zombie,5);CommanderCombat.healed(heal);h.assertTrue(heal.isCanceled(),"domain denies enemy healing");
                var hurt=new LivingHurtEvent(zombie,p.damageSources().playerAttack(p),10);CommanderCombat.hurt(hurt);
                approx(h,hurt.getAmount(),10*1.2*1.3*1.3,"domain damage vulnerability");
                var weak=new LivingHurtEvent(p,zombie.damageSources().mobAttack(zombie),10);CommanderCombat.hurt(weak);
                approx(h,weak.getAmount(),10*.6*.75,"domain attack debuff");
            }
            if(skill==CommanderRules.Skill.FORTRESS){
                var status=new MobEffectEvent.Applicable(p,new MobEffectInstance(MobEffects.POISON,100));CommanderCombat.status(status);
                h.assertTrue(status.getResult()==Event.Result.DENY,"fortress blocks harmful status");
                var hurt=new LivingHurtEvent(p,zombie.damageSources().mobAttack(zombie),10);CommanderCombat.hurt(hurt);
                approx(h,hurt.getAmount(),10*.8*.75*.2,"fortress reduction multiplicative");
            }
            if(skill==CommanderRules.Skill.LEGION){
                var spirits=h.getLevel().getEntitiesOfClass(CommanderSpirit.class,p.getBoundingBox().inflate(8),s->s.serves(p));
                h.assertTrue(spirits.size()==4,"legion creates four real entities");
                h.assertTrue(spirits.stream().filter(s->s.getMainHandItem().is(Items.BOW)).count()==1,"one archer");
                h.assertTrue(spirits.stream().filter(s->s.getOffhandItem().is(Items.SHIELD)).count()==1,"one shield guard");
                spirits.forEach(Entity::discard);
            }
        }
        CommanderProgress.resetCooldowns(p);CommanderCombat.updateAuras(List.of());
        h.assertTrue(CommanderProgress.active(p)==-1&&CommanderProgress.cooldown(p)==0,"test reset clears skill cooldown");
        zombie.discard();h.succeed();
    }
    @GameTest(template="empty")
    public static void commanderSpiritReference(GameTestHelper h){
        ServerPlayer p=player(h);CommanderProgress.testRank(p,5);
        double[] hp={.8,.6,1.5},attack={1,.75,.5},defense={.8,.6,1};
        for(int role=0;role<3;role++){
            p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
            p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(20);
            p.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(2.5);
            var soldier=CommanderEntities.SPIRIT.get().create(h.getLevel());
            soldier.appoint(p,role,123,CommanderProgress.now(p)+1200);
            approx(h,soldier.getMaxHealth(),p.getMaxHealth()*hp[role],"role HP");
            approx(h,soldier.getAttributeValue(Attributes.ATTACK_DAMAGE),20*attack[role],"role attack");
            approx(h,soldier.getAttributeValue(Attributes.ARMOR),p.getAttributeValue(Attributes.ARMOR)*defense[role],"role armor");
            approx(h,soldier.getAttributeValue(Attributes.ARMOR_TOUGHNESS),p.getAttributeValue(Attributes.ARMOR_TOUGHNESS)*defense[role],"role toughness");
            h.assertTrue(soldier.getMainHandItem().getAttributeModifiers(EquipmentSlot.MAINHAND).isEmpty(),"visual weapons add no attack");
            var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            soldier.writeSpawnData(buf);
            var replica=CommanderEntities.SPIRIT.get().create(h.getLevel());replica.readSpawnData(buf);
            h.assertTrue(replica.role()==role&&replica.serves(p)&&!buf.isReadable(),"client receives role and owner");
            buf.release();
            h.assertTrue(soldier.getAddEntityPacket() instanceof net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket,"Forge spawn packet");
            var saved=new CompoundTag();soldier.saveWithoutId(saved);
            replica.load(saved);h.assertTrue(replica.role()==role&&replica.serves(p),"saved entity retains role and owner");
            soldier.setHealth(soldier.getMaxHealth()*.4f);
            p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
            p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(36);
            soldier.updateCommanderStats(p,false);
            approx(h,soldier.getMaxHealth(),p.getMaxHealth()*hp[role],"changed owner HP");
            approx(h,soldier.getHealth()/soldier.getMaxHealth(),.4,"preserve wounded fraction");
            approx(h,soldier.getAttributeValue(Attributes.ATTACK_DAMAGE),36*attack[role],"changed owner attack");
            soldier.discard();replica.discard();
        }
        h.succeed();
    }
    @GameTest(template="empty")
    public static void commanderRecipes(GameTestHelper h){
        var recipes=h.getLevel().getRecipeManager();
        for(String name:List.of("black_silk","commander_cap","commander_jacket","commander_trousers","commander_boots")){
            var recipe=recipes.byKey(new ResourceLocation("nightfall",name)).orElseThrow();
            var result=recipe.getResultItem(h.getLevel().registryAccess());
            h.assertTrue(result.is(ForgeRegistries.ITEMS.getValue(new ResourceLocation("nightfall",name))),"loaded recipe output "+name);
            h.assertTrue(result.getCount()==(name.equals("black_silk")?4:1),"recipe result count");
        }
        h.succeed();
    }
}
