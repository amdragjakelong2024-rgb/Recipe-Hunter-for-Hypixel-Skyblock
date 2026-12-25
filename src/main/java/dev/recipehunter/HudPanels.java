package dev.recipehunter;

import java.util.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the grind HUD. All numbers and wording come ready-made from
 * {@link HudView}; this class only places them and animates with the clock.
 * Per frame it allocates nothing while the HUD is still, and one short string
 * while a counter is gliding.
 */
public final class HudPanels {
 private HudPanels(){}
 private static final int W=HudLayout.WIDTH;
 private static final int PANEL=0xe6171219,HEADER=0xff241c26,EDGE=0xff5a4630,TRACK=0xff2e2530;
 private static final int GOLD=0xffffd98a,TEXT=0xffe8e0d0,SOFT=0xffa79c8c,GREEN=0xff9cf0a8,FILL_TOP=0xff8be05a,FILL_BOTTOM=0xff4f9f2c,FORGE=0xffd69d3a;

 // Icons are item stacks built from catalogue data; building one scans the inventory, so keep them.
 private static final Map<String,ItemStack> ICONS=new HashMap<>();private static long iconsBuiltAt;
 private static ItemStack icon(RecipeHunter app,String id){
  long now=System.nanoTime();
  if(now-iconsBuiltAt>15_000_000_000L){ICONS.clear();iconsBuiltAt=now;}
  return ICONS.computeIfAbsent(id,key->Icons.stack(app,key));
 }
 // The gliding counter is re-worded only when the shown tenth changes.
 private static final Map<String,String[]> COUNTS=new HashMap<>();
 private static String count(String key,double shown,long total){
  long tenths=(long)Math.floor(shown*10+1e-6);String stamp=tenths+"/"+total;
  String[] cached=COUNTS.get(key);
  if(cached!=null&&cached[0].equals(stamp))return cached[1];
  String text=GrindUnits.amount(shown)+String.format(Locale.US," / %,d",total);
  COUNTS.put(key,new String[]{stamp,text});return text;
 }
 // Trimmed strings and the streak label are remembered, so a still HUD allocates nothing per frame.
 private static final Map<String,String> FITTED=new HashMap<>();
 private static String fit(RecipeHunter app,String text,int width){
  if(FITTED.size()>400)FITTED.clear();
  String key=width+"|"+text,cached=FITTED.get(key);
  if(cached==null)FITTED.put(key,cached=app.trim(text,width));
  return cached;
 }
 private static int streakShown=-1;private static String streakText="";
 private static String streak(int streak){if(streak!=streakShown){streakShown=streak;streakText="x"+streak+" streak";}return streakText;}
 private static final String[] PERCENT=new String[1001];
 private static String percent(double fraction){
  int tenths=(int)Math.clamp(Math.floor(fraction*1000+1e-6),0,1000);
  String cached=PERCENT[tenths];
  if(cached==null)PERCENT[tenths]=cached=tenths%10==0||tenths>=1000?(tenths/10)+"%":String.format(Locale.US,"%.1f%%",tenths/10.0);
  return cached;
 }

 /** The HUD shows everything on one panel; these stay for the editor and inventory handlers. */
 public static int pages(RecipeHunter app,Book.Goal goal){return 1;}
 public static boolean pageClick(RecipeHunter app,Book.Goal goal,double mx,double my,int w,int h){return false;}
 public static HudLayout layout(RecipeHunter app,Book.Goal goal,int index,int w,int h){
  if(goal.hud==null){
   goal.hud=new HudLayout();goal.hud.scale=app.book.hudScale;double s=goal.hud.scale;
   int perColumn=Math.max(1,(int)(h/(HudLayout.HEIGHT*s+8)));
   goal.hud.move(w-W*s-8-(index/perColumn)*(W*s+8),12+(index%perColumn)*(HudLayout.HEIGHT*s+8),w,h);
  }
  return goal.hud;
 }
 /** The listed material under panel-local {@code y}, or "" : lets a click on a line pick what to track. */
 public static String lineAt(HudView view,double y){
  if(view==null||view.others().isEmpty())return "";
  int top=24+(view.focus()==null?30:70)+5;int index=(int)Math.floor((y-top)/11);
  return y>=top&&index<view.others().size()?view.others().get(index).id():"";
 }
 static int height(HudView view){
  if(view==null)return 44;
  int h=24+(view.focus()==null?30:70);
  if(!view.others().isEmpty())h+=5+view.others().size()*11;
  if(view.done()>0||view.hidden()>0)h+=12;
  if(!view.place().isEmpty())h+=12;
  return h+4;
 }

 public static void render(RecipeHunter app,GuiGraphicsExtractor g,int mx,int my,long pageClock){
  long nanos=System.nanoTime();int index=0;
  for(Book.Goal goal:app.book.goals)if(goal.visible)panel(app,g,mx,my,goal,index++,nanos);
  toast(app,g,nanos);
 }

 private static void panel(RecipeHunter app,GuiGraphicsExtractor g,int mx,int my,Book.Goal goal,int index,long nanos){
  HudLayout l=layout(app,goal,index,g.guiWidth(),g.guiHeight());float scale=(float)l.scale(g.guiWidth(),g.guiHeight());
  int x=l.left(g.guiWidth(),g.guiHeight()),y=l.top(g.guiWidth(),g.guiHeight());
  HudView view=app.hudViews.get(goal.id);Font font=app.mc.font;HudFx fx=app.fx;int h=height(view);
  g.pose().pushMatrix();g.pose().translate(x,y);g.pose().scale(scale,scale);
  g.fill(0,0,W,h,PANEL);g.fill(1,1,W-1,19,HEADER);g.outline(0,0,W,h,EDGE);
  g.item(icon(app,goal.id),3,2);
  if(view==null){
   g.text(font,fit(app,app.catalog.item(goal.id).name,W-30),23,6,GOLD,true);g.text(font,"Loading...",7,28,SOFT,false);
   g.pose().popMatrix();return;
  }
  double overall=fx.glide(goal.id+"|#overall").at(view.overall(),nanos);
  String total=percent(overall);int totalWidth=font.width(total);
  g.text(font,fit(app,view.title(),W-34-totalWidth),23,6,GOLD,true);g.text(font,total,W-6-totalWidth,6,GREEN,true);
  g.fill(1,19,W-1,22,TRACK);g.fill(1,19,1+(int)((W-2)*overall),22,FILL_TOP);
  int row=26;
  if(view.focus()==null){
   g.text(font,view.idleTitle(),7,row+2,GREEN,true);
   g.text(font,view.idleText(),7,row+14,SOFT,false);
   row+=30;
  }else row=focus(app,g,font,fx,goal,view.focus(),row,nanos);
  if(!view.others().isEmpty()){
   g.fill(6,row+1,W-6,row+2,0x33ffffff);row+=5;
   for(HudView.Line line:view.others()){
    int countWidth=font.width(line.count());
    g.fill(6,row+3,9,row+6,line.waiting()?FORGE:line.fraction()>0?FILL_TOP:0xff6b6270);
    g.text(font,fit(app,line.name(),W-26-countWidth),13,row,TEXT,false);
    g.text(font,line.count(),W-6-countWidth,row,line.waiting()?FORGE:SOFT,false);
    row+=11;
   }
  }
  if(view.done()>0||view.hidden()>0){
   int at=7;
   if(view.done()>0){g.text(font,view.doneText(),at,row+1,GREEN,false);at+=font.width(view.doneText())+8;}
   if(view.hidden()>0)g.text(font,view.moreText(),at,row+1,SOFT,false);
   row+=12;
  }
  if(!view.place().isEmpty())g.text(font,fit(app,view.placeText(),W-12),7,row+1,view.here()?GREEN:GOLD,false);
  g.pose().popMatrix();
  if(mx>=x&&mx<x+W*scale&&my>=y&&my<y+20*scale)RecipePreview.render(app,g,goal.id,goal,mx,my);
 }

 /** The material being collected right now: big counter, animated bar, what to grind, pace. */
 private static int focus(RecipeHunter app,GuiGraphicsExtractor g,Font font,HudFx fx,Book.Goal goal,HudView.Focus focus,int top,long nanos){
  long now=System.currentTimeMillis();float flash=fx.flash(goal.id,focus.id(),nanos);
  if(flash>0)g.fill(1,top-2,W-1,top+66,HudFx.alpha(GREEN,.13f*flash));
  g.text(font,"NOW GRINDING",7,top,0xff7fd69a,false);
  int streak=app.grind.streak(now);
  if(streak>=2){
   String text=streak(streak);float bump=fx.streakBump(nanos),life=(float)app.grind.streakLife(now);
   int color=HudFx.mix(0xff8a7f72,HudFx.mix(GOLD,0xffff9a4a,Math.min(1f,streak/40f)),.35f+.65f*life),width=font.width(text);
   if(bump>0){
    float s=1+.35f*bump;g.pose().pushMatrix();g.pose().translate(W-7-width/2f,top+4);g.pose().scale(s,s);g.text(font,text,-width/2,-4,color,true);g.pose().popMatrix();
   }else g.text(font,text,W-7-width,top,color,true);
  }
  g.item(icon(app,focus.id()),5,top+11);
  g.text(font,fit(app,focus.name(),W-32),26,top+11,0xffffffff,true);
  HudFx.Glide glide=fx.glide(goal.id+"|"+focus.id());double shown=glide.at(focus.equivalent(),nanos);
  double fraction=focus.total()<=0?1:Math.clamp(shown/focus.total(),0,1);
  g.text(font,count(goal.id,shown,focus.total()),26,top+22,TEXT,false);
  String percent=percent(fraction);g.text(font,percent,W-7-font.width(percent),top+22,GREEN,false);
  int left=7,right=W-7,barTop=top+34,barBottom=top+41,fill=left+(int)((right-left)*fraction);
  g.fill(left,barTop,right,barBottom,TRACK);
  if(focus.forgeFraction()>fraction)g.fill(fill,barTop,left+(int)((right-left)*Math.clamp(focus.forgeFraction(),0,1)),barBottom,FORGE);
  if(fill>left){
   g.fillGradient(left,barTop,fill,barBottom,FILL_TOP,FILL_BOTTOM);
   if(flash>0||glide.moving()){
    // A highlight sweeps across the filled part while the number is climbing.
    int span=Math.max(1,fill-left),sweep=left+(int)((nanos/4_000_000L)%(span+24))-12;
    int from=Math.max(left,sweep),to=Math.min(fill,sweep+12);
    if(to>from)g.fill(from,barTop,to,barBottom,HudFx.alpha(0xffffffff,.38f*Math.max(flash,.5f)));
    g.fill(Math.max(left,fill-1),barTop-1,Math.min(right,fill+1),barBottom+1,0xffeaffd0);
   }
  }
  g.text(font,fit(app,focus.detail(),W-14),7,top+45,GOLD,false);
  if(!focus.pace().isEmpty())g.text(font,fit(app,focus.pace(),W-14),7,top+56,SOFT,false);
  for(HudFx.Pop pop:fx.pops(nanos)){
   if(!pop.goal().equals(goal.id))continue;
   float t=(nanos-pop.bornNanos())/(float)HudFx.POP_NANOS;int width=font.width(pop.text());
   g.text(font,pop.text(),W-10-width,top+22-(int)(9*HudFx.easeOut(t)),HudFx.alpha(pop.color(),1-t*t),true);
  }
  return top+70;
 }

 /** Milestone and achievement banner, sliding in from the top of the screen. */
 private static void toast(RecipeHunter app,GuiGraphicsExtractor g,long nanos){
  HudFx.Toast toast=app.fx.toast(nanos);if(toast==null)return;
  float age=(nanos-toast.bornNanos())/1e9f,life=HudFx.TOAST_NANOS/1e9f;
  float in=HudFx.easeBack(age/.35f),out=HudFx.easeOut((age-(life-.4f))/.4f);
  Font font=app.mc.font;int w=Math.max(170,Math.max(font.width(toast.title()),font.width(toast.subtitle()))+38),h=30;
  int x=(g.guiWidth()-w)/2,y=Math.round(-h+(h+8)*in-(h+12)*out);
  g.fill(x,y,x+w,y+h,0xf0171219);g.outline(x,y,w,h,toast.color());g.fill(x+1,y+1,x+w-1,y+2,HudFx.alpha(toast.color(),.5f));
  if(!toast.iconId().isEmpty())g.item(icon(app,toast.iconId()),x+7,y+7);
  g.text(font,toast.title(),x+30,y+5,toast.color(),true);g.text(font,toast.subtitle(),x+30,y+17,TEXT,false);
 }
 public static void forget(){ICONS.clear();COUNTS.clear();FITTED.clear();}
}
