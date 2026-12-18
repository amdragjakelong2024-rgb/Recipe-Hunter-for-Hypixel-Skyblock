package dev.recipehunter;

import java.util.*;

/**
 * Where a material is commonly collected. This is a written hint only ("Deep
 * Caverns - Diamond Reserve"): it never highlights blocks or draws anything in
 * the world, and it knows nothing the SkyBlock wiki does not say.
 */
public final class Locations {
 private Locations(){}
 /** {@code keywords}: lower-case scoreboard/tab text that means the player is already there. */
 public record Place(String name,List<String> keywords){
  public boolean here(String context){if(context==null||context.isEmpty())return false;for(String k:keywords)if(context.contains(k))return true;return false;}
 }
 private static Place place(String name,String... keywords){return new Place(name,List.of(keywords));}

 private static final Place DWARVEN=place("Dwarven Mines","dwarven mines");
 private static final Place HOLLOWS=place("Crystal Hollows","crystal hollows");
 private static final Place GLACITE=place("Glacite Tunnels (Dwarven Base Camp)","glacite tunnels","glacite mineshafts","dwarven base camp","glacite lake","fossil research");
 private static final Map<String,Place> BY_BASE=new LinkedHashMap<>();
 private static final Map<String,Place> BY_GEM=new LinkedHashMap<>();
 static{
  BY_BASE.put("COBBLESTONE",place("Your island (cobblestone generator)","your island","private island"));
  BY_BASE.put("COAL",place("Gold Mine / Deep Caverns - Gunpowder Mines","gold mine","coal mine","gunpowder mines"));
  BY_BASE.put("IRON",place("Gold Mine / Deep Caverns - Gunpowder Mines","gold mine","gunpowder mines"));
  BY_BASE.put("GOLD",place("Gold Mine / Deep Caverns - Gunpowder Mines","gold mine","gunpowder mines"));
  BY_BASE.put("LAPIS",place("Deep Caverns - Lapis Quarry","lapis quarry"));
  BY_BASE.put("REDSTONE",place("Deep Caverns - Pigmen's Den","pigmen's den","pigman's den"));
  BY_BASE.put("EMERALD",place("Deep Caverns - Slimehill","slimehill"));
  BY_BASE.put("DIAMOND",place("Deep Caverns - Diamond Reserve / Obsidian Sanctuary","diamond reserve","obsidian sanctuary"));
  BY_BASE.put("OBSIDIAN",place("Deep Caverns - Obsidian Sanctuary","obsidian sanctuary"));
  BY_BASE.put("MITHRIL",DWARVEN);BY_BASE.put("TITANIUM",DWARVEN);
  BY_BASE.put("HARD_STONE",HOLLOWS);
  BY_BASE.put("GLACITE",GLACITE);BY_BASE.put("UMBER",GLACITE);BY_BASE.put("TUNGSTEN",GLACITE);
  BY_BASE.put("QUARTZ",place("Crimson Isle","crimson isle"));
  BY_BASE.put("GLOWSTONE",place("Crimson Isle","crimson isle"));
  BY_BASE.put("NETHERRACK",place("Crimson Isle","crimson isle"));
  BY_BASE.put("ENDSTONE",place("The End","the end","dragon's nest"));
  BY_BASE.put("SAND",place("Mushroom Desert","mushroom desert"));
  BY_BASE.put("MYCEL",place("Mushroom Desert","mushroom desert"));
  BY_GEM.put("RUBY",HOLLOWS);
  BY_GEM.put("AMETHYST",place("Crystal Hollows - Jungle","jungle temple","amethyst"));
  BY_GEM.put("JADE",place("Crystal Hollows - Mithril Deposits","mithril deposits","mines of divan"));
  BY_GEM.put("AMBER",place("Crystal Hollows - Goblin Holdout","goblin holdout","goblin queen's den"));
  BY_GEM.put("SAPPHIRE",place("Crystal Hollows - Precursor Remnants","precursor remnants","lost precursor city"));
  BY_GEM.put("TOPAZ",place("Crystal Hollows - Magma Fields","magma fields","khazad-dum"));
  BY_GEM.put("JASPER",place("Crystal Hollows - Magma Fields (rare veins)","magma fields"));
  BY_GEM.put("OPAL",place("Crimson Isle","crimson isle"));
  for(String gem:List.of("AQUAMARINE","CITRINE","ONYX","PERIDOT"))BY_GEM.put(gem,GLACITE);
 }
 private static final List<String> WRAPPERS=List.of("ENCHANTED_","REFINED_");
 private static final List<String> SUFFIXES=List.of("_BLOCK","_INGOT","_ORE","_GEM","_ITEM");

 /** @return the usual place for {@code id}, or null when the mod has nothing honest to say. */
 public static Place forItem(Catalog catalog,String id,Map<String,Integer> choices){
  if(id==null)return null;
  Place direct=direct(id);if(direct!=null)return direct;
  // "Refined Diamond" is two Enchanted Diamond Blocks: follow the unit ladder to its base material.
  for(GrindUnits.Step step:GrindUnits.ladder(catalog,id,choices)){Place place=direct(step.id());if(place!=null)return place;}
  return null;
 }
 private static Place direct(String id){
  var gem=java.util.regex.Pattern.compile("^(?:ROUGH|FLAWED|FINE|FLAWLESS|PERFECT)_([A-Z]+)_GEM$").matcher(id);
  if(gem.matches())return BY_GEM.get(gem.group(1));
  String base=id;
  for(String wrapper:WRAPPERS)if(base.startsWith(wrapper))base=base.substring(wrapper.length());
  for(boolean stripped=true;stripped;){stripped=false;for(String suffix:SUFFIXES)if(base.endsWith(suffix)&&base.length()>suffix.length()){base=base.substring(0,base.length()-suffix.length());stripped=true;}}
  return BY_BASE.get(base);
 }
}
