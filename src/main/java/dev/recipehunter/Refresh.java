package dev.recipehunter;

import java.util.*;

/**
 * Decides whether goal progress must be recomputed. Rebuilding every recipe
 * tree four times a second costs frame time; almost always nothing changed.
 */
public final class Refresh {
 /** Forge countdowns and other timed data are refreshed at least this often. */
 public static final int MAX_AGE_TICKS=40;
 private Map<String,Long> pool;private long revision=Long.MIN_VALUE;private int at=Integer.MIN_VALUE;

 public boolean needed(Map<String,Long> currentPool,long currentRevision,int cached,int goals,int tick){
  if(pool==null||cached!=goals)return true;
  if(currentRevision!=revision||tick-at>=MAX_AGE_TICKS)return true;
  return !pool.equals(currentPool);
 }
 public void done(Map<String,Long> currentPool,long currentRevision,int tick){
  pool=new HashMap<>(currentPool);revision=currentRevision;at=tick;
 }
 public void invalidate(){pool=null;}
}
