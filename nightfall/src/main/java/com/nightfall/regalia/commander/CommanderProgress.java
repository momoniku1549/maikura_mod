package com.nightfall.regalia.commander;

import com.nightfall.regalia.item.CommanderArmorItem;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.sounds.SoundEvents;

/** Player-owned, save-persistent rank, counters and cooldowns. Server is authoritative. */
public final class CommanderProgress {
    public static final EquipmentSlot[] SLOTS={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
    private static final String KEY="NightfallCommander";
    public static CompoundTag data(Player p){
        var root=p.getPersistentData();
        if(!root.contains(Player.PERSISTED_NBT_TAG,Tag.TAG_COMPOUND))root.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        var persistent=root.getCompound(Player.PERSISTED_NBT_TAG);
        if(!persistent.contains(KEY,Tag.TAG_COMPOUND))persistent.put(KEY,new CompoundTag());
        return persistent.getCompound(KEY);
    }
    public static void copy(Player old,Player p){
        var d=data(p);var original=data(old);
        for(String k:original.getAllKeys())d.put(k,original.get(k).copy());
        clearCombat(p);
    }
    public static long now(ServerPlayer p){return p.serverLevel().getServer().overworld().getGameTime();}
    public static int rank(Player p){return CommanderRules.rank(data(p).getInt("Rank"));}
    public static int pieces(Player p){
        int n=0;for(var slot:SLOTS)if(wearing(p,slot))n++;return n;
    }
    public static boolean wearing(Player p,EquipmentSlot slot){
        return p.getItemBySlot(slot).getItem() instanceof CommanderArmorItem a&&a.getEquipmentSlot()==slot;
    }
    public static boolean full(Player p){return p.isAlive()&&!p.isSpectator()&&pieces(p)==4;}
    public static int kills(Player p){return Math.max(0,data(p).getInt("Kills"));}
    public static int bosses(Player p){return Math.max(0,data(p).getInt("Bosses"));}
    public static Set<String> types(Player p){
        var list=data(p).getList("BossTypes",Tag.TAG_STRING);
        Set<String> result=new LinkedHashSet<>();
        for(int i=0;i<list.size();i++)result.add(list.getString(i));
        return result;
    }
    private static void writeTypes(Player p,Set<String> s){
        ListTag list=new ListTag();s.stream().limit(10000).forEach(id->list.add(StringTag.valueOf(id)));data(p).put("BossTypes",list);
    }
    private static int add(int n){return Math.min(100000000,Math.max(0,n)+1);}
    public static void recordKill(ServerPlayer p,boolean boss,String id){
        var d=data(p);d.putInt("Kills",add(kills(p)));
        if(boss){
            d.putInt("Bosses",add(bosses(p)));
            var set=types(p);if(set.add(id))writeTypes(p,set);
        }
    }
    public static int count(Player p,Item item){
        if(item==null||item==Items.AIR)return 0;
        int n=0;for(ItemStack s:p.getInventory().items)if(s.is(item))n+=s.getCount();return n;
    }
    public static boolean enough(Player p,CommanderRules.Requirement req){
        if(kills(p)<req.kills()||bosses(p)<req.bosses()||types(p).size()<req.kinds())return false;
        for(var m:req.materials()){
            Item item=CommanderRules.item(m.id());
            if(item==null||item==Items.AIR||count(p,item)<m.count())return false;
        }
        return true;
    }
    public static boolean promote(ServerPlayer p){
        int r=rank(p);
        if(!full(p)||r>=5)return false;
        var req=CommanderRules.requirement(r+1);
        if(!enough(p,req))return false;
        // Complete validation before taking a single item; server main thread only.
        for(var m:req.materials()){
            var item=CommanderRules.item(m.id());int remaining=m.count();
            for(ItemStack s:p.getInventory().items)if(s.is(item)){
                int take=Math.min(s.getCount(),remaining);s.shrink(take);remaining-=take;if(remaining==0)break;
            }
        }
        p.getInventory().setChanged();data(p).putInt("Rank",r+1);
        CommanderCombat.refresh(p);
        p.inventoryMenu.broadcastChanges();
        p.displayClientMessage(Component.translatable("commander.promoted",rankName(r+1)),false);
        p.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,1,.9f);
        return true;
    }
    public static Component rankName(int r){return Component.translatable("commander.rank."+CommanderRules.RANKS[CommanderRules.rank(r)]);}
    public static int selected(Player p){return CommanderRules.Skill.from(data(p).getInt("Selected")).ordinal();}
    public static void select(ServerPlayer p,int skill){if(rank(p)==5&&skill>=0&&skill<4)data(p).putInt("Selected",skill);}
    public static int remaining(long until,long now){return (int)Math.max(0,Math.min(Integer.MAX_VALUE,until-now));}
    public static int active(ServerPlayer p){
        var d=data(p);return full(p)&&rank(p)==5&&d.getLong("SkillUntil")>now(p)
            ?CommanderRules.Skill.from(d.getInt("Active")).ordinal():-1;
    }
    public static int cooldown(ServerPlayer p){return remaining(data(p).getLong("SkillReady"),now(p));}
    public static int activeTicks(ServerPlayer p){return active(p)<0?0:remaining(data(p).getLong("SkillUntil"),now(p));}
    public static int reviveCooldown(ServerPlayer p){return remaining(data(p).getLong("ReviveReady"),now(p));}
    public static boolean invulnerable(ServerPlayer p){return full(p)&&rank(p)==5&&data(p).getLong("InvulnerableUntil")>now(p);}
    public static int stacks(ServerPlayer p){return full(p)&&rank(p)>=1&&data(p).getLong("BattleUntil")>now(p)?Math.min(10,data(p).getInt("Stacks")):0;}
    public static void hit(ServerPlayer p){
        int n=stacks(p);var d=data(p);d.putInt("Stacks",Math.min(10,n+1));d.putLong("BattleUntil",now(p)+200);
    }
    public static boolean desperate(ServerPlayer p){
        var d=data(p);if(!full(p)||rank(p)<3){d.remove("Desperate");return false;}
        float ratio=p.getHealth()/Math.max(1,p.getMaxHealth());
        boolean on=ratio<=.30f||(d.getBoolean("Desperate")&&ratio<.50f);
        d.putBoolean("Desperate",on);return on;
    }
    public static void clearCombat(Player p){
        var d=data(p);
        for(String k:List.of("Stacks","BattleUntil","Desperate","SkillUntil","InvulnerableUntil"))d.remove(k);
    }
    public static void resetCooldowns(ServerPlayer p){clearCombat(p);data(p).remove("SkillReady");data(p).remove("ReviveReady");}
    public static void testRank(ServerPlayer p,int r){clearCombat(p);data(p).putInt("Rank",CommanderRules.rank(r));CommanderCombat.refresh(p);}
    public static void reset(ServerPlayer p){var d=data(p);int serial=d.getInt("Serial");for(String k:new ArrayList<>(d.getAllKeys()))d.remove(k);d.putInt("Serial",serial);CommanderCombat.refresh(p);}
    public static void ready(ServerPlayer p){
        if(rank(p)>=5)return;
        var req=CommanderRules.requirement(rank(p)+1);var d=data(p);
        d.putInt("Kills",Math.max(kills(p),req.kills()));d.putInt("Bosses",Math.max(bosses(p),req.bosses()));
        var set=types(p);
        for(String id:CommanderRules.installedBossIds()){if(set.size()>=req.kinds())break;set.add(id);}
        writeTypes(p,set);
        for(var m:req.materials()){
            Item item=CommanderRules.item(m.id());if(item==null||item==Items.AIR)continue;
            int count=m.count()-count(p,item);
            while(count>0){
                var stack=new ItemStack(item,Math.min(count,item.getMaxStackSize()));count-=stack.getCount();
                if(!p.getInventory().add(stack))p.drop(stack,false);
            }
        }
        p.inventoryMenu.broadcastChanges();
    }
    private CommanderProgress(){}
}
