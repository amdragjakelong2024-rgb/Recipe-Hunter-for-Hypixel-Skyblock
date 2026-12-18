package dev.recipehunter;

import java.nio.file.*;
import java.util.*;

/**
 * Hypixel moves the player between servers (hub, island, mines) on one network
 * connection. Storage evidence must survive those moves and a game restart, so
 * the counter keeps working without reopening Sacks.
 */
final class SessionTest {
 static void run(Catalog c)throws Exception{
  // One network link = one session, however many worlds the proxy sends us to.
  Session session=new Session();Object link=new Object();
  PlannerTest.check(session.begin(link),"first join starts a session");
  PlannerTest.check(!session.begin(link),"world change on the same link keeps the session");
  PlannerTest.check(!session.begin(link),"repeated world changes keep the session");
  PlannerTest.check(session.begin(new Object()),"a new network link starts a new session");
  PlannerTest.check(session.begin(null),"an unknown link is treated as a new session");
  PlannerTest.check(session.begin(null),"unknown links never match each other");

  // Sack and Ender Chest evidence round-trips through disk.
  MenuTracker menus=new MenuTracker();long at=1_700_000_000_000L;
  menus.observeSack("ENCHANTED_DIAMOND",320,at);
  menus.sackMessage("[Sacks] +64 items. (Last 5s.)",Map.of("DIAMOND",64L));
  menus.observeSack("MITHRIL_ORE",10,at);menus.uncertainSacks.add("MITHRIL_ORE");
  menus.ender.replace("page:1",Map.of("ENCHANTED_DIAMOND_BLOCK",3L));
  long before=menus.revision;
  menus.sackMessage("[Sacks] +1 items. (Last 5s.)",Map.of("DIAMOND",1L));
  PlannerTest.check(menus.revision!=before,"a Sack message marks storage as changed");

  Path file=Files.createTempFile("recipehunter-storage",".json");
  try{
   menus.write(file,"profile-a");
   MenuTracker restored=new MenuTracker();
   PlannerTest.check(restored.restore(MenuTracker.read(file),"profile-a"),"saved storage is restored");
   ProgressTest.eq(restored.stock().getOrDefault("ENCHANTED_DIAMOND",0L),320,"Sack snapshot survives restart");
   ProgressTest.eq(restored.stock().getOrDefault("DIAMOND",0L),65,"Sack chat count survives restart");
   ProgressTest.eq(restored.stock().getOrDefault("ENCHANTED_DIAMOND_BLOCK",0L),3,"Ender Chest snapshot survives restart");
   PlannerTest.check(!restored.sacks.containsKey("MITHRIL_ORE"),"an uncertain balance is never saved as fact");
   PlannerTest.check(restored.sackSnapshots.containsKey("ENCHANTED_DIAMOND"),"snapshot age survives restart");

   // New chat changes keep adding to the restored balance: no Sack reopen needed.
   restored.sackMessage("[Sacks] +100 items. (Last 5s.)",Map.of("DIAMOND",100L));
   ProgressTest.eq(restored.stock().getOrDefault("DIAMOND",0L),165,"counting continues from the restored balance");

   MenuTracker other=new MenuTracker();
   PlannerTest.check(!other.restore(MenuTracker.read(file),"profile-b"),"another account never inherits storage");
   PlannerTest.check(other.stock().isEmpty(),"rejected storage leaves the tracker empty");

   Files.writeString(file,"{ not json");
   PlannerTest.check(MenuTracker.read(file)==null,"a damaged storage file is ignored, not fatal");
   Files.delete(file);
   PlannerTest.check(MenuTracker.read(file)==null,"a missing storage file is ignored");
   PlannerTest.check(!new MenuTracker().restore(null,"profile-a"),"nothing to restore is not an error");
  }finally{Files.deleteIfExists(file);}

  // Recomputing is skipped while nothing changed, and forced when it is stale.
  Refresh refresh=new Refresh();Map<String,Long> pool=new HashMap<>(Map.of("DIAMOND",5L));
  PlannerTest.check(refresh.needed(pool,1,1,1,0),"first pass always computes");
  refresh.done(pool,1,0);
  PlannerTest.check(!refresh.needed(new HashMap<>(pool),1,1,1,5),"identical stock skips the recompute");
  PlannerTest.check(refresh.needed(Map.of("DIAMOND",6L),1,1,1,5),"a new item triggers a recompute");
  PlannerTest.check(refresh.needed(pool,2,1,1,5),"a storage change triggers a recompute");
  PlannerTest.check(refresh.needed(pool,1,0,1,5),"cleared caches trigger a recompute");
  PlannerTest.check(refresh.needed(pool,1,1,1,Refresh.MAX_AGE_TICKS),"timed data is refreshed periodically");
  System.out.println("PASS: session continuity, storage persistence and refresh skipping");
 }
}
