package com.zymekoh.kohsnettps.modmenu;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import com.zymekoh.kohsnettps.state.KoHsNetTPSState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class KoHsNetTPSModMenu implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> new KoHsNetTPSConfigScreen(parent);
    }

    public static class KoHsNetTPSConfigScreen extends Screen {
        private final Screen parent;

        public KoHsNetTPSConfigScreen(Screen parent) {
            super(Component.literal("KoHsNetTPS Config"));
            this.parent = parent;
        }

        @Override
        protected void init() {
            super.init();

            int centerX = this.width / 2;
            int startY = this.height / 4;
            int buttonWidth = 200;
            int buttonHeight = 20;
            int spacing = 25;

            KoHsNetTPSState state = KoHsNetTPSState.getInstance();

            // Main toggle
            this.addRenderableWidget(Button.builder(
                    Component.literal("KoHsNetTPS: " + (state.getRawEnabled() ? "§aON" : "§cOFF")),
                    button -> {
                        boolean newValue = !state.getRawEnabled();
                        state.setEnabled(newValue);
                        button.setMessage(Component.literal("KoHsNetTPS: " + (newValue ? "§aON" : "§cOFF")));
                    }).bounds(centerX - buttonWidth / 2, startY, buttonWidth, buttonHeight).build());

            // Network toggle
            this.addRenderableWidget(Button.builder(
                    Component.literal("Network Optimizations: " + (state.getRawNetEnabled() ? "§aON" : "§cOFF")),
                    button -> {
                        boolean newValue = !state.getRawNetEnabled();
                        state.setNetEnabled(newValue);
                        button.setMessage(Component.literal("Network Optimizations: " + (newValue ? "§aON" : "§cOFF")));
                    }).bounds(centerX - buttonWidth / 2, startY + spacing, buttonWidth, buttonHeight).build());

            // TPS toggle
            this.addRenderableWidget(Button.builder(
                    Component.literal("TPS Optimizations: " + (state.getRawTpsEnabled() ? "§aON" : "§cOFF")),
                    button -> {
                        boolean newValue = !state.getRawTpsEnabled();
                        state.setTpsEnabled(newValue);
                        button.setMessage(Component.literal("TPS Optimizations: " + (newValue ? "§aON" : "§cOFF")));
                    }).bounds(centerX - buttonWidth / 2, startY + spacing * 2, buttonWidth, buttonHeight).build());

            // Done button
            this.addRenderableWidget(Button.builder(
                    Component.literal("Done"),
                    button -> this.minecraft.setScreen(this.parent))
                    .bounds(centerX - buttonWidth / 2, startY + spacing * 4, buttonWidth, buttonHeight).build());
        }

        @Override
        public void onClose() {
            this.minecraft.setScreen(this.parent);
        }
    }
}
