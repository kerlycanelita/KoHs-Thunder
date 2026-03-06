package com.zymekoh.kohsnettps;

import com.zymekoh.kohsnettps.command.KoHsNetTPSCommand;
import com.zymekoh.kohsnettps.config.KoHsNetTPSConfig;
import com.zymekoh.kohsnettps.net.TaskSmoother;
import com.zymekoh.kohsnettps.state.KoHsNetTPSState;
import com.zymekoh.kohsnettps.sync.ClientServerSyncCoordinator;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class KoHsNetTPSClient implements ClientModInitializer {
    public static final String MOD_ID = "kohsnettps";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        // Load config
        KoHsNetTPSConfig.load();

        // Sync state from config
        KoHsNetTPSState.getInstance().syncFromConfig();

        // Register command
        KoHsNetTPSCommand.register();

        // Tick loop: compute sync profile, then process deferred queues.
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            KoHsNetTPSState state = KoHsNetTPSState.getInstance();
            TaskSmoother smoother = TaskSmoother.getInstance();
            ClientServerSyncCoordinator sync = ClientServerSyncCoordinator.getInstance();

            sync.sampleTick(client, state.isTpsEnabled(), smoother.getPendingCount());
            smoother.processBudget(sync.getCurrentBudgetProfile());
        });

        // Log status
        KoHsNetTPSState state = KoHsNetTPSState.getInstance();
        LOGGER.info("[KoHsNetTPS] enabled={} net={} tps={} mode={}",
                state.getRawEnabled(),
                state.getRawNetEnabled(),
                state.getRawTpsEnabled(),
                ClientServerSyncCoordinator.getInstance().getMode());
    }
}
