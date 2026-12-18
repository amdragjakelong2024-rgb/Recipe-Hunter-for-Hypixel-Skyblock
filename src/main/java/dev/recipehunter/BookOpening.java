package dev.recipehunter;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The book opening on /rh: a closed book rises into view, its cover swings
 * over to the left and the pages are revealed. It ends on exactly the viewport
 * the recipe book then uses, so there is no jump. Closing plays it backwards.
 * Any click skips it.
 */
public final class BookOpening extends Screen {
 /** Whole animation, seconds. */
 static final double DURATION=.62;
 /** Share of the animation spent on the closed book arriving before the cover turns. */
 static final float RISE=.34f;
 private static final int COVER=0xff7a1f24,COVER_EDGE=0xff4a1014,GOLD=0xffe7c264,PAGE_EDGE=0xffe9dcc0;
 /** Test hook: when 0..1, the animation is held at that point so a frame can be inspected. */
 static volatile double freeze=-1;
 private final RecipeHunter app;private long started;private boolean finished;private final boolean closing;
 public BookOpening(RecipeHunter app){this(app,false);}
 public BookOpening(RecipeHunter app,boolean closing){super(Component.literal("Recipe Hunter"));this.app=app;this.closing=closing;}
 @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float dt){}
 @Override protected void init(){if(started==0){started=System.nanoTime();if(closing)UiSounds.close(app);else UiSounds.open(app);}}
 /** Overall progress 0..1 for the elapsed time. */
 static float opening(double elapsed){return (float)Math.clamp(elapsed/DURATION,0,1);}
 /** How far the closed book has arrived, 0..1. */
 static float rise(float t){return HudFx.easeOut(Math.clamp(t/RISE,0f,1f));}
 /** How far the cover has turned, 0 (shut) .. 1 (flat open). */
 static float turn(float t){float u=Math.clamp((t-RISE)/(1-RISE),0f,1f);return u*u*(3-2*u);}
 private void finish(){if(finished)return;finished=true;if(closing)app.mc.gui.setScreen(null);else app.openHomeContent();}
 @Override public void tick(){if(freeze<0&&(System.nanoTime()-started)/1e9>=DURATION)finish();}
 @Override public void onClose(){app.mc.gui.setScreen(null);}
 @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){finish();return true;}
 @Override public boolean isPauseScreen(){return false;}

 @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
  float t=freeze>=0?(float)freeze:opening((System.nanoTime()-started)/1e9);if(closing)t=1-t;
  float rise=rise(t),turn=turn(t);
  BookViewport v=BookViewport.fit(width,height,app.book.guiScale);
  float s=v.scale()*(.84f+.16f*rise);int W=BookViewport.WIDTH,H=BookViewport.HEIGHT;
  float half=W/2f*s,bookHeight=H*s;
  // A shut book sits centred; as it opens the spine travels to the centre of the screen.
  float spine=width/2f-half/2f*(1-turn),top=(height-bookHeight)/2f+18*(1-rise);
  g.fill(0,0,width,height,HudFx.alpha(0xff000000,.28f*rise));
  // Right-hand page: revealed as the cover leaves it.
  if(turn>0){
   g.enableScissor(Math.round(spine),Math.round(top),Math.round(spine+half),Math.round(top+bookHeight));
   page(g,spine-half,top,s,1f);
   g.disableScissor();
  }
  // The cover turns in two halves: first it closes toward the spine on the right, then opens out to the left.
  float swing=turn<.5f?1-turn*2:(turn-.5f)*2;
  if(turn<.5f){
   float w=half*swing;
   cover(g,spine,top,w,bookHeight,1-swing,s,turn==0);
  }else{
   float w=half*swing;
   g.enableScissor(Math.round(spine-w),Math.round(top),Math.round(spine),Math.round(top+bookHeight));
   // Left-hand page squashed about the spine, so it reads as the inside of the cover coming down.
   g.pose().pushMatrix();g.pose().translate(spine,top);g.pose().scale(s*swing,s);g.pose().translate(-W/2f,0);
   Theme.background(g,font,W,H,"");g.pose().popMatrix();
   g.fill(Math.round(spine-w),Math.round(top),Math.round(spine),Math.round(top+bookHeight),HudFx.alpha(0xff000000,.45f*(1-swing)));
   g.disableScissor();
  }
  if(turn>0&&turn<1)g.fill(Math.round(spine)-1,Math.round(top),Math.round(spine)+1,Math.round(top+bookHeight),0x66000000);
 }
 private void page(GuiGraphicsExtractor g,float x,float y,float s,float alpha){
  g.pose().pushMatrix();g.pose().translate(x,y);g.pose().scale(s,s);
  Theme.background(g,font,BookViewport.WIDTH,BookViewport.HEIGHT,"");g.pose().popMatrix();
 }
 /** The leather cover, {@code w} wide from the spine rightwards, darkening as it turns edge-on. */
 private void cover(GuiGraphicsExtractor g,float x,float y,float w,float h,float turned,float s,boolean title){
  int left=Math.round(x),right=Math.round(x+w),top=Math.round(y),bottom=Math.round(y+h);
  if(right-left<1)return;
  // Page block peeking out under the cover.
  g.fill(left,top+Math.round(4*s),right+Math.round(3*s),bottom-Math.round(4*s),PAGE_EDGE);
  g.fill(left,top,right,bottom,HudFx.mix(COVER,0xff000000,.5f*turned));
  int inset=Math.max(1,Math.round(6*s));
  if(right-left>inset*3){
   g.outline(left+inset,top+inset,right-left-inset*2,bottom-top-inset*2,HudFx.mix(GOLD,0xff000000,.6f*turned));
   g.fill(left,top,left+Math.max(1,Math.round(5*s)),bottom,HudFx.mix(COVER_EDGE,0xff000000,.4f*turned));
  }
  if(title){
   String name="RECIPE HUNTER";float size=Math.max(1f,s*2.2f);int cx=(left+right)/2,cy=(top+bottom)/2;
   g.pose().pushMatrix();g.pose().translate(cx,cy-18*s);g.pose().scale(size,size);g.text(font,name,-font.width(name)/2,0,GOLD,true);g.pose().popMatrix();
   String sub="Hypixel SkyBlock";g.text(font,sub,cx-font.width(sub)/2,cy+Math.round(12*s),0xffd8b98a,false);
  }
 }
}
