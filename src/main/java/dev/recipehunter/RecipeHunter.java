package dev.recipehunter;

import java.nio.file.*;
import java.util.*;
import java.io.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.InteractionResult;


public final class RecipeHunter implements ClientModInitializer {
    public static RecipeHunter INSTANCE;
    public final Minecraft mc=Minecraft.getInstance();
    public final MenuTracker menus=new MenuTracker(); public final GrindEstimates estimates=new GrindEstimates();
    public final MaterialLedger ledger=new MaterialLedger();
    public final Map<String,RecipeProgress.Node> progressTrees=new HashMap<>();
    public Catalog catalog; public Planner planner;public Book book=new Book();public final Ownership ownership=new Ownership();
    public String error="",lastViewed="",account="";public Book.Goal draft;
    private Path bookPath;private boolean writable=true;private Screen nextScreen;
    private int ticks;public String context="";
    // Storage evidence survives world changes and restarts; see Session.
    private final Session session=new Session();private final Refresh refresh=new Refresh();
    private Path storagePath;private boolean storageLoaded;private long savedRevision;
    private String profile="",storageProfile="";private int skyblockTicks;private boolean sackHintShown;
    private static final java.util.regex.Pattern PROFILE=java.util.regex.Pattern.compile("^You are playing on profile: (.+?)(?: \\(Co-op\\))?$");
public final Celebration celebration=new Celebration();
    public final Map<String,Planner.Plan> hudPlans=new HashMap<>();
    public final Map<String,List<MaterialProgress.Row>> hudProgress=new HashMap<>();
    /** Goal id -> material id -> what is still to grind, worded once per refresh, never per frame. */
    public final Map<String,Map<String,String>> hudGrind=new HashMap<>();
    public String grind(Book.Goal goal,String id,double remaining){return GrindUnits.text(catalog,id,remaining,goal.choices);}
    public RecipeProgress.Node tree(Book.Goal goal){
        RecipeProgress.Node cached=progressTrees.get(goal.id);if(cached!=null&&book.find(goal.id)==goal)return cached;
        return new RecipeProgress(catalog).evaluate(goal,stock(goal),CraftDiary.mergeReservations(book.diary,menus.forge),CraftDiary.pending(menus.forge));
    }
    public List<MaterialProgress.Row> progress(Book.Goal goal){return new RecipeProgress(catalog).displayed(tree(goal),goal).stream().map(RecipeProgress.Node::row).toList();}
    @Override public void onInitializeClient(){
        INSTANCE=this; InventoryOverlay.register(this);
        try{RetiredSettings.remove(FabricLoader.getInstance().getConfigDir().resolve("recipehunter-private"));}catch(IOException e){System.err.println("[Recipe Hunter] Could not remove retired private settings.");}
        try{catalog=new Catalog(getClass().getResourceAsStream("/assets/recipehunter/catalog.json"));planner=new Planner(catalog);}catch(Exception e){error=e.getMessage();}
        ClientCommandRegistrationCallback.EVENT.register((dispatcher,access)->{dispatcher.register(literal("rh")
            .executes(ctx->{openHome();return 1;})
            .then(argument("query",StringArgumentType.greedyString()).executes(ctx->{command(StringArgumentType.getString(ctx,"query"));return 1;})));
        });
        UseBlockCallback.EVENT.register((player,world,hand,hit)->{if(world.isClientSide()&&onHypixel())ownership.clicked(mc,hit.getBlockPos(),context);return InteractionResult.PASS;});
        ClientTickEvents.END_CLIENT_TICK.register(client->tick());
        UiSmoke.register(this);
        ClientPlayConnectionEvents.JOIN.register((handler,sender,client)->joined(handler.getConnection()));
        // Hypixel world changes can look like a disconnect: keep the evidence, just save it.
        ClientPlayConnectionEvents.DISCONNECT.register((handler,client)->{saveStorage();progressTrees.clear();hudProgress.clear();hudPlans.clear();refresh.invalidate();celebration.reset();});
        ClientReceiveMessageEvents.GAME.register((message,overlay)->{
            if(catalog!=null&&onHypixel()){
                celebration.message(this,message.getString());
                menus.serverBalance(message.getString(),catalog);
                menus.sackMessage(message.getString(),SackChatTracker.changes(message,catalog));
            }
            // Only Hypixel's own line names the profile; ordinary chat mentioning "profile" must not wipe counts.
            if(!overlay&&onHypixel()){var m=PROFILE.matcher(message.getString().replaceAll("§.","").strip());if(m.matches())playingOn(m.group(1).strip());}
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("recipehunter","goals"),(g,dt)->hud(g));
    }
    void ensureAccount(){
        String id=mc.getUser().getProfileId().toString();if(id.equals(account))return;account=id;
        bookPath=FabricLoader.getInstance().getConfigDir().resolve("recipehunter").resolve(id+".json");
        try{book=Book.read(bookPath);writable=true;for(Book.Goal g:book.goals){g.owned.clear();g.materialDisplay="Compact";g.gemDisplay="Auto";}}catch(IOException e){book=new Book();writable=false;say("Book could not be loaded; original file preserved. "+e.getMessage());}
        storagePath=bookPath.resolveSibling(id+"-storage.json");
        MenuTracker.Saved saved=MenuTracker.read(storagePath);
        storageProfile=menus.restore(saved,id)&&saved.profile!=null?saved.profile:"";
        if(!profile.isEmpty()&&!storageProfile.isEmpty()&&!profile.equals(storageProfile)){menus.clear();storageProfile="";}
        storageLoaded=true;savedRevision=menus.revision;refresh.invalidate();
    }
    /** A join on a new network link is a new session; a Hypixel world change keeps everything observed. */
    void joined(Object link){
        progressTrees.clear();hudProgress.clear();refresh.invalidate();celebration.reset();
        if(!session.begin(link))return;
        saveStorage();storageLoaded=false;
        ownership.clear();menus.clear();ledger.clear();estimates.reset();draft=null;account="";profile="";storageProfile="";skyblockTicks=0;sackHintShown=false;
    }
    /** Hypixel announced the active SkyBlock profile; another profile owns different storage. */
    void playingOn(String name){
        if(name.isEmpty()||name.equals(profile))return;
        boolean other=!profile.isEmpty()||(!storageProfile.isEmpty()&&!storageProfile.equals(name));
        profile=name;storageProfile=name;
        if(!other)return;
        ownership.clear();menus.clear();ledger.clear();progressTrees.clear();hudProgress.clear();hudPlans.clear();refresh.invalidate();estimates.reset();celebration.reset();
        for(Book.Goal g:book.goals)g.owned.clear();for(var e:book.diary)e.active=false;persist();saveStorage();
    }
    void saveStorage(){
        if(!storageLoaded||storagePath==null||account.isEmpty()||menus.revision==savedRevision)return;
        try{var out=menus.export(account);out.profile=profile.isEmpty()?storageProfile:profile;menus.write(storagePath,out);savedRevision=menus.revision;}
        catch(IOException|RuntimeException e){System.err.println("[Recipe Hunter] Could not save storage observations: "+e.getMessage());}
    }
    private void sackHint(){
        if(menus.sackParsedCount>0){if(!book.sackNoticeSeen){book.sackNoticeSeen=true;persist();}return;}
        if(book.sackNoticeSeen||sackHintShown||!context.contains("skyblock")||book.goals.stream().noneMatch(g->g.visible&&!g.finished))return;
        if(++skyblockTicks<20*60)return;
        sackHintShown=true;
        say("Heads-up: items that go straight into your Sacks are invisible to mods unless Hypixel reports them.");
        say("Turn this on once: SkyBlock Menu > Settings > Personal > Chat Feedback > Sack Notifications. After that the counter updates by itself - no need to open your Sacks.");
    }
    public boolean persist(){progressTrees.clear();hudProgress.clear();ensureAccount();if(!writable){say("Cannot save: fix or back up the unreadable book file first.");return false;}try{book.write(bookPath);return true;}catch(IOException e){say("Save failed: "+e.getMessage());return false;}}
    public void say(String s){if(mc.player!=null)mc.player.sendSystemMessage(Component.literal("[Recipe Hunter] "+s));}
    public void open(Screen s){nextScreen=s;}
    public void openHome(){ensureAccount();if(catalog==null){say(error);return;}if(mc.gui.screen() instanceof RecipeBookScreen||mc.gui.screen() instanceof ToolsScreen||mc.gui.screen() instanceof HunterScreen)openHomeContent();else if(book.animations)open(new BookOpening(this));else openHomeContent();}
    public void closeBook(){if(book.animations)open(new BookOpening(this,true));else mc.gui.setScreen(null);}
    public void openHomeContent(){open(new RecipeBookScreen(this,true,"",""));}
    public void removeGoal(Book.Goal g){book.goals.remove(g);if(draft==g)draft=null;hudPlans.remove(g.id);book.last=book.goals.isEmpty()?"":book.goals.getFirst().id;persist();}
    public void gameRecipe(String id){if(!onHypixel()||mc.getConnection()==null){say("Join Hypixel SkyBlock to open server recipes.");return;}if(!id.matches("[A-Z0-9_;:-]+"))return;mc.gui.setScreen(null);mc.getConnection().sendCommand("viewrecipe "+id);}
    public void openBook(){ensureAccount();if(catalog==null){say(error);return;}open(new RecipeBookScreen(this,false,"",""));}
    public void command(String query){
        ensureAccount();if(catalog==null){say(error);return;}String q=query.trim();
        if(q.startsWith("open ")){String id=q.substring(5).trim();if(catalog.items.containsKey(id))select(id,false);else say("Unknown SkyBlock recipe.");return;}
        if(q.toLowerCase(Locale.ROOT).startsWith("status ")){String id=catalog.resolve(q.substring(7));if(id.isEmpty()){say("Unknown or ambiguous SkyBlock item. Use its exact ID.");return;}say(id);for(String line:ledger.diagnostics(id))say(line);say("Observed physical total: "+physicalStock().getOrDefault(id,0L)+". Unseen storage is Unknown. Recipe coverage is not ownership.");say("Forge reserved: "+CraftDiary.pending(menus.forge).getOrDefault(id,0L)+" | session-acquired total: Unknown (transfers are not acquisitions)");return;}
        switch(q.toLowerCase(Locale.ROOT)){
            case ""->openHome();
            case "book"->openBook();
            case "help"->{for(String line:List.of("/rh - all recipes","/rh book - saved recipes","/rh <name> - search recipes","/rh current - active recipe (click to open)","/rh diary - Craft Diary","/rh calc - calculator","/rh gui - move/resize HUD and change pages","/rh settings - appearance settings","/rh save - save last selected recipe","/rh hide | /rh show - toggle last goal","/rh bigger | /rh smaller - book size","/rh sackstatus - Sack diagnostics","/rh resync - discard stale storage observations","/rh status <ITEM_ID> - observed item sources"))say(line);}
            case "current"->{Book.Goal active=book.active();if(active==null){say("No active recipe. Save and show a goal first.");return;}mc.player.sendSystemMessage(Component.literal("[Recipe Hunter] "+catalog.item(active.id).name+" x"+active.count+"  ").append(Component.literal("[Open recipe]").withStyle(style->style.withColor(0x88cc55).withUnderlined(true).withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/rh open "+active.id)))));}

            case "diary"->open(new ToolsScreen(this,"Craft Diary"));
            case "calc"->open(new ToolsScreen(this,"Calculator"));
            case "gui"->open(new HudEditor(this));
            case "settings"->open(new HunterScreen(this,HunterScreen.Mode.SETTINGS,""));
            case "resync"->{menus.clear();ownership.clear();ledger.clear();progressTrees.clear();hudProgress.clear();refresh.invalidate();saveStorage();say("Storage observations cleared. Inventory updates automatically. Open each Sack and Ender Chest page once to synchronise their totals; enable Sack Notifications for later live updates.");}
            case "status"->{say("Use /rh status <SkyBlock item ID> for source counts and update times. Inventory is live; unseen storage is Unknown.");}
            case "sackstatus"->{say(menus.sackStatus()+" | notifications: "+menus.sackNoticeCount+" | parsed: "+menus.sackParsedCount+" | no details: "+menus.sackUnparsedCount+". Enable Hypixel SkyBlock Settings > Personal > Chat Feedback > Sack Notifications.");}
            case "bigger"->resizeGui(0.1);
            case "smaller"->resizeGui(-0.1);
            case "save"->{if(lastViewed.isEmpty())say("First search for a recipe using /rh <name>.");else save(goal(lastViewed));}
            case "hide","show"->{Book.Goal g=book.find(book.last);if(g==null)say("No saved goal yet.");else{g.visible=q.equalsIgnoreCase("show");persist();say((g.visible?"Shown: ":"Hidden: ")+catalog.item(g.id).name);}}
            default->{List<Catalog.Item> hits=catalog.search(q);if(hits.isEmpty()){say("No matching item: "+q);return;}
                if(Catalog.score(Catalog.normal(q),Catalog.normal(hits.getFirst().name))==0)select(hits.getFirst().id,true);
                else open(new RecipeBookScreen(this,true,q,""));}
        }
    }
    public Book.Goal goal(String id){Book.Goal g=book.find(id);if(g!=null)return g;if(draft==null||!draft.id.equals(id)){draft=new Book.Goal(id);draft.freshCraft=true;draft.targetBaseline=physicalStock().getOrDefault(id,0L);}return draft;}
    public void select(String id,boolean verifyPet){
        lastViewed=id;goal(id);
        if(verifyPet&&catalog.item(id).name.endsWith(" Pet")&&!ownership.petsVisited)say("Open /pet yourself and visit every page to verify your pets. Then reopen /rh book or this recipe.");
        open(new RecipeBookScreen(this,true,"",id));
    }
    public void resizeGui(double amount){ensureAccount();book.guiScale=Math.clamp(book.guiScale+amount,0.65,1.6);persist();open(new HunterScreen(this,HunterScreen.Mode.SETTINGS,""));}
    public void toggleCheck(Book.Goal goal,String id){if(!goal.checked.remove(id))goal.checked.add(id);persist();hudPlans.clear();}
    public boolean onHypixel(){var server=mc.getCurrentServer();if(server==null)return false;String host=server.ip.toLowerCase(Locale.ROOT).split(":")[0];return host.equals("hypixel.net")||host.endsWith(".hypixel.net");}
    public void scanPets(String returnId){ownership.clearPets();say("Type /pet, visit ALL pages, then return to /rh. Loaded pages will be counted automatically.");mc.gui.setScreen(null);}
    public Map<String,Long> physicalStock(){Map<String,Long> out=onHypixel()?ownership.stock(mc,catalog):new HashMap<>();if(onHypixel())menus.stock().forEach((id,n)->out.merge(id,n,Long::sum));return out;}
    public Map<String,Long> stock(Book.Goal g){Map<String,Long> stock=onHypixel()?ownership.stock(mc,catalog):new HashMap<>();if(onHypixel())menus.stock().forEach((id,n)->stock.merge(id,n,Math::addExact));return stock;}
    public Planner.Plan plan(Book.Goal g){try{return planner.goal(g,stock(g),CraftDiary.mergeReservations(book.diary,menus.forge));}catch(RuntimeException e){Planner.Plan p=new Planner.Plan();p.warnings.add("Cannot calculate this route: "+e.getMessage());return p;}}
    public void save(Book.Goal g){ensureAccount();if(!writable){say("Book file is unreadable; saving is disabled to protect it.");return;}if(g.finished){book.restart(g,physicalStock());}else if(book.find(g.id)==null){g.targetBaseline=physicalStock().getOrDefault(g.id,0L);book.goals.add(g);}book.last=g.id;book.history.add(g.id);g.visible=true;if(persist())say("Saved: "+catalog.item(g.id).name);}
    public void restartGoal(Book.Goal g){book.restart(g,physicalStock());persist();say("Restarted: "+catalog.item(g.id).name);}
    public void finishGoal(Book.Goal g){book.finish(g);persist();}
    public void completed(String id,long count){
        Book.Goal g=book.find(id);if(g==null||g.finished)return;UiSounds.craft(this);book.completed.add(id);g.crafted=Math.min(g.count,g.crafted+count);
        if(g.crafted>=g.count){book.completed.add(id);book.finish(g);hudPlans.remove(id);say("Completed: "+catalog.item(id).name+". You can start this recipe again.");}persist();
    }
    void tick(){
        if(catalog==null||mc.player==null)return;ensureAccount();ticks++;
        if(onHypixel()){
            if(ticks%10==0)context=WorldContext.text(mc);
            if(ticks%5==0)menus.tabForge(this);
            ownership.scanPets(mc);ownership.scanChest(mc,context,catalog);menus.tick(this);estimates.tick(this);celebration.tick(this);
            sackHint();if(ticks%600==0)saveStorage();
        }
        if(nextScreen!=null){Screen s=nextScreen;nextScreen=null;mc.gui.setScreen(s);}
        if(ticks%5==0){
            long now=System.currentTimeMillis();
            ledger.snapshot("Inventory",ownership.inventory(mc,catalog),now,MaterialLedger.Quality.LIVE);
            ledger.snapshot("Ender Chest",menus.ender.totals(),menus.observedAt,MaterialLedger.Quality.LAST_SYNCED);
            ledger.snapshot("Island chests",ownership.storage.totals(),now,MaterialLedger.Quality.LAST_SYNCED);
            ledger.snapshot("Sacks",Map.of(),now,MaterialLedger.Quality.UNKNOWN);
            for(var e:menus.sacks.entrySet())ledger.put("Sacks",e.getKey(),new MaterialLedger.Balance(e.getValue(),Math.max(menus.lastSackMessageAt,menus.sackSnapshots.getOrDefault(e.getKey(),0L)),menus.uncertainSacks.contains(e.getKey())?MaterialLedger.Quality.UNKNOWN:menus.sackSnapshots.containsKey(e.getKey())?MaterialLedger.Quality.LAST_SYNCED:MaterialLedger.Quality.SESSION_ONLY));
            Map<String,Long> pool=new HashMap<>(onHypixel()?ownership.stock(mc,catalog):Map.of());if(onHypixel())menus.stock().forEach((id,n)->pool.merge(id,n,Long::sum));
            for(var goal:book.goals)if(goal.freshCraft&&goal.targetBaseline<0){goal.targetBaseline=pool.getOrDefault(goal.id,0L);refresh.invalidate();}
            // Recipe trees are rebuilt only when something actually changed: this was the main frame-time cost.
            // While one of the mod's own screens is open the player is editing goals, so always stay current there.
            boolean editing=mc.gui.screen() instanceof RecipeBookScreen||mc.gui.screen() instanceof HunterScreen||mc.gui.screen() instanceof ToolsScreen||mc.gui.screen() instanceof HudEditor;
            if(editing||refresh.needed(pool,menus.revision,hudProgress.size(),book.goals.size(),ticks)){
                hudPlans.clear();hudProgress.clear();progressTrees.clear();
                try{
                    var fresh=LiveProgress.refresh(catalog,book,pool,menus.forge);
                    progressTrees.putAll(fresh.trees());hudProgress.putAll(fresh.rows());
                    for(Book.Goal goal:book.goals)hudPlans.put(goal.id,plan(goal));
                    hudGrind.clear();
                    for(Book.Goal goal:book.goals){Map<String,String> lines=new HashMap<>();for(var row:fresh.rows().getOrDefault(goal.id,List.of()))if(!row.done())lines.put(row.id(),grind(goal,row.id(),row.remaining()));hudGrind.put(goal.id,lines);}
                }catch(RuntimeException e){error="Progress unavailable: "+e.getMessage();}
                refresh.done(pool,menus.revision,ticks);
            }

        }
    }
    void hud(GuiGraphicsExtractor g){
        if(catalog==null||mc.player==null||mc.gui.hud.isHidden()||!onHypixel())return;
        if(mc.gui.screen()==null){
            HudPanels.render(this,g,-1,-1,0);

        }
        celebration.render(this,g);
    }
    String trim(String s,int width){return mc.font.plainSubstrByWidth(s,Math.max(8,width));}
}
