package dev.recipehunter;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * Swaps the block hit/break sound for a soft amethyst chime while the player is
 * mining toward a tracked goal. This is purely what the player hears, the same
 * kind of change a resource pack makes: nothing is sent to the server and no
 * game behaviour changes. It can be switched off with /rh miningsound.
 */
public final class MiningSound {
 private MiningSound(){}
 /** Set by the mod tick: a goal is tracked, the player is on SkyBlock and holds a mining tool. */
 public static volatile boolean active;
 private static final RandomSource RANDOM=RandomSource.create();
 private static final double REACH_SQUARED=8*8;

 /** @return the sound to play instead, or null to leave {@code sound} alone. */
 public static SoundInstance replace(SoundInstance sound){
  if(!active||sound==null||sound.getSource()!=SoundSource.BLOCKS)return null;
  var id=sound.getIdentifier();
  if(id==null||!"minecraft".equals(id.getNamespace()))return null;
  String path=id.getPath();
  if(!path.startsWith("block.")||path.startsWith("block.amethyst"))return null;
  boolean broke=path.endsWith(".break"),hit=path.endsWith(".hit");
  if(!broke&&!hit)return null;
  var player=net.minecraft.client.Minecraft.getInstance().player;
  if(player==null||player.distanceToSqr(sound.getX(),sound.getY(),sound.getZ())>REACH_SQUARED)return null;
  return broke
   ?new SimpleSoundInstance(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,.55f,.85f+RANDOM.nextFloat()*.5f,RANDOM,sound.getX(),sound.getY(),sound.getZ())
   :new SimpleSoundInstance(SoundEvents.AMETHYST_BLOCK_HIT,SoundSource.BLOCKS,.22f,.9f+RANDOM.nextFloat()*.3f,RANDOM,sound.getX(),sound.getY(),sound.getZ());
 }
 /** Mining tools by vanilla item or SkyBlock id; anything else keeps its normal sounds. */
 public static boolean miningTool(String vanillaPath,String skyblockId){
  if(vanillaPath!=null&&vanillaPath.endsWith("_pickaxe"))return true;
  if(skyblockId==null)return false;
  return skyblockId.contains("DRILL")||skyblockId.contains("PICKAXE")||skyblockId.contains("GAUNTLET")||skyblockId.contains("PICKONIMBUS")||skyblockId.equals("STONK_PICKAXE")||skyblockId.contains("CHISEL");
 }
}
