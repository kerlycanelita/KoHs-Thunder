package com.zymekoh.mixin.client;

import com.zymekoh.kohsnettps.net.TaskSmoother;
import com.zymekoh.kohsnettps.state.KoHsNetTPSState;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ScoreboardMixin {

    @Inject(method = "handleSetScore", at = @At("HEAD"), cancellable = true)
    private void kohsnettps$deferSetScore(ClientboundSetScorePacket packet, CallbackInfo ci) {
        if (!KoHsNetTPSState.getInstance().isNetEnabled()) {
            return;
        }

        String owner = packet.owner();
        String objectiveName = packet.objectiveName();
        int score = packet.score();

        ci.cancel();

        ClientPacketListener listener = (ClientPacketListener) (Object) this;
        TaskSmoother.getInstance().enqueueScoreUpdate(listener, owner, objectiveName, score);
    }
}
