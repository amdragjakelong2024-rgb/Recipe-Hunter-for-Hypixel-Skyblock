package dev.recipehunter;

import java.util.*;

/**
 * Turns "still need 2 Refined Diamond" into what the player actually grinds:
 * "4x Ench. Diamond Block". The amount is expressed in the unit directly below
 * the required item, with any remainder in the next smaller unit, so nobody has
 * to convert 2,503 Enchanted Diamonds into blocks in their head.
 *
 * Only recorded one-ingredient recipes are followed. For gemstones the single
 * gemstone ingredient is followed and the other costs keep their own rows.
 */
public final class GrindUnits {
 private GrindUnits(){}
 /** One compression step: {@code perParent} of {@code id} make one of the item above. */
 public record Step(String id,long perParent){}
 public record Part(String id,long count){}
 private static final int STACK=64;

 public static List<Step> ladder(Catalog catalog,String id,Map<String,Integer> choices){
  List<Step> steps=new ArrayList<>();Set<String> seen=new HashSet<>();String current=id;seen.add(current);
  while(steps.size()<8){
   Catalog.Item item=catalog.items.get(current);
   if(item==null||item.raw||item.routes==null||item.routes.isEmpty())break;
   Catalog.Route route=item.routes.get(Math.floorMod(choices==null?0:choices.getOrDefault(current,0),item.routes.size()));
   if(route.count!=1||route.inputs==null)break;
   Catalog.Ingredient next=single(current,route.inputs);
   if(next==null||next.count<=0||next.id==null||!seen.add(next.id))break;
   steps.add(new Step(next.id,next.count));current=next.id;
  }
  return steps;
 }
 static boolean rawOnly(Catalog catalog,List<Step> steps){if(steps.size()!=1)return false;Catalog.Item item=catalog.items.get(steps.getFirst().id());return item==null||item.raw||item.routes==null||item.routes.isEmpty();}
 private static Catalog.Ingredient single(String id,List<Catalog.Ingredient> inputs){
  if(inputs.size()==1)return inputs.getFirst();
  if(!id.endsWith("_GEM"))return null;
  List<Catalog.Ingredient> gems=inputs.stream().filter(in->in.id!=null&&in.id.endsWith("_GEM")).toList();
  return gems.size()==1?gems.getFirst():null;
 }

 /**
  * @param remaining how many of {@code id} are still missing; may be fractional
  *        when smaller units already in storage cover part of one.
  * @return at most two parts, largest unit first; empty when nothing is missing
  *         or the item has no smaller unit.
  */
 public static List<Part> parts(Catalog catalog,String id,double remaining,Map<String,Integer> choices){
  if(!(remaining>0)||!Double.isFinite(remaining))return List.of();
  List<Step> steps=ladder(catalog,id,choices);if(steps.isEmpty())return List.of();
  // The lowest crafted tier (Enchanted Diamond) is already the unit to grind: a raw count would only confuse.
  if(rawOnly(catalog,steps))return List.of();
  // perTop[i]: how many of level i make one required item. Stop before overflow.
  long[] perTop=new long[steps.size()];long product=1;int levels=0;
  for(Step step:steps){
   try{product=Math.multiplyExact(product,step.perParent());}catch(ArithmeticException e){break;}
   if(remaining*product>=4e18)break;
   perTop[levels++]=product;
  }
  if(levels==0)return List.of();
  long smallest=perTop[levels-1],base=(long)Math.ceil(remaining*smallest-1e-6);
  if(base<=0)return List.of();
  for(int i=0;i<levels;i++){
   long unit=smallest/perTop[i],count=base/unit;
   if(count==0)continue;
   long rest=base%unit;
   if(rest==0||i+1>=levels)return List.of(new Part(steps.get(i).id(),rest==0?count:count+1));
   long smaller=smallest/perTop[i+1],extra=(rest+smaller-1)/smaller;
   if(extra>=unit/smaller)return List.of(new Part(steps.get(i).id(),count+1));
   return List.of(new Part(steps.get(i).id(),count),new Part(steps.get(i+1).id(),extra));
  }
  return List.of();
 }

 public static String text(Catalog catalog,List<Part> parts){
  StringJoiner out=new StringJoiner(" + ");
  for(int i=0;i<parts.size();i++){
   Part part=parts.get(i);String line=String.format(Locale.US,"%,dx %s",part.count(),shortName(catalog.item(part.id()).name));
   if(i==0&&part.count()>=STACK)line+=String.format(Locale.US," (%s stacks)",stacks(part.count()));
   out.add(line);
  }
  return out.toString();
 }
 public static String text(Catalog catalog,String id,double remaining,Map<String,Integer> choices){return text(catalog,parts(catalog,id,remaining,choices));}

 static String stacks(long count){
  double n=count/(double)STACK;
  return n==Math.rint(n)?String.format(Locale.US,"%,.0f",n):String.format(Locale.US,"%,.1f",n);
 }
 static String shortName(String name){
  String s=name.startsWith("Enchanted ")?"Ench. "+name.substring(10):name;
  return s.endsWith(" Gemstone")?s.substring(0,s.length()-9):s;
 }
 /** "18" for whole amounts, "18.4" when smaller units cover part of the next one. */
 public static String amount(double n){
  double shown=Math.floor(n*10+1e-6)/10;
  return shown==Math.rint(shown)?String.format(Locale.US,"%,.0f",shown):String.format(Locale.US,"%,.1f",shown);
 }
}
