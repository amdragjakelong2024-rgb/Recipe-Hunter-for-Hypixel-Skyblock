package dev.recipehunter;

import java.util.*;

/**
 * Watches goal progress between refreshes and turns it into the things that
 * make a grind readable: which material is being collected right now, how fast,
 * how long is left, a streak, and milestone moments.
 *
 * It only compares numbers the mod already computed. Nothing here reads the
 * world or sends anything; it has no Minecraft imports so it can be tested.
 */
public final class GrindSession {
 public enum Kind { GAIN, MILESTONE, ROW_DONE, STREAK }
 /** {@code amount}: units gained, milestone percent, or streak length. */
 public record Event(Kind kind,String goal,String item,double amount){}

 /** A streak survives this long without a gain; Sack messages arrive in batches. */
 public static final long STREAK_GAP_MS=45_000;
 /** Collection rate is measured over this much recent history. */
 public static final long RATE_WINDOW_MS=5*60_000;
 /** After this long without a gain the "now grinding" row falls back to the first open one. */
 public static final long FOCUS_MS=10*60_000;
 private static final int[] MILESTONES={25,50,75};
 private static final int[] STREAK_MARKS={5,10,25,50,100,150,250,500};

 private static final class Track {
  double value;long total;long lastGainAt;int milestone;boolean doneFired;
  final ArrayDeque<double[]> samples=new ArrayDeque<>();
 }
 private final Map<String,Track> tracks=new HashMap<>();
 private int streak,bestStreak,streakMarkFired;private long lastGainAt,activeMs,lastActiveMark;

 private static String key(String goal,String item){return goal+"|"+item;}

 /** Feed the rows of one goal after each recompute. Returns what just happened. */
 public List<Event> update(String goal,List<MaterialProgress.Row> rows,long now){return update(goal,rows,now,false);}
 /**
  * @param quiet take the rows as a new baseline without events: used while a storage menu is
  *        open, where a count jumping up means "the mod just learned it", not "the player collected it".
  */
 public List<Event> update(String goal,List<MaterialProgress.Row> rows,long now,boolean quiet){
  List<Event> events=new ArrayList<>();Set<String> present=new HashSet<>();boolean gained=false;
  for(MaterialProgress.Row row:rows){
   String key=key(goal,row.id());present.add(key);
   Track track=tracks.get(key);double value=row.equivalent();
   if(track==null||track.total!=row.total()||quiet){
    // First sight, or the goal quantity changed: this is a baseline, never a gain.
    // The same row seen again keeps what it already celebrated: a banner is shown once, never replayed.
    Track before=track!=null&&track.total==row.total()?track:null;
    track=new Track();track.value=value;track.total=row.total();
    track.milestone=Math.max(milestone(row.fraction()),before==null?0:before.milestone);track.doneFired=row.done()||(before!=null&&before.doneFired);
    if(before!=null)track.lastGainAt=before.lastGainAt;
    track.samples.add(new double[]{now,value});tracks.put(key,track);continue;
   }
   double delta=value-track.value;
   if(delta<-1e-9){
    // Crafting or moving items consumed stock. Start measuring again from here.
    // Counts also dip for a moment when items move between inventory and Sacks; milestones already shown stay shown.
    track.value=value;track.samples.clear();track.samples.add(new double[]{now,value});continue;
   }
   if(delta<=1e-9)continue;
   track.value=value;track.lastGainAt=now;track.samples.add(new double[]{now,value});
   while(track.samples.size()>2&&now-track.samples.peekFirst()[0]>RATE_WINDOW_MS)track.samples.removeFirst();
   gained=true;events.add(new Event(Kind.GAIN,goal,row.id(),delta));
   if(row.done()){if(!track.doneFired){track.doneFired=true;events.add(new Event(Kind.ROW_DONE,goal,row.id(),100));}}
   else{int reached=milestone(row.fraction());if(reached>track.milestone)events.add(new Event(Kind.MILESTONE,goal,row.id(),MILESTONES[reached-1]));}
   track.milestone=Math.max(track.milestone,milestone(row.fraction()));
  }
  tracks.keySet().removeIf(key->key.startsWith(goal+"|")&&!present.contains(key));
  if(gained){
   streak=streak>0&&now-lastGainAt<=STREAK_GAP_MS?streak+1:1;
   if(lastActiveMark>0&&now-lastActiveMark<=STREAK_GAP_MS)activeMs+=now-lastActiveMark;
   lastActiveMark=now;lastGainAt=now;bestStreak=Math.max(bestStreak,streak);
   // Each streak mark is announced once per session, when it is first beaten.
   for(int mark:STREAK_MARKS)if(streak==mark&&mark>streakMarkFired){streakMarkFired=mark;events.add(new Event(Kind.STREAK,goal,"",mark));}
  }
  return events;
 }
 private static int milestone(double fraction){int reached=0;for(int i=0;i<MILESTONES.length;i++)if(fraction*100>=MILESTONES[i]-1e-9)reached=i+1;return reached;}

 /** The material the player is collecting right now; "" when every row is done. */
 public String focus(String goal,List<MaterialProgress.Row> rows,long now){
  String recent=recent(goal,rows,now);if(!recent.isEmpty())return recent;
  for(MaterialProgress.Row row:rows)if(!row.done())return row.id();
  return "";
 }
 /** The open material that gained most recently, or "" when nothing was collected lately. */
 public String recent(String goal,List<MaterialProgress.Row> rows,long now){
  String best="";long latest=0;
  for(MaterialProgress.Row row:rows){
   if(row.done())continue;
   Track track=tracks.get(key(goal,row.id()));
   if(track!=null&&track.lastGainAt>latest&&now-track.lastGainAt<=FOCUS_MS){latest=track.lastGainAt;best=row.id();}
  }
  return best;
 }
 /** Units per hour over the recent window; 0 when there is not enough evidence yet. */
 public double ratePerHour(String goal,String item,long now){
  Track track=tracks.get(key(goal,item));
  if(track==null||track.samples.size()<2||now-track.lastGainAt>RATE_WINDOW_MS)return 0;
  double[] first=track.samples.peekFirst(),last=track.samples.peekLast();
  // Measure up to "now": a pause after the last gain must slow the rate, not freeze it.
  double span=now-first[0];
  if(span<5_000)return 0;
  return Math.max(0,(last[1]-first[1])/span*3_600_000.0);
 }
 public long lastGainAt(String goal,String item){Track track=tracks.get(key(goal,item));return track==null?0:track.lastGainAt;}
 public int streak(long now){return now-lastGainAt<=STREAK_GAP_MS?streak:0;}
 /** 1 just after a gain, falling to 0 as the streak is about to expire. */
 public double streakLife(long now){return streak(now)==0?0:Math.clamp(1-(now-lastGainAt)/(double)STREAK_GAP_MS,0,1);}
 public int bestStreak(){return bestStreak;}
 /** Time spent actually collecting: gaps longer than a streak do not count. */
 public long activeMs(){return activeMs;}
 /** Removes and returns active time so the caller can add it to lifetime stats once. */
 public long drainActiveMs(){long out=activeMs;activeMs=0;return out;}
 public void reset(){tracks.clear();streak=0;streakMarkFired=0;lastGainAt=0;lastActiveMark=0;}

 /** "~12 min", "~1 h 20 min", "" when unknown. */
 public static String eta(double remaining,double ratePerHour){
  if(!(ratePerHour>0)||!(remaining>0))return "";
  double minutes=remaining/ratePerHour*60;
  if(minutes<1)return "<1 min";
  if(minutes<60)return String.format(Locale.US,"~%.0f min",Math.ceil(minutes));
  if(minutes<48*60){long h=(long)(minutes/60),m=(long)Math.ceil(minutes-h*60);if(m==60){h++;m=0;}return m==0?"~"+h+" h":"~"+h+" h "+m+" min";}
  return String.format(Locale.US,"~%.0f days",Math.ceil(minutes/1440));
 }
 /** "+1.2k/h" style rate; "" when unknown. */
 public static String rate(double perHour){
  if(!(perHour>0))return "";
  if(perHour>=10_000)return String.format(Locale.US,"%.0fk/h",perHour/1000);
  if(perHour>=1_000)return String.format(Locale.US,"%.1fk/h",perHour/1000);
  if(perHour>=10)return String.format(Locale.US,"%.0f/h",perHour);
  return String.format(Locale.US,"%.1f/h",perHour);
 }
}
