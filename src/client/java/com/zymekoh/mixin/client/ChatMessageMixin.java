package com.zymekoh.mixin.client;

import com.zymekoh.kohsnettps.net.TaskSmoother;
import com.zymekoh.kohsnettps.state.KoHsNetTPSState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ChatMessageMixin {

    @Inject(method = "handleSystemChat", at = @At("HEAD"), cancellable = true)
    private void kohsnettps$deferSystemChat(ClientboundSystemChatPacket packet, CallbackInfo ci) {
        if (!KoHsNetTPSState.getInstance().isNetEnabled()) {
            return; // Let vanilla handle it
        }

        Component message = packet.content();
        boolean overlay = packet.overlay();

        ci.cancel();

        TaskSmoother.getInstance().enqueue(TaskSmoother.PriorityLane.LOW, () -> {
            if (overlay) {
                Minecraft.getInstance().gui.setOverlayMessage(message, false);
            } else {
                Minecraft.getInstance().gui.getChat().addMessage(message);
            }
        });
    }
}
