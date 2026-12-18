package dev.recipehunter.mixin;

import dev.recipehunter.MiningSound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client-side only: lets {@link MiningSound} swap what a block hit or break sounds like. */
@Mixin(SoundManager.class)
public abstract class SoundManagerMixin {
 @Inject(method="play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;",at=@At("HEAD"),cancellable=true)
 private void recipehunter$softMining(SoundInstance sound,CallbackInfoReturnable<SoundEngine.PlayResult> callback){
  SoundInstance softer=MiningSound.replace(sound);
  // The replacement is an amethyst sound, which MiningSound never replaces again.
  if(softer!=null)callback.setReturnValue(((SoundManager)(Object)this).play(softer));
 }
}
