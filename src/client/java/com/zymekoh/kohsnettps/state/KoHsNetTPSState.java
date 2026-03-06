package com.zymekoh.kohsnettps.state;

import com.zymekoh.kohsnettps.config.KoHsNetTPSConfig;

/**
 * Fast singleton for state access without overhead per tick.
 * Values are cached from config and updated when config changes.
 */
public final class KoHsNetTPSState {
    private static final KoHsNetTPSState INSTANCE = new KoHsNetTPSState();

    private volatile boolean enabled;
    private volatile boolean netEnabled;
    private volatile boolean tpsEnabled;

    private KoHsNetTPSState() {
    }

    public static KoHsNetTPSState getInstance() {
        return INSTANCE;
    }

    public void syncFromConfig() {
        KoHsNetTPSConfig config = KoHsNetTPSConfig.getInstance();
        this.enabled = config.isEnabled();
        this.netEnabled = config.isNetEnabled();
        this.tpsEnabled = config.isTpsEnabled();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isNetEnabled() {
        return enabled && netEnabled;
    }

    public boolean isTpsEnabled() {
        return enabled && tpsEnabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        KoHsNetTPSConfig config = KoHsNetTPSConfig.getInstance();
        config.setEnabled(enabled);
        config.save();
    }

    public void setNetEnabled(boolean netEnabled) {
        this.netEnabled = netEnabled;
        KoHsNetTPSConfig config = KoHsNetTPSConfig.getInstance();
        config.setNetEnabled(netEnabled);
        config.save();
    }

    public void setTpsEnabled(boolean tpsEnabled) {
        this.tpsEnabled = tpsEnabled;
        KoHsNetTPSConfig config = KoHsNetTPSConfig.getInstance();
        config.setTpsEnabled(tpsEnabled);
        config.save();
    }

    public boolean getRawEnabled() {
        return enabled;
    }

    public boolean getRawNetEnabled() {
        return netEnabled;
    }

    public boolean getRawTpsEnabled() {
        return tpsEnabled;
    }
}
