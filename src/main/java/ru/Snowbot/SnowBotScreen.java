package ru.snowbot;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class SnowBotScreen extends Screen {
    private boolean waitingForKey = false;
    private boolean changingMenuKey = false;

    public SnowBotScreen() {
        super(Component.literal("SnowBot"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int y = this.height / 2 - 70;

        this.addRenderableWidget(Button.builder(
                Component.literal(BotController.isEnabled() ? "Работа: ВКЛ" : "Работа: ВЫКЛ"),
                button -> {
                    BotController.toggle();
                    button.setMessage(Component.literal(BotController.isEnabled() ? "Работа: ВКЛ" : "Работа: ВЫКЛ"));
                }).bounds(cx - 100, y, 200, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Клавиша меню: " + menuKeyName()),
                button -> {
                    waitingForKey = true;
                    changingMenuKey = true;
                    button.setMessage(Component.literal("Нажми новую клавишу меню..."));
                }).bounds(cx - 100, y + 26, 200, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Клавиша работы: " + keyName()),
                button -> {
                    waitingForKey = true;
                    button.setMessage(Component.literal("Нажми новую клавишу..."));
                }).bounds(cx - 100, y + 52, 200, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Порог зарплаты: " + SnowBotConfig.salaryThreshold),
                button -> {
                    SnowBotConfig.salaryThreshold = SnowBotConfig.salaryThreshold == 1000 ? 1500 :
                            SnowBotConfig.salaryThreshold == 1500 ? 2000 : 1000;
                    SnowBotConfig.save();
                    button.setMessage(Component.literal("Порог зарплаты: " + SnowBotConfig.salaryThreshold));
                }).bounds(cx - 100, y + 78, 200, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Радиус поиска: " + SnowBotConfig.searchRadius),
                button -> {
                    SnowBotConfig.searchRadius = SnowBotConfig.searchRadius >= 24 ? 8 : SnowBotConfig.searchRadius + 4;
                    SnowBotConfig.save();
                    button.setMessage(Component.literal("Радиус поиска: " + SnowBotConfig.searchRadius));
                }).bounds(cx - 100, y + 104, 200, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Закрыть"),
                button -> this.onClose()).bounds(cx - 100, y + 130, 200, 20).build());
    }

    private String keyName() {
        return SnowBotClient.getWorkKey() == null
                ? "G"
                : SnowBotClient.getWorkKey().getTranslatedKeyMessage().getString();
    }

    private String menuKeyName() {
        return SnowBotClient.getMenuKey() == null
                ? "F"
                : SnowBotClient.getMenuKey().getTranslatedKeyMessage().getString();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (waitingForKey) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                waitingForKey = false;
                changingMenuKey = false;
                this.rebuildWidgets();
                return true;
            }
            if (changingMenuKey) SnowBotClient.applyMenuKey(keyCode);
            else SnowBotClient.applyWorkKey(keyCode);
            waitingForKey = false;
            changingMenuKey = false;
            this.rebuildWidgets();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        this.renderBackground(graphics, mouseX, mouseY, delta);
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(this.font, "SnowBot • Minecraft 1.21.11", this.width / 2, this.height / 2 - 105, 0xFFFFFF);
        graphics.drawCenteredString(this.font, "NPC: " + SnowBotConfig.npcName + " | Сдача при зарплате > " + SnowBotConfig.salaryThreshold,
                this.width / 2, this.height / 2 + 65, 0xAAAAAA);
        graphics.drawCenteredString(this.font, "Зарплата: " + (SalaryTracker.getValue() < 0 ? "не обнаружена" : SalaryTracker.getValue()),
                this.width / 2, this.height / 2 + 108, 0xAAAAAA);
        graphics.drawCenteredString(this.font, DeliveryController.isDelivering() ? "Состояние: сдача снега" : "Состояние: добыча / ожидание",
                this.width / 2, this.height / 2 + 120, 0x888888);
        String target = MiningController.currentTarget() == null
                ? "Цель добычи: не выбрана"
                : "Цель добычи: " + MiningController.currentTarget().toShortString();
        graphics.drawCenteredString(this.font, target,
                this.width / 2, this.height / 2 + 80, 0x888888);
        graphics.drawCenteredString(this.font, "Плавное наведение и добыча: активны",
                this.width / 2, this.height / 2 + 94, 0x888888);
        graphics.drawCenteredString(this.font, "Источник зарплаты: " + SalaryTracker.getSource(),
                this.width / 2, this.height / 2 + 132, 0x888888);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
