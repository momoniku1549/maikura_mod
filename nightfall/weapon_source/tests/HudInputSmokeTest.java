import com.nightfall.weapons.client.ClientInteractionState;

public class HudInputSmokeTest {
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    public static void main(String[] args){
        var s=new ClientInteractionState();
        check(s.alpha(0,0,false)==0,"fresh HUD hidden");
        s.equipment(10,true,true,0,false);
        check(s.alpha(10,0,false)==1,"equip shows HUD");
        // Recharging/XP syncing does not change equipment category/slot.
        for(int t=11;t<=130;t++)s.equipment(t,true,true,0,false);
        check(s.alpha(110,0,false)==1,"5 seconds fully visible");
        check(Math.abs(s.alpha(120,0,false)-.5F)<.001,"halfway fade");
        check(s.alpha(130,0,false)==0,"6 seconds fully hidden");
        check(s.catalystAttempt(140),"initial press");
        for(int t=144;t<=460;t+=4)check(!s.catalystAttempt(t),"held repeat cancelled at "+t);
        check(s.alpha(460,0,false)==0,"held retry does not keep HUD open");
        s.releaseUse();check(s.catalystAttempt(461),"new press after release");
        check(s.alpha(461,0,false)==1,"new attempt shows HUD");
        s.equipment(462,true,true,1,false);check(s.alpha(462,0,false)==1,"rapier slot change shows HUD");
        s.equipment(463,true,true,1,true);
        check(s.alpha(1000,0,true)==1,"ongoing ultimate always visible");
        s.equipment(1000,true,true,1,false);
        check(s.alpha(1000,0,false)==1&&s.alpha(1120,0,false)==0,"ultimate end then fade");
        check(!s.catalystAttempt(1121),"equipment changes do not retrigger held use");
        s.releaseUse();check(s.catalystAttempt(1122),"release re-arms gate");
        s.equipment(1123,false,false,0,false);check(s.alpha(1123,0,false)==0,"unequip hides immediately");
        s.reset();check(s.catalystAttempt(0),"world reset re-arms");
        check(s.finisherAttempt(1),"first mapped attack");
        for(int t=2;t<50;t++)check(!s.finisherAttempt(t),"held attack not repeated");
        s.releaseAttack();check(s.finisherAttempt(50),"attack re-armed");
        s.reset();check(s.finisherAttempt(0),"reset re-arms attack");
        check(ClientInteractionState.fade(0xcc123456,.5F)==0x66123456,"alpha scaling preserves rgb");
        System.out.println("PASS: HUD equip/activity/idle/fade/ultimate/unequip/world reset; mapped-use latch and 80 held retries; alpha scaling.");
    }
}
