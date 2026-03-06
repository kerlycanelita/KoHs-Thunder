package com.zymekoh.kohsnettps.command;

import com.mojang.brigadier.CommandDispatcher;
import com.zymekoh.kohsnettps.net.TaskSmoother;
import com.zymekoh.kohsnettps.state.KoHsNetTPSState;
import com.zymekoh.kohsnettps.sync.ClientServerSyncCoordinator;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.network.chat.Component;

import java.util.Locale;

public final class KoHsNetTPSCommand {

    private KoHsNetTPSCommand() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register(KoHsNetTPSCommand::registerCommands);
    }

    private static void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher,
            CommandBuildContext context) {
        dispatcher.register(
                ClientCommandManager.literal("kohsnet")
                        .then(ClientCommandManager.literal("on")
                                .executes(ctx -> {
                                    KoHsNetTPSState.getInstance().setEnabled(true);
                                    ctx.getSource().sendFeedback(Component.literal("[KoHsNetTPS] Enabled"));
                                    return 1;
                                }))
                        .then(ClientCommandManager.literal("off")
                                .executes(ctx -> {
                                    KoHsNetTPSState.getInstance().setEnabled(false);
                                    ctx.getSource().sendFeedback(Component.literal("[KoHsNetTPS] Disabled"));
                                    return 1;
                                }))
                        .then(ClientCommandManager.literal("net")
                                .then(ClientCommandManager.literal("on")
                                        .executes(ctx -> {
                                            KoHsNetTPSState.getInstance().setNetEnabled(true);
                                            ctx.getSource().sendFeedback(
                                                    Component.literal("[KoHsNetTPS] Network optimizations enabled"));
                                            return 1;
                                        }))
                                .then(ClientCommandManager.literal("off")
                                        .executes(ctx -> {
                                            KoHsNetTPSState.getInstance().setNetEnabled(false);
                                            ctx.getSource().sendFeedback(
                                                    Component.literal("[KoHsNetTPS] Network optimizations disabled"));
                                            return 1;
                                        })))
                        .then(ClientCommandManager.literal("tps")
                                .then(ClientCommandManager.literal("on")
                                        .executes(ctx -> {
                                            KoHsNetTPSState.getInstance().setTpsEnabled(true);
                                            ctx.getSource().sendFeedback(
                                                    Component.literal("[KoHsNetTPS] Tick-sync optimizations enabled"));
                                            return 1;
                                        }))
                                .then(ClientCommandManager.literal("off")
                                        .executes(ctx -> {
                                            KoHsNetTPSState.getInstance().setTpsEnabled(false);
                                            ctx.getSource().sendFeedback(
                                                    Component.literal("[KoHsNetTPS] Tick-sync optimizations disabled"));
                                            return 1;
                                        })))
                        .then(ClientCommandManager.literal("status")
                                .executes(ctx -> {
                                    KoHsNetTPSState state = KoHsNetTPSState.getInstance();
                                    TaskSmoother.QueueSnapshot queue = TaskSmoother.getInstance().snapshot();
                                    ClientServerSyncCoordinator sync = ClientServerSyncCoordinator.getInstance();

                                    ctx.getSource().sendFeedback(Component.literal(String.format(Locale.ROOT,
                                            "[KoHsNetTPS] enabled=%s net=%s tps=%s mode=%s ping=%dms",
                                            onOff(state.getRawEnabled()),
                                            onOff(state.getRawNetEnabled()),
                                            onOff(state.getRawTpsEnabled()),
                                            sync.getMode(),
                                            sync.getSmoothedPingMs())));

                                    ctx.getSource().sendFeedback(Component.literal(String.format(Locale.ROOT,
                                            "[KoHsNetTPS] queue total=%d high=%d normal=%d low=%d score=%d dropped=%d",
                                            queue.totalPending(),
                                            queue.highPending(),
                                            queue.normalPending(),
                                            queue.lowPending(),
                                            queue.scoreboardPending(),
                                            queue.droppedCosmetic())));

                                    ctx.getSource().sendFeedback(Component.literal(String.format(Locale.ROOT,
                                            "[KoHsNetTPS] tick client=%.2fms server=%.2fms",
                                            sync.getSmoothedClientTickMs(),
                                            sync.getSmoothedServerTickMs())));
                                    return 1;
                                }))
                        .executes(ctx -> {
                            ctx.getSource().sendFeedback(Component.literal("[KoHsNetTPS] Usage:"));
                            ctx.getSource().sendFeedback(Component.literal("  /kohsnet on|off - Toggle mod"));
                            ctx.getSource().sendFeedback(
                                    Component.literal("  /kohsnet net on|off - Toggle network optimizations"));
                            ctx.getSource().sendFeedback(
                                    Component.literal("  /kohsnet tps on|off - Toggle tick-sync optimizations"));
                            ctx.getSource().sendFeedback(
                                    Component.literal("  /kohsnet status - Show optimizer status"));
                            return 1;
                        }));
    }

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }
}
