package dev.recipehunter;

import java.nio.file.*;
import java.util.*;

/** Grind session, achievements, location hints and armor sets: all pure logic. */
final class FunTest {
 private static void same(Object actual,Object expected,String message){PlannerTest.check(Objects.equals(actual,expected),message+" (got "+actual+")");}
 private static MaterialProgress.Row row(String id,double have,long total){return new MaterialProgress.Row(id,(long)have,total,0,0,false,have,"");}
 private static long count(List<GrindSession.Event> events,GrindSession.Kind kind){return events.stream().filter(e->e.kind()==kind).count();}

 static void run(Catalog c)throws Exception{
  // --- Grind session ---
  GrindSession s=new GrindSession();long t=1_000_000;
  PlannerTest.check(s.update("G",List.of(row("A",10,100),row("B",0,50)),t).isEmpty(),"first sight is a baseline, not a gain");
  same(s.focus("G",List.of(row("A",10,100),row("B",0,50)),t),"A","without gains the first open row is in focus");
  var e=s.update("G",List.of(row("A",10,100),row("B",5,50)),t+=10_000);
  same(count(e,GrindSession.Kind.GAIN),1L,"a gain is reported once");
  same(e.getFirst().amount(),5.0,"gain amount");
  same(s.focus("G",List.of(row("A",10,100),row("B",5,50)),t),"B","the material just collected takes focus");
  same(s.streak(t),1,"streak starts at one");
  PlannerTest.check(s.update("G",List.of(row("A",10,100),row("B",5,50)),t+=5_000).isEmpty(),"no change, no event");
  e=s.update("G",List.of(row("A",10,100),row("B",13,50)),t+=5_000);
  same(count(e,GrindSession.Kind.MILESTONE),1L,"crossing 25% is a milestone");
  same(e.stream().filter(x->x.kind()==GrindSession.Kind.MILESTONE).findFirst().orElseThrow().amount(),25.0,"milestone percent");
  same(s.streak(t),2,"streak grows with each batch");
  e=s.update("G",List.of(row("A",10,100),row("B",14,50)),t+=5_000);
  same(count(e,GrindSession.Kind.MILESTONE),0L,"a milestone fires once");
  double rate=s.ratePerHour("G","B",t);
  PlannerTest.check(rate>0,"rate known after two gains");
  // B went 0 -> 14 over 25 s since its baseline sample.
  PlannerTest.check(Math.abs(rate-14/25.0*3600)<1,"rate is units per hour over the window (got "+rate+")");
  PlannerTest.check(s.ratePerHour("G","B",t+60_000)<rate,"a pause lowers the rate instead of freezing it");
  same(s.ratePerHour("G","B",t+GrindSession.RATE_WINDOW_MS+1),0.0,"stale rate is dropped");
  e=s.update("G",List.of(row("A",10,100),row("B",50,50)),t+=5_000);
  same(count(e,GrindSession.Kind.ROW_DONE),1L,"finishing a row is its own event");
  same(count(e,GrindSession.Kind.MILESTONE),0L,"a finished row does not also fire milestones");
  same(s.focus("G",List.of(row("A",10,100),row("B",50,50)),t),"A","focus leaves a finished row");
  // Crafting consumes stock: never a negative gain, and later gains still count.
  PlannerTest.check(s.update("G",List.of(row("A",2,100),row("B",50,50)),t+=5_000).isEmpty(),"consumed stock is not an event");
  same(count(s.update("G",List.of(row("A",3,100),row("B",50,50)),t+=5_000),GrindSession.Kind.GAIN),1L,"gains resume after stock was consumed");
  same(s.streak(t+GrindSession.STREAK_GAP_MS+1),0,"streak expires after a long pause");
  PlannerTest.check(s.streakLife(t)>0.99&&s.streakLife(t+GrindSession.STREAK_GAP_MS/2)<0.51,"streak life drains over the gap");
  e=s.update("G",List.of(row("A",4,100),row("B",50,50)),t+=GrindSession.STREAK_GAP_MS+5_000);
  same(s.streak(t),1,"a new streak starts from one");
  PlannerTest.check(s.bestStreak()>=4,"best streak is remembered");
  // Shown once: counts dip and recover while items move between inventory and Sacks.
  GrindSession once=new GrindSession();long o=7_000_000;once.update("G",List.of(row("A",20,100)),o);
  same(count(once.update("G",List.of(row("A",30,100)),o+=1000),GrindSession.Kind.MILESTONE),1L,"25% shown");
  once.update("G",List.of(row("A",10,100)),o+=1000);
  same(count(once.update("G",List.of(row("A",30,100)),o+=1000),GrindSession.Kind.MILESTONE),0L,"a dip and recovery never replays a milestone");
  same(count(once.update("G",List.of(row("A",100,100)),o+=1000),GrindSession.Kind.ROW_DONE),1L,"completion shown");
  once.update("G",List.of(row("A",90,100)),o+=1000);
  same(count(once.update("G",List.of(row("A",100,100)),o+=1000),GrindSession.Kind.ROW_DONE),0L,"completion is never shown twice");
  once.update("G",List.of(row("A",40,100)),o+=1000,true);
  var replay=once.update("G",List.of(row("A",100,100)),o+=1000);
  same(count(replay,GrindSession.Kind.ROW_DONE)+count(replay,GrindSession.Kind.MILESTONE),0L,"a storage menu in between does not reset what was shown");
  PlannerTest.check(count(once.update("G",List.of(row("A",0,250)),o+=1000),GrindSession.Kind.GAIN)==0&&count(once.update("G",List.of(row("A",70,250)),o+=1000),GrindSession.Kind.MILESTONE)==1,"a new quantity is a new goal and celebrates again");
  GrindSession streaks=new GrindSession();long k=8_000_000;streaks.update("G",List.of(row("A",0,100000)),k);int marksSeen=0,value=0;
  for(int round=0;round<3;round++){for(int i=0;i<10;i++)marksSeen+=count(streaks.update("G",List.of(row("A",++value,100000)),k+=1000),GrindSession.Kind.STREAK);k+=GrindSession.STREAK_GAP_MS+1000;}
  same(marksSeen,2,"streak marks 5 and 10 are announced once, not on every new streak");
  // Changing the goal quantity is a new baseline.
  PlannerTest.check(s.update("G",List.of(row("A",40,200),row("B",50,50)),t+=1_000).isEmpty(),"a new total is a baseline");
  // Streak marks fire exactly at their thresholds.
  GrindSession marks=new GrindSession();long m=5_000_000;marks.update("G",List.of(row("A",0,1000)),m);int fired=0;
  for(int i=1;i<=10;i++)fired+=count(marks.update("G",List.of(row("A",i,1000)),m+=1_000),GrindSession.Kind.STREAK);
  same(fired,2,"streak marks at 5 and 10");
  PlannerTest.check(marks.activeMs()==9_000,"active time counts the gaps inside a streak (got "+marks.activeMs()+")");
  same(marks.drainActiveMs(),9_000L,"active time is drained once");same(marks.activeMs(),0L,"drained");
  same(GrindSession.eta(10,60),"~10 min","minutes");same(GrindSession.eta(90,60),"~1 h 30 min","hours and minutes");
  same(GrindSession.eta(120,60),"~2 h","whole hours");same(GrindSession.eta(0.001,60),"<1 min","almost done");
  same(GrindSession.eta(5,0),"","unknown rate has no ETA");same(GrindSession.eta(1e6,1),"~41667 days","very long");
  same(GrindSession.rate(1234),"1.2k/h","thousands");same(GrindSession.rate(42),"42/h","plain");same(GrindSession.rate(2.5),"2.5/h","slow");same(GrindSession.rate(0),"","unknown");

  // --- Achievements ---
  var stats=new Achievements.Stats();Set<String> owned=new LinkedHashSet<>();
  PlannerTest.check(Achievements.unlock(stats,owned).isEmpty(),"nothing earned at zero");
  same(Achievements.next(stats,owned).id(),"FIRST_HAUL","first badge is suggested first");
  stats.items=1500;
  same(Achievements.unlock(stats,owned).stream().map(Achievements.Badge::id).toList(),List.of("FIRST_HAUL","ITEMS_1K"),"several badges can unlock together, in order");
  PlannerTest.check(Achievements.unlock(stats,owned).isEmpty(),"a badge unlocks once");
  stats.bestStreak=10;stats.rowsDone=1;stats.goalsDone=1;stats.activeSeconds=30*60;
  same(Achievements.unlock(stats,owned).size(),4,"streak, row, goal and time badges");
  PlannerTest.check(new HashSet<>(Achievements.ALL.stream().map(Achievements.Badge::id).toList()).size()==Achievements.ALL.size(),"badge ids are unique");
  for(var badge:Achievements.ALL){PlannerTest.check(!c.item(badge.icon()).name.equals(badge.icon()),"badge icon exists in the catalogue: "+badge.icon());double p=badge.progress().applyAsDouble(stats);PlannerTest.check(p>=0&&p<=1,"progress in range "+badge.id());}
  stats.items=Long.MAX_VALUE;stats.bestStreak=Integer.MAX_VALUE;stats.rowsDone=1000;stats.goalsDone=1000;stats.activeSeconds=1_000_000;Achievements.unlock(stats,owned);
  same(owned.size(),Achievements.ALL.size(),"every badge is reachable");PlannerTest.check(Achievements.next(stats,owned)==null,"nothing left to suggest");
  // Stats and badges survive a save.
  Book book=new Book();book.stats.items=77;book.stats.bestStreak=9;book.achievements.add("FIRST_HAUL");
  Path file=Files.createTempDirectory("rh-fun").resolve("book.json");book.write(file);Book loaded=Book.read(file);
  PlannerTest.check(loaded.stats.items==77&&loaded.stats.bestStreak==9&&loaded.achievements.contains("FIRST_HAUL"),"stats and badges persist");
  Files.writeString(file,"{\"goals\":[]}");loaded=Book.read(file);
  PlannerTest.check(loaded.stats!=null&&loaded.achievements!=null&&loaded.grindEffects&&loaded.miningSound&&loaded.locationHints,"old book files get defaults");

  // --- Location hints ---
  Map<String,Integer> none=Map.of();
  same(Locations.forItem(c,"REFINED_DIAMOND",none).name(),"Dwarven Mines - Royal Mines","refined diamond points at diamonds");
  same(Locations.forItem(c,"ENCHANTED_DIAMOND_BLOCK",none).name(),"Dwarven Mines - Royal Mines","enchanted block");
  same(Locations.forItem(c,"REFINED_TITANIUM",none).name(),"Dwarven Mines","titanium");
  same(Locations.forItem(c,"ENCHANTED_IRON_BLOCK",none).name(),"Dwarven Mines - Royal Mines","iron");
  same(Locations.forItem(c,"PERFECT_JADE_GEM",none).name(),"Crystal Hollows - Mithril Deposits","gemstone tier does not matter");
  same(Locations.forItem(c,"FINE_RUBY_GEM",none).name(),"Crystal Hollows","ruby");
  PlannerTest.check(Locations.forItem(c,"PLASMA",none)==null,"no hint when the mod has nothing honest to say");
  PlannerTest.check(Locations.forItem(c,"MITHRIL_PLATE",none)==null,"multi-ingredient items get no single place");
  PlannerTest.check(Locations.forItem(c,null,none)==null,"null is safe");
  var diamonds=Locations.forItem(c,"REFINED_DIAMOND",none);
  PlannerTest.check(diamonds.here("skyblock\n \u23e3 royal mines\n"),"recognises being there");
  PlannerTest.check(!diamonds.here("skyblock\n \u23e3 village\n")&&!diamonds.here("")&&!diamonds.here(null),"and not being there");

  // --- HUD content ---
  Book.Goal x555=new Book.Goal("TITANIUM_DRILL_3");RecipeProgress hudEngine=new RecipeProgress(c);GrindSession hud=new GrindSession();long h=9_000_000;
  var first=hudEngine.displayed(hudEngine.evaluate(x555,Map.of("TITANIUM_DRILL_2",1L,"REFINED_TITANIUM",16L,"REFINED_DIAMOND",17L),Map.of(),Map.of()),x555).stream().map(RecipeProgress.Node::row).toList();
  hud.update(x555.id,first,h);
  var second=hudEngine.displayed(hudEngine.evaluate(x555,Map.of("TITANIUM_DRILL_2",1L,"REFINED_TITANIUM",16L,"REFINED_DIAMOND",18L),Map.of(),Map.of()),x555).stream().map(RecipeProgress.Node::row).toList();
  hud.update(x555.id,second,h+=30_000);
  HudView view=HudView.build(c,x555,second,hud,"skyblock\n royal mines",h,true);
  same(view.focus().id(),"REFINED_DIAMOND","the HUD focuses the material just collected");
  same(view.focus().detail(),"Grind: 24x Ench. Diamond Block","focus says what to grind, counting the plates");
  PlannerTest.check(view.focus().pace().contains("/h")&&view.focus().pace().contains("left"),"focus shows pace and time left (got "+view.focus().pace()+")");
  same(view.others().stream().map(HudView.Line::id).toList(),List.of("ENCHANTED_IRON_BLOCK","PLASMA","REFINED_TITANIUM","ENCHANTED_GOLD_BLOCK","GLACITE_JEWEL"),"open materials are listed, the focused one is not repeated");
  same(view.hidden(),1,"the sixth open material is counted, not listed");
  same(view.others().getFirst().count(),"0 / 12","other rows show a plain count");
  same(view.others().get(2).count(),"16 / 26","partly collected rows show how far along they are");
  same(view.placeText(),"\u00bb Here: Dwarven Mines - Royal Mines","location line when already there");
  same(HudView.build(c,x555,second,hud,"skyblock\n village",h,true).placeText(),"\u00bb Go to: Dwarven Mines - Royal Mines","location line when elsewhere");
  same(HudView.build(c,x555,second,hud,"",h,false).placeText(),"","location hints can be switched off");
  PlannerTest.check(Math.abs(view.overall()-MaterialProgress.overall(second))<1e-9&&view.overall()>0.1&&view.overall()<0.5,"overall progress is the row average");
  var finished=hudEngine.displayed(hudEngine.evaluate(x555,Map.of("TITANIUM_DRILL_2",1L,"REFINED_TITANIUM",16L,"REFINED_DIAMOND",20L,"ENCHANTED_IRON_BLOCK",2L,"PLASMA",20L,"MITHRIL_PLATE",10L),Map.of(),Map.of()),x555).stream().map(RecipeProgress.Node::row).toList();
  HudView ready=HudView.build(c,x555,finished,hud,"",h,true);
  PlannerTest.check(ready.complete()&&ready.others().isEmpty()&&ready.placeText().isEmpty(),"a goal with every material shows the ready state");
  same(ready.idleTitle(),"All materials ready!","ready wording");PlannerTest.check(ready.done()>0,"finished materials collapse into a count");same(ready.doneText(),ready.done()+" done","done wording");
  // A material whose remainder is in the Forge is not something to grind: it steps aside and is labelled.
  var forging=new MaterialProgress.Row("REFINED_DIAMOND",18,20,0,2,false,18,"",2,2);
  HudView mixed=HudView.build(c,x555,List.of(forging,row("PLASMA",0,20)),new GrindSession(),"",h,true);
  same(mixed.focus().id(),"PLASMA","the Forge row is never 'now grinding'");
  same(mixed.others().getFirst().count(),"2 in Forge","it is listed with what is in the Forge");
  PlannerTest.check(mixed.others().getFirst().waiting(),"and marked as waiting");
  HudView onlyForge=HudView.build(c,x555,List.of(forging),new GrindSession(),"",h,true);
  same(onlyForge.idleTitle(),"Waiting for the Forge","with nothing else to collect the HUD says so");
  PlannerTest.check(onlyForge.focus()==null&&onlyForge.others().size()==1,"and still shows what is in the Forge");
  List<MaterialProgress.Row> many=new ArrayList<>();for(int i=0;i<12;i++)many.add(row("ITEM_"+i,0,10));
  HudView crowded=HudView.build(c,new Book.Goal("X"),many,new GrindSession(),"",h,true);
  same(crowded.others().size(),HudView.MAX_OTHERS,"long lists are capped");same(crowded.hidden(),12-1-HudView.MAX_OTHERS,"the rest is counted");same(crowded.moreText(),"+6 more in /rh","hidden wording");
  // Choosing what to track. The owner's case: Plasma cannot be mined, Enchanted Gold Block can.
  Book.Goal pick=new Book.Goal("TITANIUM_DRILL_3");List<MaterialProgress.Row> left=List.of(row("PLASMA",0,20),row("ENCHANTED_GOLD_BLOCK",0,20),row("REFINED_DIAMOND",27,30));
  same(HudView.build(c,pick,left,new GrindSession(),"",h,true).focus().id(),"ENCHANTED_GOLD_BLOCK","something that can be mined is tracked before something that cannot");
  same(HudView.build(c,pick,List.of(row("PLASMA",0,20)),new GrindSession(),"",h,true).focus().id(),"PLASMA","an uncraftable material is still tracked when it is all that is left");
  pick.focus="REFINED_DIAMOND";
  same(HudView.build(c,pick,left,new GrindSession(),"",h,true).focus().id(),"REFINED_DIAMOND","the player's pick wins");
  GrindSession gains=new GrindSession();gains.update(pick.id,left,h);gains.update(pick.id,List.of(row("PLASMA",0,20),row("ENCHANTED_GOLD_BLOCK",1,20),row("REFINED_DIAMOND",27,30)),h+1000);
  same(HudView.build(c,pick,left,gains,"",h+1000,true).focus().id(),"REFINED_DIAMOND","and holds even while another material is being collected");
  same(HudView.build(c,pick,List.of(row("PLASMA",0,20),row("ENCHANTED_GOLD_BLOCK",1,20),row("REFINED_DIAMOND",30,30)),gains,"",h+1000,true).focus().id(),"ENCHANTED_GOLD_BLOCK","until the picked material is finished");
  pick.focus="NOT_IN_THIS_RECIPE";
  same(HudView.build(c,pick,left,new GrindSession(),"",h,true).focus().id(),"ENCHANTED_GOLD_BLOCK","a stale pick is ignored");
  pick.focus=null;
  same(HudView.build(c,pick,left,new GrindSession(),"",h,true).focus().id(),"ENCHANTED_GOLD_BLOCK","a goal saved before picks existed still works");
  List<String> cycle=HudView.open(left);
  same(cycle,List.of("PLASMA","ENCHANTED_GOLD_BLOCK","REFINED_DIAMOND"),"open materials in HUD order");
  same(HudView.next(cycle,"ENCHANTED_GOLD_BLOCK"),"REFINED_DIAMOND","next material");same(HudView.next(cycle,"REFINED_DIAMOND"),"PLASMA","wraps around");
  same(HudView.next(cycle,""),"PLASMA","starts at the first");same(HudView.next(List.of(),"X"),"","nothing to cycle");
  same(HudView.open(List.of(row("A",5,5),new MaterialProgress.Row("B",18,20,0,2,false,18,"",2,2),row("C",0,5))),List.of("C"),"finished and Forge-waiting materials cannot be picked");
  HudView clickable=HudView.build(c,new Book.Goal("TITANIUM_DRILL_3"),left,new GrindSession(),"",h,true);
  same(HudPanels.lineAt(clickable,24+70+5+1),"PLASMA","a click on the first listed line picks it");
  same(HudPanels.lineAt(clickable,24+70+5+12),"REFINED_DIAMOND","second line");
  same(HudPanels.lineAt(clickable,24+70+5+30),"","below the list picks nothing");same(HudPanels.lineAt(clickable,40),"","the focused block is not a list line");same(HudPanels.lineAt(null,100),"","no view, no pick");

  // A storage menu teaches the mod a bigger number: that is knowledge, not a gain.
  GrindSession quiet=new GrindSession();quiet.update("G",List.of(row("A",0,100)),1000);
  PlannerTest.check(quiet.update("G",List.of(row("A",60,100)),2000,true).isEmpty(),"opening a Sack never fires milestones");
  same(count(quiet.update("G",List.of(row("A",61,100)),3000),GrindSession.Kind.GAIN),1L,"real gains count again afterwards");
  same(count(quiet.update("G",List.of(row("A",61,100)),4000),GrindSession.Kind.MILESTONE),0L,"and the learned amount never replays its milestones");

  // --- Armor sets ---
  int shared=c.items.size();
  Catalog sets=new Catalog(Files.newInputStream(Path.of(System.getProperty("recipehunter.catalog"))));
  int before=sets.items.size(),added=sets.addArmorSets();
  PlannerTest.check(added>20,"armor sets found (got "+added+")");
  same(sets.items.size(),before+added,"sets are extra entries");same(sets.addArmorSets(),0,"adding twice changes nothing");
  same(c.items.size(),shared,"the shared catalogue is untouched");
  String set=sets.setOf("HARDENED_DIAMOND_HELMET");
  same(set,"ARMOR_SET_HARDENED_DIAMOND","a piece knows its set");
  same(sets.item(set).name,"Hardened Diamond Armor (Full Set)","set name");
  same(sets.iconId(set),"HARDENED_DIAMOND_CHESTPLATE","a set is drawn as its chestplate");same(sets.iconId("DIAMOND"),"DIAMOND","other icons unchanged");
  same(sets.setOf("DIAMOND"),"","non-armor has no set");same(sets.setOf(set),"","a set has no set");
  PlannerTest.check(Catalog.isSet(set)&&!Catalog.isSet("HARDENED_DIAMOND_HELMET")&&!Catalog.isSet(null),"set detection");
  same(sets.resolve("Hardened Diamond Armor (Full Set)"),set,"sets are searchable by name");
  // Together: one goal whose materials are the sum of the four pieces.
  RecipeProgress engine=new RecipeProgress(sets);Book.Goal whole=new Book.Goal(set);
  Map<String,Long> together=new TreeMap<>();
  for(var n:engine.displayed(engine.evaluate(whole,Map.of(),Map.of(),Map.of()),whole))together.merge(n.id,n.total,Long::sum);
  Map<String,Long> separate=new TreeMap<>();
  for(String piece:List.of("_HELMET","_CHESTPLATE","_LEGGINGS","_BOOTS")){Book.Goal g=new Book.Goal("HARDENED_DIAMOND"+piece);for(var n:engine.displayed(engine.evaluate(g,Map.of(),Map.of(),Map.of()),g))separate.merge(n.id,n.total,Long::sum);}
  same(together,separate,"a set goal needs exactly what its four pieces need");
  PlannerTest.check(!together.isEmpty()&&together.keySet().stream().noneMatch(id->id.startsWith("HARDENED_DIAMOND_")),"set rows are materials, not the pieces");
  // An owned piece covers its share: what is left is exactly the other three pieces.
  Map<String,Long> withHelmet=new TreeMap<>(),three=new TreeMap<>();
  for(var n:engine.displayed(engine.evaluate(whole,Map.of("HARDENED_DIAMOND_HELMET",1L),Map.of(),Map.of()),whole))if(!n.id.equals("HARDENED_DIAMOND_HELMET"))withHelmet.merge(n.id,n.total,Long::sum);
  for(String piece:List.of("_CHESTPLATE","_LEGGINGS","_BOOTS")){Book.Goal g=new Book.Goal("HARDENED_DIAMOND"+piece);for(var n:engine.displayed(engine.evaluate(g,Map.of(),Map.of(),Map.of()),g))three.merge(n.id,n.total,Long::sum);}
  same(withHelmet,three,"an owned piece removes its materials from the set");
  // Overall progress is the average of the rows, so one missing material never shows 0% for everything.
  same(MaterialProgress.overall(List.of(row("A",18,20),row("B",0,20))),0.45,"overall is the mean of row progress");
  same(MaterialProgress.overall(List.of()),1.0,"nothing left means complete");
  same(MaterialProgress.overall(List.of(row("A",50,20))),1.0,"overall never exceeds 100%");
  for(Catalog.Item item:sets.items.values())if(Catalog.isSet(item.id)){
   PlannerTest.check(item.routes.size()==1&&item.routes.getFirst().inputs.size()==4,"set recipe is four pieces "+item.id);
   Book.Goal g=new Book.Goal(item.id);engine.displayed(engine.evaluate(g,Map.of(),Map.of(),Map.of()),g);
  }
  System.out.println("PASS: grind session, "+Achievements.ALL.size()+" achievements, location hints and "+added+" armor sets");
 }
}
