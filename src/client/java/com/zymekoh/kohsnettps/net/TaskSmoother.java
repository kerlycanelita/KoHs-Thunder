package com.zymekoh.kohsnettps.net;

import com.zymekoh.kohsnettps.sync.ClientServerSyncCoordinator;
import com.zymekoh.kohsnettps.state.KoHsNetTPSState;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;

import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Adaptive task scheduler for deferred packet work.
 *
 * Design goals:
 * - Keep gameplay actions responsive by prioritizing player interaction windows.
 * - Defer only cosmetic/non-critical processing.
 * - Coalesce noisy scoreboard updates to avoid backlog spikes.
 * - Remain legit-safe (no packet spoofing, no protocol mutation).
 */
public final class TaskSmoother {
    private static final TaskSmoother INSTANCE = new TaskSmoother();

    private static final int MAX_TOTAL_PENDING = 4096;
    private static final int TARGET_TOTAL_PENDING = 3072;
    private static final int MAX_SCOREBOARD_PENDING = 1024;

    private final Queue<Runnable> highPriorityTasks = new ConcurrentLinkedQueue<>();
    private final Queue<Runnable> normalPriorityTasks = new ConcurrentLinkedQueue<>();
    private final Queue<Runnable> lowPriorityTasks = new ConcurrentLinkedQueue<>();

    private final AtomicInteger pendingHigh = new AtomicInteger();
    private final AtomicInteger pendingNormal = new AtomicInteger();
    private final AtomicInteger pendingLow = new AtomicInteger();
    private final AtomicInteger pendingScoreboard = new AtomicInteger();
    private final AtomicInteger pendingTotal = new AtomicInteger();

    private final AtomicLong droppedCosmeticTasks = new AtomicLong();

    private final ConcurrentHashMap<ScoreUpdateKey, ScoreUpdateTask> scoreboardUpdates = new ConcurrentHashMap<>();
    private final Queue<ScoreUpdateKey> scoreboardOrder = new ConcurrentLinkedQueue<>();

    private TaskSmoother() {
    }

    public static TaskSmoother getInstance() {
        return INSTANCE;
    }

    public void enqueue(Runnable task) {
        enqueue(PriorityLane.NORMAL, task);
    }

    public void enqueue(PriorityLane lane, Runnable task) {
        if (task == null)
            return;

        KoHsNetTPSState state = KoHsNetTPSState.getInstance();
        if (!state.isNetEnabled()) {
            runTaskSafe(task);
            return;
        }

        switch (lane) {
            case HIGH -> offer(highPriorityTasks, pendingHigh, task);
            case LOW -> offer(lowPriorityTasks, pendingLow, task);
            case NORMAL -> offer(normalPriorityTasks, pendingNormal, task);
        }

        trimBacklogIfNeeded();
    }

    public void enqueueScoreUpdate(ClientPacketListener listener, String owner, String objectiveName, int score) {
        if (listener == null || owner == null || objectiveName == null) {
            return;
        }

        KoHsNetTPSState state = KoHsNetTPSState.getInstance();
        if (!state.isNetEnabled()) {
            applyScoreUpdate(listener, owner, objectiveName, score);
            return;
        }

        ScoreUpdateKey key = new ScoreUpdateKey(owner, objectiveName);
        ScoreUpdateTask task = new ScoreUpdateTask(listener, score);

        ScoreUpdateTask previous = scoreboardUpdates.put(key, task);
        if (previous == null) {
            scoreboardOrder.offer(key);
            pendingScoreboard.incrementAndGet();
            pendingTotal.incrementAndGet();
        }

        if (pendingScoreboard.get() > MAX_SCOREBOARD_PENDING) {
            dropOneScoreboardTask();
        }

        trimBacklogIfNeeded();
    }

    public void processBudget(ClientServerSyncCoordinator.BudgetProfile budget) {
        KoHsNetTPSState state = KoHsNetTPSState.getInstance();
        if (!state.isNetEnabled()) {
            drainAll();
            return;
        }

        ClientServerSyncCoordinator.BudgetProfile profile = budget != null
                ? budget
                : ClientServerSyncCoordinator.BudgetProfile.balanced();

        processLane(highPriorityTasks, pendingHigh, profile.maxHighTasks(), profile.highLaneBudgetNanos());
        processLane(normalPriorityTasks, pendingNormal, profile.maxNormalTasks(), profile.normalLaneBudgetNanos());
        processScoreboard(profile.maxScoreboardTasks(), profile.normalLaneBudgetNanos());

        if (profile.actionPriorityWindow()) {
            processLane(lowPriorityTasks, pendingLow, Math.min(2, profile.maxLowTasks()),
                    Math.min(profile.lowLaneBudgetNanos(), 80_000L));
        } else {
            processLane(lowPriorityTasks, pendingLow, profile.maxLowTasks(), profile.lowLaneBudgetNanos());
        }
    }

    public void drainAll() {
        drainLane(highPriorityTasks, pendingHigh);
        drainLane(normalPriorityTasks, pendingNormal);
        drainLane(lowPriorityTasks, pendingLow);
        drainScoreboard();
    }

    public boolean hasPending() {
        return pendingTotal.get() > 0;
    }

    public int getPendingCount() {
        return pendingTotal.get();
    }

    public QueueSnapshot snapshot() {
        return new QueueSnapshot(
                pendingTotal.get(),
                pendingHigh.get(),
                pendingNormal.get(),
                pendingLow.get(),
                pendingScoreboard.get(),
                droppedCosmeticTasks.get());
    }

    private void processLane(Queue<Runnable> queue, AtomicInteger laneCounter, int maxTasks, long laneBudgetNanos) {
        if (maxTasks <= 0 || laneBudgetNanos <= 0L) {
            return;
        }

        long sectionStart = System.nanoTime();
        int processed = 0;

        while (processed < maxTasks) {
            if (System.nanoTime() - sectionStart > laneBudgetNanos) {
                break;
            }

            Runnable task = poll(queue, laneCounter);
            if (task == null) {
                break;
            }

            runTaskSafe(task);
            processed++;
        }
    }

    private void processScoreboard(int maxTasks, long laneBudgetNanos) {
        if (maxTasks <= 0 || laneBudgetNanos <= 0L) {
            return;
        }

        long sectionStart = System.nanoTime();
        int processed = 0;

        while (processed < maxTasks) {
            if (System.nanoTime() - sectionStart > laneBudgetNanos) {
                break;
            }

            ScoreUpdateKey key = scoreboardOrder.poll();
            if (key == null) {
                break;
            }

            ScoreUpdateTask task = scoreboardUpdates.remove(key);
            if (task == null) {
                continue;
            }

            pendingScoreboard.decrementAndGet();
            pendingTotal.decrementAndGet();

            applyScoreUpdate(task.listener(), key.owner(), key.objectiveName(), task.score());
            processed++;
        }
    }

    private void drainLane(Queue<Runnable> queue, AtomicInteger laneCounter) {
        Runnable task;
        while ((task = poll(queue, laneCounter)) != null) {
            runTaskSafe(task);
        }
    }

    private void drainScoreboard() {
        ScoreUpdateKey key;
        while ((key = scoreboardOrder.poll()) != null) {
            ScoreUpdateTask task = scoreboardUpdates.remove(key);
            if (task == null) {
                continue;
            }

            pendingScoreboard.decrementAndGet();
            pendingTotal.decrementAndGet();

            applyScoreUpdate(task.listener(), key.owner(), key.objectiveName(), task.score());
        }
    }

    private void applyScoreUpdate(ClientPacketListener listener, String owner, String objectiveName, int score) {
        try {
            if (listener == null || listener.getLevel() == null) {
                return;
            }

            Scoreboard scoreboard = listener.getLevel().getScoreboard();
            Objective objective = scoreboard.getObjective(objectiveName);
            if (objective == null) {
                return;
            }

            ScoreHolder holder = ScoreHolder.forNameOnly(owner);
            scoreboard.getOrCreatePlayerScore(holder, objective).set(score);
        } catch (Exception e) {
            System.err.println("[KoHsNetTPS] Score update failed: " + e.getMessage());
        }
    }

    private void offer(Queue<Runnable> queue, AtomicInteger laneCounter, Runnable task) {
        queue.offer(task);
        laneCounter.incrementAndGet();
        pendingTotal.incrementAndGet();
    }

    private Runnable poll(Queue<Runnable> queue, AtomicInteger laneCounter) {
        Runnable task = queue.poll();
        if (task != null) {
            laneCounter.decrementAndGet();
            pendingTotal.decrementAndGet();
        }
        return task;
    }

    private void runTaskSafe(Runnable task) {
        try {
            task.run();
        } catch (Exception e) {
            System.err.println("[KoHsNetTPS] Deferred task failed: " + e.getMessage());
        }
    }

    private void trimBacklogIfNeeded() {
        while (pendingTotal.get() > MAX_TOTAL_PENDING) {
            boolean dropped = dropOneLowPriorityTask()
                    || dropOneScoreboardTask()
                    || dropOneNormalPriorityTask();
            if (!dropped) {
                break;
            }
        }
    }

    private boolean dropOneLowPriorityTask() {
        Runnable dropped = poll(lowPriorityTasks, pendingLow);
        if (dropped == null) {
            return false;
        }
        droppedCosmeticTasks.incrementAndGet();
        return true;
    }

    private boolean dropOneNormalPriorityTask() {
        if (pendingTotal.get() <= TARGET_TOTAL_PENDING) {
            return false;
        }

        Runnable dropped = poll(normalPriorityTasks, pendingNormal);
        if (dropped == null) {
            return false;
        }
        droppedCosmeticTasks.incrementAndGet();
        return true;
    }

    private boolean dropOneScoreboardTask() {
        ScoreUpdateKey key = scoreboardOrder.poll();
        if (key == null) {
            return false;
        }

        ScoreUpdateTask removed = scoreboardUpdates.remove(key);
        if (removed == null) {
            return true;
        }

        pendingScoreboard.decrementAndGet();
        pendingTotal.decrementAndGet();
        droppedCosmeticTasks.incrementAndGet();
        return true;
    }

    public enum PriorityLane {
        HIGH,
        NORMAL,
        LOW
    }

    public record QueueSnapshot(
            int totalPending,
            int highPending,
            int normalPending,
            int lowPending,
            int scoreboardPending,
            long droppedCosmetic) {
    }

    private record ScoreUpdateKey(String owner, String objectiveName) {
    }

    private record ScoreUpdateTask(ClientPacketListener listener, int score) {
    }
}
