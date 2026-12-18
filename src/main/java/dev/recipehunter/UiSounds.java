package dev.recipehunter;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
public final class UiSounds {
 private static void play(RecipeHunter app,SoundEvent sound,float pitch,float volume){if(app.book.uiSounds)app.mc.getSoundManager().play(SimpleSoundInstance.forUI(sound,pitch,volume));}
 public static void open(RecipeHunter app){play(app,SoundEvents.BOOK_PAGE_TURN,.8f,.65f);}
 public static void close(RecipeHunter app){play(app,SoundEvents.BOOK_PUT,.9f,.6f);}
 public static void page(RecipeHunter app){play(app,SoundEvents.BOOK_PAGE_TURN,1f,.55f);}
 public static void count(RecipeHunter app){play(app,SoundEvents.EXPERIENCE_ORB_PICKUP,1.35f,.25f);}
 public static void craft(RecipeHunter app){play(app,SoundEvents.SMITHING_TABLE_USE,1f,.35f);}
 /** A soft tick that climbs in pitch with the streak, so a good run is audible. */
 public static void gain(RecipeHunter app,int streak){play(app,SoundEvents.EXPERIENCE_ORB_PICKUP,.75f+Math.min(streak,30)/30f*.95f,.18f);}
 public static void milestone(RecipeHunter app,double percent){play(app,SoundEvents.AMETHYST_BLOCK_CHIME,percent>=75?1.5f:percent>=50?1.25f:1f,.7f);}
 public static void rowDone(RecipeHunter app){play(app,SoundEvents.PLAYER_LEVELUP,1.25f,.35f);}
 public static void badge(RecipeHunter app){play(app,SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,1.1f,.4f);}
}
