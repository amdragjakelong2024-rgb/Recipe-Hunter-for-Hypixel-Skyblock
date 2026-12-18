package dev.recipehunter;

import java.util.*;

/** The grind line must say what to collect in the unit a player actually thinks in. */
final class GrindUnitsTest {
 private static void same(Object actual,Object expected,String message){PlannerTest.check(Objects.equals(actual,expected),message+" (got "+actual+")");}
 static void run(Catalog c)throws Exception{
  Map<String,Integer> none=Map.of();
  // The owner's case: 18/20 Refined Diamond leaves two, i.e. four Enchanted Diamond Blocks.
  same(GrindUnits.text(c,"REFINED_DIAMOND",2,none),"4x Ench. Diamond Block","refined diamond shown in blocks");
  same(GrindUnits.text(c,"REFINED_DIAMOND",20,none),"40x Ench. Diamond Block","full refined diamond cost in blocks");
  same(GrindUnits.text(c,"REFINED_DIAMOND",64,none),"128x Ench. Diamond Block (2 stacks)","stack hint from 64 up");
  same(GrindUnits.text(c,"REFINED_DIAMOND",50,none),"100x Ench. Diamond Block (1.6 stacks)","fractional stack hint");
  // Smaller units already owned: 1.75 refined left = 3 blocks + 80 enchanted.
  same(GrindUnits.text(c,"REFINED_DIAMOND",1.75,none),"3x Ench. Diamond Block + 80x Ench. Diamond","remainder in the next smaller unit");
  // Less than one block left drops to the smaller unit by itself.
  same(GrindUnits.text(c,"REFINED_DIAMOND",0.25,none),"80x Ench. Diamond (1.3 stacks)","under one block shown in enchanted");
  same(GrindUnits.text(c,"ENCHANTED_IRON_BLOCK",2,none),"320x Ench. Iron Ingot (5 stacks)","block requirement shown as what is compacted");
  same(GrindUnits.text(c,"ENCHANTED_DIAMOND",1,none),"","lowest crafted tier is not reworded as a raw count");
  same(GrindUnits.text(c,"REFINED_DIAMOND",0.00001,none),"1x Diamond","a last sliver may still reach the raw item");
  // A sliver that rounds up to a whole larger unit is shown as that unit, never "160 of 160".
  same(GrindUnits.parts(c,"REFINED_DIAMOND",0.99999,none),List.of(new GrindUnits.Part("ENCHANTED_DIAMOND_BLOCK",2)),"rounding carries into the larger unit");
  // Gemstones: never the target tier itself, always the tier being worked toward it.
  same(GrindUnits.text(c,"PERFECT_RUBY_GEM",1,none),"5x Flawless Ruby","perfect shown as flawless; crystal keeps its own row");
  same(GrindUnits.text(c,"FLAWLESS_RUBY_GEM",1,none),"80x Fine Ruby (1.3 stacks)","flawless shown as fine");
  same(GrindUnits.text(c,"FLAWLESS_RUBY_GEM",0.5,none),"40x Fine Ruby","partly covered flawless");
  same(GrindUnits.text(c,"FINE_RUBY_GEM",0.25,none),"20x Flawed Ruby","fine shown as flawed");
  // Nothing to say for finished rows, raw items and multi-ingredient recipes.
  same(GrindUnits.text(c,"REFINED_DIAMOND",0,none),"","finished row has no grind line");
  same(GrindUnits.text(c,"DIAMOND",500,none),"","raw item has no smaller unit");
  same(GrindUnits.text(c,"PLASMA",20,none),"","item without recipe has no grind line");
  same(GrindUnits.text(c,"MITHRIL_PLATE",10,none),"","multi-ingredient recipe is not a unit ladder");
  same(GrindUnits.text(c,"REFINED_DIAMOND",Double.NaN,none),"","invalid amount is ignored");
  // Every single-input chain in the catalogue: parts never lose material and never show zero.
  int chains=0;
  for(Catalog.Item item:c.items.values()){
   var ladder=GrindUnits.ladder(c,item.id,none);if(ladder.isEmpty()||GrindUnits.rawOnly(c,ladder))continue;chains++;
   PlannerTest.check(ladder.size()<=8,"ladder depth bounded "+item.id);
   for(double need:new double[]{0.01,0.5,1,2.75,37,1000}){
    var parts=GrindUnits.parts(c,item.id,need,none);
    PlannerTest.check(!parts.isEmpty()&&parts.size()<=2,"one or two parts "+item.id);
    double covered=0;
    for(var part:parts){
     PlannerTest.check(part.count()>0,"no empty part "+item.id);
     double perTop=1;for(var step:ladder){perTop*=step.perParent();if(step.id().equals(part.id()))break;}
     covered+=part.count()/perTop;
    }
    PlannerTest.check(covered>=need-1e-6,"grind line never under-reports "+item.id+" x"+need);
   }
  }
  PlannerTest.check(chains>50,"catalogue chains exercised");
  // End to end with the owner's goal: X555 with 18 of 20 Refined Diamond in storage.
  PlannerTest.check(c.item("TITANIUM_DRILL_3").name.contains("X555"),"fixture is the DR-X555");
  Book.Goal drill=new Book.Goal("TITANIUM_DRILL_3");
  PlannerTest.check(drill.gemDisplay.equals("Auto")&&drill.materialDisplay.equals("Auto"),"new goals need no display choice");
  RecipeProgress engine=new RecipeProgress(c);
  // The owner's situation: an X455 in hand and 18 Refined Diamond. The recipe asks for 20, but each of
  // the 10 Mithril Plates needs a Golden Plate, and each Golden Plate needs one more: 30 in total.
  Map<String,Long> owned=Map.of("TITANIUM_DRILL_2",1L,"REFINED_DIAMOND",18L);
  var rows=engine.displayed(engine.evaluate(drill,owned,Map.of(),Map.of()),drill);
  var refined=rows.stream().filter(n->n.id.equals("REFINED_DIAMOND")).findFirst().orElseThrow().row();
  same(GrindUnits.amount(refined.equivalent())+" / "+refined.total(),"18 / 30","Refined Diamond inside Golden Plates is counted");
  same(MaterialProgress.describe(c,refined,drill.choices),"Grind: 24x Ench. Diamond Block","and worded in blocks");
  Map<String,Long> totals=new TreeMap<>();for(var n:rows)totals.put(n.id,n.total);
  same(totals.get("ENCHANTED_IRON_BLOCK"),12L,"2 direct + 1 per Mithril Plate");
  same(totals.get("REFINED_TITANIUM"),26L,"16 direct + 1 per Mithril Plate");
  same(totals.get("REFINED_MITHRIL"),50L,"5 per Mithril Plate");
  same(totals.get("ENCHANTED_GOLD_BLOCK"),20L,"2 per Golden Plate");
  same(totals.get("GLACITE_JEWEL"),50L,"5 per Golden Plate");
  same(totals.get("PLASMA"),20L,"direct only");
  PlannerTest.check(!totals.containsKey("MITHRIL_PLATE")&&!totals.containsKey("GOLDEN_PLATE"),"multi-ingredient parts are opened up, not listed as something to grind");
  // Plates already made cover their share again.
  var withPlates=engine.displayed(engine.evaluate(drill,Map.of("TITANIUM_DRILL_2",1L,"REFINED_DIAMOND",18L,"MITHRIL_PLATE",4L,"GOLDEN_PLATE",1L),Map.of(),Map.of()),drill);
  same(withPlates.stream().filter(n->n.id.equals("REFINED_DIAMOND")).findFirst().orElseThrow().total,25L,"4 Mithril Plates and 1 loose Golden Plate remove 5 Refined Diamond");
  // Without the X455 its own recipe is part of the job too.
  var fromScratch=engine.displayed(engine.evaluate(drill,Map.of("REFINED_DIAMOND",18L),Map.of(),Map.of()),drill);
  PlannerTest.check(fromScratch.stream().filter(n->n.id.equals("REFINED_DIAMOND")).findFirst().orElseThrow().total>30,"a missing X455 adds its materials");
  rows=engine.displayed(engine.evaluate(drill,Map.of("TITANIUM_DRILL_2",1L,"REFINED_DIAMOND",18L,"ENCHANTED_DIAMOND_BLOCK",1L,"ENCHANTED_DIAMOND",40L),Map.of(),Map.of()),drill);
  refined=rows.stream().filter(n->n.id.equals("REFINED_DIAMOND")).findFirst().orElseThrow().row();
  same(MaterialProgress.describe(c,refined,drill.choices),"Grind: 22x Ench. Diamond Block + 120x Ench. Diamond","blocks and enchanted already owned are subtracted");
  // Forge wording: what is in the Forge is named, never "Need 0 | 2 in Forge".
  same(MaterialProgress.describe(c,new MaterialProgress.Row("REFINED_DIAMOND",18,20,0,2,false,18,"",2,2),drill.choices),"In Forge: 2x Refined Diamond","everything left is in the Forge");
  same(MaterialProgress.describe(c,new MaterialProgress.Row("REFINED_DIAMOND",18,30,0,2,false,18,"",2,2),drill.choices),"Grind: 20x Ench. Diamond Block | In Forge: 2x Refined Diamond","some to grind, some in the Forge");
  same(MaterialProgress.describe(c,new MaterialProgress.Row("REFINED_DIAMOND",20,20,0,0,false,20,""),drill.choices),"Done","finished");
  same(MaterialProgress.describe(c,new MaterialProgress.Row("PLASMA",0,20,0,0,false,0,""),drill.choices),"Need 20","no smaller unit");
  PlannerTest.check(new MaterialProgress.Row("REFINED_DIAMOND",18,20,0,2,false,18,"",2,2).waiting()&&!new MaterialProgress.Row("REFINED_DIAMOND",18,30,0,2,false,18,"",2,2).waiting(),"waiting means nothing left to collect");
  StringBuilder view=new StringBuilder();for(var n:engine.displayed(engine.evaluate(drill,owned,Map.of(),Map.of()),drill)){var r=n.row();view.append("\n   ").append(c.item(r.id()).name).append("  ").append(GrindUnits.amount(r.equivalent())).append(" / ").append(r.total()).append("  -> ").append(MaterialProgress.describe(c,r,drill.choices));}
  System.out.println("X555 rows:"+view);
  same(GrindUnits.amount(18),"18","whole amounts have no decimals");
  same(GrindUnits.amount(18.46),"18.4","partial amounts show one decimal, rounded down");
  same(GrindUnits.amount(2500),"2,500","thousands separator");
  System.out.println("PASS: grind units across "+chains+" compression chains");
 }
}
