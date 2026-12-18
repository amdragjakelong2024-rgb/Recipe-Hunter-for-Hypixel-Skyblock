package dev.recipehunter;

import java.util.*;

/**
 * Grind achievements. They are a local scrapbook only: earned from numbers the
 * mod already tracks, stored in the player's own config file, never sent anywhere.
 */
public final class Achievements {
 private Achievements(){}

 /** Lifetime counters, saved with the book. */
 public static final class Stats {
  public long items,activeSeconds,rowsDone,goalsDone;public int bestStreak;
 }
 public record Badge(String id,String name,String description,String icon,java.util.function.Predicate<Stats> earned,java.util.function.ToDoubleFunction<Stats> progress){}

 private static Badge items(String id,String name,long n,String icon){
  return new Badge(id,name,"Collect "+String.format(Locale.US,"%,d",n)+" tracked items",icon,s->s.items>=n,s->Math.min(1,s.items/(double)n));
 }
 private static Badge streak(String id,String name,int n,String icon){
  return new Badge(id,name,"Reach a "+n+"x collecting streak",icon,s->s.bestStreak>=n,s->Math.min(1,s.bestStreak/(double)n));
 }
 private static Badge minutes(String id,String name,long n,String icon){
  return new Badge(id,name,"Spend "+(n>=60?(n/60)+" h":n+" min")+" actively collecting",icon,s->s.activeSeconds>=n*60,s->Math.min(1,s.activeSeconds/(double)(n*60)));
 }
 private static Badge rows(String id,String name,long n,String icon){
  return new Badge(id,name,n==1?"Finish one material of a goal":"Finish "+n+" materials",icon,s->s.rowsDone>=n,s->Math.min(1,s.rowsDone/(double)n));
 }
 private static Badge goals(String id,String name,long n,String icon){
  return new Badge(id,name,n==1?"Complete a saved recipe":"Complete "+n+" saved recipes",icon,s->s.goalsDone>=n,s->Math.min(1,s.goalsDone/(double)n));
 }

 public static final List<Badge> ALL=List.of(
  items("FIRST_HAUL","First Haul",1,"COBBLESTONE"),
  items("ITEMS_1K","Warmed Up",1_000,"ENCHANTED_COBBLESTONE"),
  items("ITEMS_10K","Stack Attack",10_000,"ENCHANTED_IRON"),
  items("ITEMS_100K","Hoarder",100_000,"ENCHANTED_GOLD_BLOCK"),
  items("ITEMS_1M","Bottomless Sacks",1_000_000,"ENCHANTED_DIAMOND_BLOCK"),
  streak("STREAK_10","On a Roll",10,"ENCHANTED_REDSTONE"),
  streak("STREAK_50","In the Zone",50,"ENCHANTED_GLOWSTONE"),
  streak("STREAK_150","Unstoppable",150,"ENCHANTED_BLAZE_ROD"),
  minutes("TIME_30","Half-Hour Hero",30,"ENCHANTED_COAL"),
  minutes("TIME_300","Marathon Miner",300,"ENCHANTED_COAL_BLOCK"),
  rows("ROW_1","Checked Off",1,"ENCHANTED_EMERALD"),
  rows("ROW_25","List Crusher",25,"ENCHANTED_EMERALD_BLOCK"),
  goals("GOAL_1","Crafted It",1,"ENCHANTED_DIAMOND"),
  goals("GOAL_10","Master Crafter",10,"REFINED_DIAMOND"));

 /** Adds every newly earned badge to {@code owned} and returns them in order. */
 public static List<Badge> unlock(Stats stats,Set<String> owned){
  List<Badge> fresh=new ArrayList<>();
  for(Badge badge:ALL)if(!owned.contains(badge.id())&&badge.earned().test(stats)){owned.add(badge.id());fresh.add(badge);}
  return fresh;
 }
 /** The unearned badge closest to completion, for a "next up" hint; null when all are earned. */
 public static Badge next(Stats stats,Set<String> owned){
  Badge best=null;double top=-1;
  for(Badge badge:ALL){if(owned.contains(badge.id()))continue;double p=badge.progress().applyAsDouble(stats);if(p>top){top=p;best=badge;}}
  return best;
 }
}
