package com.zymekoh.kohsnettps.sync;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

/**
 * Computes an adaptive budget profile for deferred packet work.
 *
 * This coordinator is intentionally legit-safe:
 * - It does not alter packet contents.
 * - It does not spoof/fake timing to the server.
 * - It only decides how much cosmetic/deferred work to execute per client tick.
 */
public final class ClientServerSyncCoordinator {
    private static final ClientServerSyncCoordinator INSTANCE = new ClientServerSyncCoordinator();

    private static final long ACTION_PRIORITY_WINDOW_NANOS = 180_000_000L;
    private static final int RECOVERY_BACKLOG_THRESHOLD = 180;
    private static final int CRITICAL_BACKLOG_THRESHOLD = 320;

    private volatile long lastActionNanos = 0L;
    private volatile long lastClientTickNanos = -1L;
    private volatile long lastServerTickSampleNanos = -1L;
    private volatile long lastServerGameTime = Long.MIN_VALUE;

    private volatile double smoothedPingMs = 60.0;
    private volatile double smoothedClientTickMs = 50.0;
    private volatile double smoothedServerTickMs = 50.0;

    private volatile SyncMode mode = SyncMode.BALANCED;
    private volatile BudgetProfile currentBudgetProfile = BudgetProfile.balanced();

    private ClientServerSyncCoordinator() {
    }

    public static ClientServerSyncCoordinator getInstance() {
        return INSTANCE;
    }

    public void sampleTick(Minecraft client, boolean tpsOptimizationEnabled, int pendingTasks) {
        long now = System.nanoTime();

        updateClientTickSample(now);
        updatePingSample(client);
        updateServerTickSample(client, now);

        boolean actionPriority = detectAndMarkLocalActions(client, now) || isActionPriorityWindow(now);

        SyncMode newMode = computeMode(actionPriority, tpsOptimizationEnabled, pendingTasks);
        this.mode = newMode;
        this.currentBudgetProfile = BudgetProfile.forMode(newMode, tpsOptimizationEnabled, pendingTasks);
    }

    public SyncMode getMode() {
        return mode;
    }

    public BudgetProfile getCurrentBudgetProfile() {
        return currentBudgetProfile;
    }

    public int getSmoothedPingMs() {
        return (int) Math.round(smoothedPingMs);
    }

    public double getSmoothedClientTickMs() {
        return smoothedClientTickMs;
    }

    public double getSmoothedServerTickMs() {
        return smoothedServerTickMs;
    }

    public boolean isActionPriorityWindow(long nowNanos) {
        return nowNanos - lastActionNanos <= ACTION_PRIORITY_WINDOW_NANOS;
    }

    private boolean detectAndMarkLocalActions(Minecraft client, long now) {
        if (client == null || client.player == null || client.options == null) {
            return false;
        }

        boolean localAction =
                client.options.keyUse.isDown()
                        || client.options.keyAttack.isDown()
                        || client.player.isUsingItem();

        if (localAction) {
            lastActionNanos = now;
        }

        return localAction;
    }

    private SyncMode computeMode(boolean actionPriority, boolean tpsOptimizationEnabled, int pendingTasks) {
        if (actionPriority) {
            return SyncMode.ACTION_PRIORITY;
        }

        if (!tpsOptimizationEnabled) {
            return SyncMode.BALANCED;
        }

        boolean highLatency = smoothedPingMs >= 190.0;
        boolean slowClientTick = smoothedClientTickMs >= 54.0;
        boolean slowServerTick = smoothedServerTickMs >= 58.0;

        if (pendingTasks >= CRITICAL_BACKLOG_THRESHOLD) {
            return SyncMode.RECOVERY;
        }

        if (pendingTasks >= RECOVERY_BACKLOG_THRESHOLD && (highLatency || slowClientTick || slowServerTick)) {
            return SyncMode.RECOVERY;
        }

        if (pendingTasks >= RECOVERY_BACKLOG_THRESHOLD + 70) {
            return SyncMode.RECOVERY;
        }

        return SyncMode.BALANCED;
    }

    private void updatePingSample(Minecraft client) {
        if (client == null || client.player == null) {
            return;
        }

        ClientPacketListener connection = client.getConnection();
        if (connection == null) {
            return;
        }

        PlayerInfo info = connection.getPlayerInfo(client.player.getUUID());
        if (info == null) {
            return;
        }

        int ping = Math.max(0, info.getLatency());
        smoothedPingMs = ewma(smoothedPingMs, ping, 0.20);
    }

    private void updateClientTickSample(long now) {
        if (lastClientTickNanos > 0L) {
            double tickMs = (now - lastClientTickNanos) / 1_000_000.0;
            if (tickMs >= 1.0 && tickMs <= 250.0) {
                smoothedClientTickMs = ewma(smoothedClientTickMs, tickMs, 0.12);
            }
        }
        lastClientTickNanos = now;
    }

    private void updateServerTickSample(Minecraft client, long now) {
        if (client == null || client.level == null) {
            return;
        }

        long gameTime = client.level.getGameTime();

        if (lastServerGameTime != Long.MIN_VALUE && lastServerTickSampleNanos > 0L) {
            long tickDelta = gameTime - lastServerGameTime;
            long nanosDelta = now - lastServerTickSampleNanos;

            if (tickDelta > 0 && tickDelta <= 5 && nanosDelta > 0L) {
                double tickMs = (nanosDelta / 1_000_000.0) / tickDelta;
                if (tickMs >= 5.0 && tickMs <= 250.0) {
                    smoothedServerTickMs = ewma(smoothedServerTickMs, tickMs, 0.10);
                }
            }
        }

        lastServerGameTime = gameTime;
        lastServerTickSampleNanos = now;
    }

    private static double ewma(double current, double sample, double alpha) {
        return current + (sample - current) * alpha;
    }

    public enum SyncMode {
        ACTION_PRIORITY,
        BALANCED,
        RECOVERY
    }

    public record BudgetProfile(
            long highLaneBudgetNanos,
            long normalLaneBudgetNanos,
            long lowLaneBudgetNanos,
            int maxHighTasks,
            int maxNormalTasks,
            int maxLowTasks,
            int maxScoreboardTasks,
            boolean actionPriorityWindow) {

        public static BudgetProfile balanced() {
            return forMode(SyncMode.BALANCED, true, 0);
        }

        public static BudgetProfile forMode(SyncMode mode, boolean tpsOptimizationEnabled, int pendingTasks) {
            if (!tpsOptimizationEnabled) {
                return new BudgetProfile(
                        900_000L,
                        700_000L,
                        400_000L,
                        48,
                        36,
                        20,
                        26,
                        mode == SyncMode.ACTION_PRIORITY);
            }

            return switch (mode) {
                case ACTION_PRIORITY -> new BudgetProfile(
                        1_300_000L,
                        420_000L,
                        120_000L,
                        70,
                        22,
                        4,
                        12,
                        true);
                case RECOVERY -> {
                    int recoveryBoost = Math.min(80, Math.max(0, pendingTasks - RECOVERY_BACKLOG_THRESHOLD) / 3);
                    yield new BudgetProfile(
                            1_600_000L,
                            1_450_000L,
                            1_100_000L,
                            80 + recoveryBoost,
                            80 + recoveryBoost,
                            42 + (recoveryBoost / 2),
                            90 + recoveryBoost,
                            false);
                }
                case BALANCED -> new BudgetProfile(
                        1_100_000L,
                        900_000L,
                        500_000L,
                        52,
                        46,
                        24,
                        36,
                        false);
            };
        }
    }
}
