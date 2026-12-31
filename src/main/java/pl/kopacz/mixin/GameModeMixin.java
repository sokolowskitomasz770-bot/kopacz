package pl.kopacz.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.kopacz.Miner;

@Mixin(MultiPlayerGameMode.class)
public class GameModeMixin {
    // gra przerywa kopanie, gdy nie trzymasz LPM - blokujemy to w trakcie pracy bota
    @Inject(method = "stopDestroyBlock", at = @At("HEAD"), cancellable = true)
    private void kopacz$keep(CallbackInfo ci) {
        if (Miner.target != null) ci.cancel();
    }
}
