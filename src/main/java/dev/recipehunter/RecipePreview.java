package dev.recipehunter;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import java.util.*;

/**
 * How one item is made: the crafting grid (or ingredient list for Forge and
 * other recipes), the result, and the totals for the goal quantity.
 * Shown next to the cursor on hover, or pinned in the middle after a click.
 */
public final class RecipePreview {
    private RecipePreview(){}
    private static int width(GuiGraphicsExtractor g){return Math.min(390,g.guiWidth());}
    private static int height(RecipeHunter app,GuiGraphicsExtractor g,String id){
        Catalog.Item item=app.catalog.item(id);
        return Math.min(g.guiHeight(),Math.max(132,42+item.routes.stream().mapToInt(r->r.inputs.size()).max().orElse(0)*12));
    }
    /** Hover preview beside the cursor, kept on screen. */
    public static void render(RecipeHunter app,GuiGraphicsExtractor g,String id,Book.Goal goal,int mx,int my){
        int w=width(g),h=height(app,g,id);
        draw(app,g,id,goal,Math.clamp(mx+12,0,Math.max(0,g.guiWidth()-w)),Math.clamp(my+12,0,Math.max(0,g.guiHeight()-h)),w,h);
    }
    /** Pinned preview: dimmed backdrop, centred, popping in. {@code ageNanos} is time since the click. */
    public static void pinned(RecipeHunter app,GuiGraphicsExtractor g,String id,Book.Goal goal,long ageNanos){
        float t=Math.clamp(ageNanos/220_000_000f,0f,1f),pop=.82f+.18f*HudFx.easeBack(t);
        int w=width(g),h=height(app,g,id);
        float fit=Math.min((g.guiWidth()-16f)/w,(g.guiHeight()-40f)/h),scale=Math.max(.5f,Math.min(1.6f,fit))*pop;
        g.fill(0,0,g.guiWidth(),g.guiHeight(),HudFx.alpha(0xff000000,.5f*HudFx.easeOut(t)));
        g.pose().pushMatrix();g.pose().translate(g.guiWidth()/2f,g.guiHeight()/2f-8);g.pose().scale(scale,scale);
        draw(app,g,id,goal,-w/2,-h/2,w,h);
        String hint=Catalog.isSet(id)?"Click anywhere to close":"Click anywhere to close  |  Right-click: open in SkyBlock";
        g.text(app.mc.font,hint,-app.mc.font.width(hint)/2,h/2+5,0xffe8e0d0,true);
        g.pose().popMatrix();
    }
    private static void draw(RecipeHunter app,GuiGraphicsExtractor g,String id,Book.Goal goal,int x,int y,int w,int h){
        Catalog.Item item=app.catalog.item(id);
        g.fill(x,y,x+w,y+h,0xffeadbb5);g.outline(x,y,w,h,0xff68472c);
        g.text(app.mc.font,app.trim(item.name,w-12),x+6,y+6,Theme.ink(item.color),true);
        if(item.routes.isEmpty()){
            g.item(Icons.stack(app,id),x+7,y+25);
            g.text(app.mc.font,"No crafting recipe",x+30,y+28,Theme.INK,false);
            Locations.Place place=Locations.forItem(app.catalog,id,goal==null?Map.of():goal.choices);
            g.text(app.mc.font,app.trim(place==null?"Collected or bought directly.":"Collected at: "+place.name(),w-12),x+6,y+51,Theme.MUTED,false);
            return;
        }
        int choice=goal==null?0:goal.choices.getOrDefault(id,0);
        Catalog.Route route=item.routes.get(Math.floorMod(choice,item.routes.size()));
        boolean grid=route.slots!=null&&route.slots.size()==9;
        List<Catalog.Ingredient> slots=grid?route.slots:route.inputs;
        String kind=grid?"Crafting table":"set".equals(route.type)?"Full set: craft each piece":"forge".equals(route.type)?"The Forge":route.type;
        g.text(app.mc.font,app.trim(kind,w-12),x+6,y+20,Theme.MUTED,false);
        for(int i=0;i<Math.min(slots.size(),9);i++){
            int sx=x+7+(i%3)*24,sy=y+34+(i/3)*24;g.fill(sx-1,sy-1,sx+22,sy+22,0xffc5b58e);
            Catalog.Ingredient in=slots.get(i);if(in==null||in.id==null||in.id.isBlank()||in.count<1)continue;
            g.item(Icons.stack(app,in.id),sx+2,sy+1);
            if(in.count>1)g.text(app.mc.font,Long.toString(in.count),sx+2,sy+14,0xffffffff,true);
        }
        g.text(app.mc.font,">",x+87,y+61,Theme.INK,true);g.item(Icons.stack(app,id),x+106,y+57);
        g.text(app.mc.font,"x"+route.count,x+129,y+61,0xffffffff,true);
        long target=goal!=null&&id.equals(goal.id)?goal.count:route.count;long runs=(target-1)/route.count+1;
        g.text(app.mc.font,"For x"+target+":",x+156,y+20,Theme.MUTED,false);
        g.text(app.mc.font,"Target: x"+target,x+6,y+h-14,Theme.INK,false);
        for(int i=0;i<route.inputs.size();i++){var in=route.inputs.get(i);g.text(app.mc.font,app.trim(String.format(Locale.US,"%,dx %s",in.count*runs,app.catalog.item(in.id).name),w-160),x+156,y+34+i*12,Theme.INK,false);}
    }
}
