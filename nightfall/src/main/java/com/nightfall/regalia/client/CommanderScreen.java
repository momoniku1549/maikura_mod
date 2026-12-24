package com.nightfall.regalia.client;

import com.nightfall.regalia.commander.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.*;

/** Standalone original UI; server verifies all actions. */
public final class CommanderScreen extends Screen {
    private int tab,page,x,y,w,h,clock;
    private Button promote,activate,prev,next;
    private final Button[] choices=new Button[4];
    private static final int GOLD=0xffdfc284,WHITE=0xffe7eaf3,GRAY=0xffa7afbf,GREEN=0xff92db9b,RED=0xffe6a47c;
    public CommanderScreen(){super(Component.translatable("commander.title"));}
    private static Component tr(String k,Object... args){return Component.translatable("commander."+k,args);}
    private static CompoundTag d(){return CommanderClient.snapshot;}
    private static int val(String k){return d().getInt(k);}
    private static ListTag mats(){return d().getList("Materials",Tag.TAG_COMPOUND);}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        w=Math.min(356,width-10);h=Math.min(244,height-8);x=(width-w)/2;y=(height-h)/2;
        build();CommanderNet.request(CommanderNet.QUERY,0);
    }
    private Button button(Component label,int bx,int by,int bw,int bh,Button.OnPress f){
        return addRenderableWidget(Button.builder(label,f).bounds(bx,by,bw,bh).build());
    }
    private void build(){
        clearWidgets();promote=null;activate=null;prev=null;next=null;Arrays.fill(choices,null);
        int bw=(w-24)/2;
        int tw=(w-28)/3;
        var a=button(tr("tab.promotion"),x+10,y+24,tw,19,b->{tab=0;page=0;build();});a.active=tab!=0;
        var b=button(tr("tab.abilities"),x+14+tw,y+24,tw,19,v->{tab=2;build();});b.active=tab!=2;
        var c=button(tr("tab.skills"),x+18+2*tw,y+24,tw,19,v->{tab=1;build();});c.active=tab!=1;
        if(tab==0){
            promote=button(tr("promote"),x+10,y+h-24,w-20,20,v->CommanderNet.request(CommanderNet.PROMOTE,0));
            prev=button(Component.literal("<"),x+w-46,y+105,17,14,v->{page=Math.max(0,page-1);});
            next=button(Component.literal(">"),x+w-27,y+105,17,14,v->{page++;});
        }else if(tab==1){
            int step=20;
            for(int i=0;i<4;i++){
                final int index=i;
                choices[i]=button(Component.translatable(CommanderRules.Skill.from(i).key()),x+10+(i%2)*(bw+4),y+49+(i/2)*step,bw,18,v->CommanderNet.request(CommanderNet.SELECT,index));
            }
            activate=button(tr("activate"),x+10,y+h-24,w-20,20,v->CommanderNet.request(CommanderNet.ACTIVATE,0));
        }
    }
    @Override public void tick(){
        super.tick();if(++clock%20==0)CommanderNet.request(CommanderNet.QUERY,0);
    }
    private void line(GuiGraphics g,Component c,int px,int py,int color){
        var text=c.getString();g.drawString(font,font.plainSubstrByWidth(text,w-20),px,py,color,false);
    }
    private void condition(GuiGraphics g,String k,int have,int need,int py){
        line(g,tr(k),x+12,py,WHITE);
        String num=have+" / "+need;g.drawString(font,num,x+w-12-font.width(num),py,have>=need?GREEN:RED,false);
        int ww=w-24;int start=py+10;
        g.fill(x+12,start,x+12+ww,start+2,0xff414957);
        g.fill(x+12,start,x+12+(int)(ww*(need<=0?1:Math.min(1,have/(double)need))),start+2,have>=need?0xff74b88b:0xffb68d59);
    }
    private void wrap(GuiGraphics g,Component c,int py,int color,int maxLines){
        int n=0;for(var str:font.split(c,w-24)){if(n++>=maxLines)break;g.drawString(font,str,x+12,py,color,false);py+=10;}
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        renderBackground(g);
        g.fill(x,y,x+w,y+h,0xff151922);g.renderOutline(x,y,w,h,0xff81734e);
        int r=Math.max(0,Math.min(5,val("Rank")));
        g.drawCenteredString(font,tr("header",CommanderProgress.rankName(r)),x+w/2,y+8,GOLD);
        if(!d().contains("Rank")){
            line(g,tr("loading"),x+12,y+52,GRAY);
            if(promote!=null)promote.active=false;if(activate!=null)activate.active=false;
            if(prev!=null){prev.visible=false;next.visible=false;}for(var choice:choices)if(choice!=null)choice.active=false;
            super.render(g,mouseX,mouseY,partial);return;
        }
        if(tab==0){
            if(r==5){
                line(g,tr("max_rank"),x+12,y+52,GREEN);
                line(g,tr("status_kills",val("Kills"),val("Bosses"),val("Kinds")),x+12,y+66,GRAY);
                line(g,tr("equipment",val("Pieces")),x+12,y+80,WHITE);
                line(g,tr("defense_preview",24,24,16,16),x+12,y+94,GOLD);
                promote.active=false;promote.setMessage(tr("max_rank"));prev.visible=false;next.visible=false;
            }else{
                condition(g,"req.kills",val("Kills"),val("NeedKills"),y+47);
                condition(g,"req.bosses",val("Bosses"),val("NeedBosses"),y+66);
                condition(g,"req.kinds",val("Kinds"),val("NeedKinds"),y+85);
                line(g,tr("materials"),x+12,y+106,GOLD);
                var list=mats();
                int rows=Math.max(1,Math.min(3,(h-150)/17));int per=rows*2;
                int pages=Math.max(1,(list.size()+per-1)/per);page=Math.min(page,pages-1);
                prev.visible=next.visible=pages>1;prev.active=page>0;next.active=page+1<pages;
                for(int i=0;i<per&&page*per+i<list.size();i++){
                    var m=list.getCompound(page*per+i);var item=CommanderRules.item(m.getString("Id"));
                    int xx=x+12+(i%2)*(w-24)/2,yy=y+121+(i/2)*17;
                    if(item!=null&&item!=Items.AIR)g.renderItem(new ItemStack(item),xx,yy);
                    int count=m.getInt("Have"),need=m.getInt("Need");
                    String name=item==null?"? "+m.getString("Id"):item.getDescription().getString();
                    String qty=count+"/"+need;int space=(w-24)/2-20-font.width(qty)-4;
                    g.drawString(font,font.plainSubstrByWidth(name,Math.max(8,space)),xx+18,yy+4,GRAY,false);
                    g.drawString(font,qty,xx+(w-24)/2-font.width(qty)-3,yy+4,count>=need?GREEN:RED,false);
                    if(mouseX>=xx&&mouseX<xx+16&&mouseY>=yy&&mouseY<yy+16&&item!=null)g.renderTooltip(font,new ItemStack(item),mouseX,mouseY);
                }
                if(h>=210){
                    int a=Arrays.stream(CommanderRules.DEFENSE[r]).sum(),b=Arrays.stream(CommanderRules.DEFENSE[r+1]).sum();
                    line(g,tr("defense_preview",a,b,CommanderRules.TOUGHNESS[r]*4,CommanderRules.TOUGHNESS[r+1]*4),x+12,y+h-49,GOLD);
                    line(g,tr("equipment",val("Pieces")),x+12,y+h-37,val("Pieces")==4?GREEN:RED);
                }
                promote.active=d().getBoolean("Ready");promote.setMessage(tr(promote.active?"promote":"not_ready",CommanderProgress.rankName(r+1)));
            }
        }else if(tab==2){
            int total=Arrays.stream(CommanderRules.DEFENSE[r]).sum();
            line(g,tr("passive.stats",total,CommanderRules.TOUGHNESS[r]*4,CommanderRules.health(r)),x+12,y+49,GOLD);
            line(g,tr("passive.speed",CommanderRules.attackSpeed(r),CommanderRules.speed(r)),x+12,y+62,WHITE);
            line(g,tr("passive.defense",CommanderRules.reduction(r),CommanderRules.fall(r)),x+12,y+75,WHITE);
            line(g,tr("passive.set",(int)Math.round(CommanderRules.setAttack(r,4)*100),(int)Math.round(CommanderRules.knockback(r,4)*100)),x+12,y+88,WHITE);
            int lineH=h>=230?24:Math.max(15,(h-105)/5);
            for(int i=1;i<=5;i++){
                int py=y+104+(i-1)*lineH;
                g.drawString(font,tr("passive."+i),x+12,py,r>=i?GOLD:GRAY,false);
                if(lineH>=23)g.drawString(font,font.plainSubstrByWidth(tr("passive."+i+".desc").getString(),w-24),x+12,py+10,r>=i?WHITE:GRAY,false);
            }
        }else{
            int selected=val("Selected"),active=val("Active");
            for(int i=0;i<4;i++){
                choices[i].active=r==5&&i!=selected;
                choices[i].setMessage(Component.literal((i==selected?"● ":"")+Component.translatable(CommanderRules.Skill.from(i).key()).getString()));
            }
            var skill=CommanderRules.Skill.from(selected);
            wrap(g,Component.translatable(skill.key()+".desc"),y+91,WHITE,Math.max(1,Math.min(5,(h-143)/10)));
            if(h>=198)line(g,tr("skill_time",skill.seconds,skill.cooldown),x+12,y+h-59,GOLD);
            if(h>=183)line(g,tr("revive_state",(val("Revive")+19)/20,val("Stacks")),x+12,y+h-48,GRAY);
            line(g,active>=0?tr("active_state",Component.translatable(CommanderRules.Skill.from(active).key()),(val("ActiveTicks")+19)/20):tr("cooldown_state",(val("Cooldown")+19)/20),x+12,y+h-36,GRAY);
            activate.active=r==5&&val("Pieces")==4&&active<0&&val("Cooldown")==0;
            activate.setMessage(tr(r<5?"skill_locked":activate.active?"activate":"skill_wait"));
        }
        super.render(g,mouseX,mouseY,partial);
    }
}
