package dev.recipehunter;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class Catalog {
    public static final class Ingredient { public String id; public long count; public Ingredient(String i,long n){id=i;count=n;} }
    public static final class Route { public String type; public long count=1,seconds; public List<Ingredient> inputs=new ArrayList<>(),slots=new ArrayList<>(); }
    public static final class Item { public String id,name,icon,requirement,wiki; public int color=0xffffff; public boolean raw; public List<Route> routes=new ArrayList<>(); public List<String> sources=new ArrayList<>(); }
    private static final class FileData { String date,commit; List<Item> items; }
    public final Map<String,Item> items=new LinkedHashMap<>();
    public final Map<String,List<String>> uses=new HashMap<>();
    private final Map<String,Set<String>> names=new HashMap<>();
    public String date,commit;
    public Catalog(InputStream in)throws IOException {
        if(in==null)throw new IOException("Recipe catalogue missing");
        try(var reader=new InputStreamReader(in,StandardCharsets.UTF_8)){
            FileData data=new Gson().fromJson(reader,FileData.class);date=data.date;commit=data.commit;
            for(Item i:data.items){i.name=i.name.replaceAll("[\\uE000-\\uF8FF]", "").trim();items.put(i.id,i);names.computeIfAbsent(normal(i.name),k->new HashSet<>()).add(i.id);}
        }
        // Older NEU Forge entries encode integral quantities as decimal strings.
        for(Item item:items.values())for(Route r:item.routes){
            for(Ingredient ingredient:r.inputs)normalizeIngredient(ingredient);
            for(Ingredient ingredient:r.slots)if(ingredient!=null)normalizeIngredient(ingredient);
        }
        for(Item item:items.values())for(Route r:item.routes)for(Ingredient in2:r.inputs) {
            List<String> list=uses.computeIfAbsent(in2.id,k->new ArrayList<>());if(!list.contains(item.id))list.add(item.id);
        }
    }
    private void normalizeIngredient(Ingredient ingredient){
        if(items.containsKey(ingredient.id)||ingredient.id.equals("SKYBLOCK_COIN"))return;
        int split=ingredient.id.lastIndexOf(':');if(split<1)return;
        String base=ingredient.id.substring(0,split);
        if(!items.containsKey(base)&&!base.equals("SKYBLOCK_COIN"))return;
        try{long n=new java.math.BigDecimal(ingredient.id.substring(split+1)).longValueExact();
            if(n>0){ingredient.count=Math.multiplyExact(ingredient.count,n);ingredient.id=base;}
        }catch(ArithmeticException|NumberFormatException ignored){}
    }
    public static final String SET_PREFIX="ARMOR_SET_";
    private static final List<String> PIECES=List.of("_HELMET","_CHESTPLATE","_LEGGINGS","_BOOTS");
    /**
     * Adds one virtual "full set" entry per craftable armor set, whose recipe is its four pieces.
     * A set goal then merges the materials of all pieces into one list; saving the pieces
     * one by one still tracks them separately. Sets are not SkyBlock items and have no server recipe.
     */
    public int addArmorSets(){
        List<Item> sets=new ArrayList<>();
        for(Item chest:List.copyOf(items.values())){
            if(!chest.id.endsWith("_CHESTPLATE")||chest.id.startsWith(SET_PREFIX))continue;
            String prefix=chest.id.substring(0,chest.id.length()-"_CHESTPLATE".length());
            if(prefix.isEmpty()||items.containsKey(SET_PREFIX+prefix))continue;
            boolean craftable=true;
            for(String piece:PIECES){Item part=items.get(prefix+piece);if(part==null||part.routes.isEmpty()){craftable=false;break;}}
            if(!craftable)continue;
            Item set=new Item();set.id=SET_PREFIX+prefix;
            set.name=(chest.name.endsWith(" Chestplate")?chest.name.substring(0,chest.name.length()-" Chestplate".length()):chest.name)+" Armor (Full Set)";
            set.icon=chest.icon;set.color=chest.color;set.requirement=chest.requirement==null?"":chest.requirement;set.wiki=chest.wiki==null?"":chest.wiki;
            Route route=new Route();route.type="set";route.count=1;
            for(String piece:PIECES)route.inputs.add(new Ingredient(prefix+piece,1));
            set.routes.add(route);sets.add(set);
        }
        for(Item set:sets){
            items.put(set.id,set);names.computeIfAbsent(normal(set.name),k->new HashSet<>()).add(set.id);
            for(Ingredient in:set.routes.getFirst().inputs){List<String> list=uses.computeIfAbsent(in.id,k->new ArrayList<>());if(!list.contains(set.id))list.add(set.id);}
        }
        return sets.size();
    }
    public static boolean isSet(String id){return id!=null&&id.startsWith(SET_PREFIX);}
    /** The full-set entry an armor piece belongs to, or "" when there is none. */
    public String setOf(String id){
        if(id==null||isSet(id))return "";
        for(String piece:PIECES)if(id.endsWith(piece)){String set=SET_PREFIX+id.substring(0,id.length()-piece.length());return items.containsKey(set)?set:"";}
        return "";
    }
    /** The catalogue entry whose icon represents {@code id}: a set is drawn as its chestplate. */
    public String iconId(String id){return isSet(id)?id.substring(SET_PREFIX.length())+"_CHESTPLATE":id;}
    /** Resolve metadata first; labels must have exactly one catalogue match. */
    public String resolve(String value){
        if(value==null)return "";if(items.containsKey(value))return value;
        var matches=names.get(normal(value));return matches!=null&&matches.size()==1?matches.iterator().next():"";
    }
    public Item item(String id){ Item i=items.get(id);if(i!=null)return i; i=new Item();i.id=id;i.name=id;i.icon="minecraft:paper";i.wiki="";i.requirement="";return i; }
    public static String normal(String s){return s.toLowerCase(Locale.ROOT).replaceAll("§.","").replaceAll("[^a-z0-9 ]"," ").replaceAll("\\s+"," ").trim();}
    public List<Item> search(String q){
        String n=normal(q);if(n.isBlank())return List.of();
        return items.values().stream().filter(i->!i.id.endsWith("_NPC")&&!i.id.endsWith("_BOSS"))
            .map(i->Map.entry(i,score(n,normal(i.name)))).filter(e->e.getValue()<500)
            .sorted(Comparator.<Map.Entry<Item,Integer>>comparingInt(Map.Entry::getValue).thenComparing(e->e.getKey().name))
            .limit(80).map(Map.Entry::getKey).toList();
    }
    static int score(String q,String s){
        if(q.equals(s)||s.equals(q+" pet"))return 0;
        if(s.startsWith(q+" "))return 10+s.length()-q.length();
        if(s.contains(q))return 40+s.length()-q.length();
        boolean all=Arrays.stream(q.split(" ")).allMatch(s::contains);if(all)return 70+s.length()-q.length();
        int distance=distance(q,s);return distance<=Math.max(2,q.length()/4)?200+distance:999;
    }
    static int distance(String a,String b){int[] prev=new int[b.length()+1];for(int j=0;j<prev.length;j++)prev[j]=j;for(int i=1;i<=a.length();i++){int[] next=new int[b.length()+1];next[0]=i;for(int j=1;j<next.length;j++)next[j]=Math.min(Math.min(next[j-1]+1,prev[j]+1),prev[j-1]+(a.charAt(i-1)==b.charAt(j-1)?0:1));prev=next;}return prev[b.length()];}
    public static String amount(String id,long n){return id.equals("SKYBLOCK_COIN")?String.format(Locale.US,"%,d coins",n):qty(n);}
    public static String qty(long n){return String.format(Locale.US,"%,d",n)+(n>=64?" ("+n/64+" stack"+(n/64==1?"":"s")+(n%64==0?"":" + "+n%64)+")":"");}
}
