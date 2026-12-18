package dev.recipehunter;

import java.util.*;

/**
 * Animation state for the HUD: counters that glide to their new value, "+N"
 * pops, row flashes and toasts. Everything is driven by the wall clock at draw
 * time from values that were computed elsewhere, so animating costs a handful
 * of arithmetic operations per frame and nothing when the HUD is still.
 */
public final class HudFx {
 /** A counter easing toward its target. */
 public static final class Glide {
  private double shown=Double.NaN,target;private long last;
  /** @return the value to draw now. */
  public double at(double goal,long nanos){
   if(Double.isNaN(shown)||goal<shown){shown=goal;target=goal;last=nanos;return shown;}
   target=goal;double dt=Math.min(0.25,(nanos-last)/1e9);last=nanos;
   // Exponential ease: fast at first, settling within about half a second.
   shown+=(target-shown)*(1-Math.exp(-dt*7));
   if(Math.abs(target-shown)<Math.max(1e-4,Math.abs(target)*1e-5))shown=target;
   return shown;
  }
  public boolean moving(){return !Double.isNaN(shown)&&shown!=target;}
 }
 public record Pop(String goal,String text,long bornNanos,int color){}
 public record Toast(String title,String subtitle,String iconId,int color,long bornNanos){}

 public static final long POP_NANOS=1_400_000_000L,FLASH_NANOS=700_000_000L,TOAST_NANOS=4_200_000_000L;
 private final Map<String,Glide> glides=new HashMap<>();
 private final Map<String,Long> flashes=new HashMap<>();
 private final List<Pop> pops=new ArrayList<>();
 private final ArrayDeque<Toast> queued=new ArrayDeque<>();
 private Toast showing;private long streakBumpNanos;

 public Glide glide(String key){return glides.computeIfAbsent(key,k->new Glide());}
 public void gain(String goal,String item,String text,long nanos){
  flashes.put(goal+"|"+item,nanos);
  pops.removeIf(p->nanos-p.bornNanos()>POP_NANOS);
  if(pops.size()<4)pops.add(new Pop(goal,text,nanos,0xff9cf0a8));
 }
 /** 1 right after a gain, fading to 0. */
 public float flash(String goal,String item,long nanos){
  Long at=flashes.get(goal+"|"+item);if(at==null)return 0;
  long age=nanos-at;if(age>FLASH_NANOS){flashes.remove(goal+"|"+item);return 0;}
  return 1-age/(float)FLASH_NANOS;
 }
 public List<Pop> pops(long nanos){if(!pops.isEmpty())pops.removeIf(p->nanos-p.bornNanos()>POP_NANOS);return pops;}
 public void toast(String title,String subtitle,String iconId,int color){if(queued.size()<6)queued.add(new Toast(title,subtitle,iconId,color,0));}
 /** The toast to draw now, starting the next queued one when the current has finished. */
 public Toast toast(long nanos){
  if(showing!=null&&nanos-showing.bornNanos()>TOAST_NANOS)showing=null;
  if(showing==null&&!queued.isEmpty()){Toast next=queued.poll();showing=new Toast(next.title(),next.subtitle(),next.iconId(),next.color(),nanos);}
  return showing;
 }
 public void bumpStreak(long nanos){streakBumpNanos=nanos;}
 /** 1 right after the streak grew, fading to 0: used to make the number bounce. */
 public float streakBump(long nanos){long age=nanos-streakBumpNanos;return streakBumpNanos==0||age>350_000_000L?0:1-age/350_000_000f;}
 public void forget(String goal){glides.keySet().removeIf(k->k.startsWith(goal+"|"));flashes.keySet().removeIf(k->k.startsWith(goal+"|"));}
 public void reset(){glides.clear();flashes.clear();pops.clear();queued.clear();showing=null;streakBumpNanos=0;}

 public static float easeOut(float t){t=Math.clamp(t,0f,1f);float u=1-t;return 1-u*u*u;}
 /** Overshoots slightly and settles: for things that pop in. */
 public static float easeBack(float t){t=Math.clamp(t,0f,1f);float c=1.70158f,u=t-1;return 1+(c+1)*u*u*u+c*u*u;}
 public static int alpha(int color,float a){return (Math.clamp((int)(((color>>>24)&255)*Math.clamp(a,0f,1f)),0,255)<<24)|(color&0xffffff);}
 public static int mix(int a,int b,float t){
  t=Math.clamp(t,0f,1f);int out=0;
  for(int shift=0;shift<=24;shift+=8){int x=(a>>>shift)&255,y=(b>>>shift)&255;out|=Math.clamp(Math.round(x+(y-x)*t),0,255)<<shift;}
  return out;
 }
}
