package com.nightfall.regalia.commander;

import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** Read effective player attributes, not their defaults or the ghost's visual weapons.
 * The ratio arrays are intentionally role-specific to preserve the function of each soldier. */
public record CommanderSpiritStats(double health,double attack,double armor,double toughness,double speed,double attackSpeed,double knockback) {
    private static double clamp(double n,double min,double max){return Double.isFinite(n)?Math.max(min,Math.min(max,n)):min;}
    public static CommanderSpiritStats from(Player p,int role){
        return from(p.getMaxHealth(),p.getAttributeValue(Attributes.ATTACK_DAMAGE),p.getAttributeValue(Attributes.ARMOR),
            p.getAttributeValue(Attributes.ARMOR_TOUGHNESS),p.getAttributeValue(Attributes.MOVEMENT_SPEED),
            p.getAttributeValue(Attributes.ATTACK_SPEED),p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),role);
    }
    public static CommanderSpiritStats from(double hp,double damage,double armor,double toughness,double movement,double attackSpeed,double knockback,int role){
        int r=Math.max(0,Math.min(2,role));
        double[] healthRatio={.80,.60,1.50},damageRatio={1,.75,.50},defenseRatio={.80,.60,1},speedBase={.30,.29,.27},attackRatio={1,.70,.65};
        return new CommanderSpiritStats(
            clamp(hp*healthRatio[r],1,1024),clamp(damage*damageRatio[r],.1,2048),
            clamp(armor*defenseRatio[r],0,30),clamp(toughness*defenseRatio[r],0,20),
            // Players use a .1 default speed; normal pathfinding humanoids are around .3.
            clamp(movement/.10*speedBase[r],.08,.65),clamp(attackSpeed*attackRatio[r],.4,8),
            clamp(knockback*defenseRatio[r],0,1));
    }
    public int attackInterval(int role){
        int min=role==CommanderSpirit.ARCHER?16:role==CommanderSpirit.GUARD?10:7;
        return (int)clamp(Math.round(20/attackSpeed),min,50);
    }
}
