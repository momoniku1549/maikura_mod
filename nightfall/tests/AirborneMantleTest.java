import com.nightfall.regalia.client.ContinuousMantleMotion;
import java.util.Locale;
public class AirborneMantleTest{
 static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 static ContinuousMantleMotion.Input in(double t,double f,double vert,boolean grounded,boolean sprint,double strength){
  return new ContinuousMantleMotion.Input(t,f,0,vert,0,0,sprint,false,grounded,false,false,false,0,strength,true);
 }
 public static void main(String[]args){
  var m=new ContinuousMantleMotion();
  var rest=m.update(in(0,0,0,true,false,1));
  check(rest.pitch()==0,"rest flat");
  double t=0;float peak=0,apex=0,prev=0;
  for(int i=1;i<=66;i++){
   t=i/6.0;var f=m.update(in(t,0,.42-.078*t,false,false,1));
   check(f.pitch()>=0&&f.pitch()<=43&&Math.abs(f.pitch()-prev)<8,"bounded, continuous");
   prev=f.pitch();peak=Math.max(peak,f.pitch());if(i==33)apex=f.pitch();
  }
  var landing=m.update(in(t+=1/6.0,0,0,true,false,1));
  check(peak>9.5&&apex>7&&landing.pitch()>6,"visible jump inertia");
  for(int i=0;i<240;i++)rest=m.update(in(t+=1/6.0,0,0,true,false,1));
  check(rest.pitch()<.03,"settles after landing");
  var drop=new ContinuousMantleMotion();drop.update(in(0,0,0,true,false,1));float high=0;
  for(int i=1;i<=240;i++)high=drop.update(in(i/6.0,0,-Math.min(i*.012,2.5),false,false,1)).pitch();
  check(high>peak&&high<43.01,"larger high fall");
  check(drop.update(in(41,0,-2.5,false,false,0)).pitch()==0,"strength zero");
  var walk=new ContinuousMantleMotion().update(in(0,.21,0,true,false,1));
  var sprint=new ContinuousMantleMotion().update(in(0,.36,0,true,true,1));
  check(sprint.pitch()>walk.pitch()&&walk.pitch()>10,"walk and run cape angle");
  System.out.printf(Locale.ROOT,"PASS: rest %.1f°, walk %.1f°, sprint %.1f°, jump %.1f°, apex %.1f°, landing %.1f°, high fall %.1f°; smooth settling.%n",rest.pitch(),walk.pitch(),sprint.pitch(),peak,apex,landing.pitch(),high);
 }
}
