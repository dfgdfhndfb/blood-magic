package dev.bloodmagic.client.screen;

import dev.bloodmagic.client.BloodMagicClient;
import dev.bloodmagic.item.BloodConvergenceItem;
import dev.bloodmagic.registry.ModItems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public final class BloodMagicScreen extends Screen {
    private static final String[] TABS = {"Обзор", "Способности", "Ритуалы", "Кровь", "Развитие"};
    private int selectedTab;

    public BloodMagicScreen() { super(Text.literal("Blood Magic")); }
    @Override public boolean shouldPause() { return false; }

    private ItemStack heldConvergence() {
        var player = MinecraftClient.getInstance().player;
        if (player == null) return ItemStack.EMPTY;
        if (player.getMainHandStack().isOf(ModItems.BLOOD_CONVERGENCE)) return player.getMainHandStack();
        if (player.getOffHandStack().isOf(ModItems.BLOOD_CONVERGENCE)) return player.getOffHandStack();
        return ItemStack.EMPTY;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int panelWidth = Math.min(360, width - 24), panelHeight = Math.min(238, height - 24);
        int left = (width - panelWidth) / 2, top = (height - panelHeight) / 2;
        int right = left + panelWidth, bottom = top + panelHeight;
        context.fill(left - 2, top - 2, right + 2, bottom + 2, 0xFF4B111B);
        context.fill(left, top, right, bottom, 0xF20D0A10);
        context.fill(left, top, right, top + 34, 0xFF260D16);
        context.fill(left, top + 33, right, top + 35, 0xFF9E263C);
        context.drawTextWithShadow(textRenderer, "BLOOD MAGIC", left + 14, top + 11, 0xFFFF526B);
        context.drawTextWithShadow(textRenderer, "ГРИМУАР КРОВИ", right - 111, top + 12, 0xFFB99AA3);

        int tabY = top + 46, tabWidth = (panelWidth - 24) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            int x = left + 12 + i * tabWidth;
            boolean active = i == selectedTab, hovered = mouseX >= x && mouseX < x + tabWidth - 2 && mouseY >= tabY && mouseY <= tabY + 22;
            context.fill(x, tabY, x + tabWidth - 2, tabY + 22, active ? 0xFF702033 : hovered ? 0xFF38202A : 0xFF21151D);
            context.drawCenteredTextWithShadow(textRenderer, TABS[i], x + (tabWidth - 2) / 2, tabY + 7,
                    active ? 0xFFFFFFFF : 0xFFBDAAB0);
        }
        int contentTop = tabY + 38;
        context.fill(left + 12, contentTop, right - 12, bottom - 30, 0xAA171018);
        if (selectedTab == 1) drawAbilities(context, left + 23, contentTop + 12, mouseX, mouseY);
        else drawPage(context, left + 23, contentTop + 13);
        context.drawTextWithShadow(textRenderer, "K — открыть/закрыть", left + 13, bottom - 17, 0xFF8D7780);
        context.drawTextWithShadow(textRenderer, "ESC — закрыть", right - 91, bottom - 17, 0xFF8D7780);
    }

    private void drawAbilities(DrawContext context, int x, int y, int mouseX, int mouseY) {
        heading(context, "Выбор активной способности", x, y);
        ItemStack held = heldConvergence();
        int active = held.isEmpty() ? BloodConvergenceItem.MODE_GLOBS : BloodConvergenceItem.getMode(held);
        int cardY = y + 28, cardW = Math.min(292, width - 90);
        drawAbilityCard(context, x, cardY, cardW, 48, BloodConvergenceItem.MODE_GLOBS, active,
                "Кровавый залп", "Выпускает веер пульсирующих сгустков.");
        drawAbilityCard(context, x, cardY + 56, cardW, 48, BloodConvergenceItem.MODE_WAVE, active,
                "Кровавая волна", "Широкая волна наносит урон и ослабляет врагов.");
        if (held.isEmpty()) {
            line(context, "Возьми «Кровавое схождение» в руку,", x, cardY + 116, 0xFFFFB56B);
            line(context, "чтобы выбрать активную способность.", x, cardY + 131, 0xFFFFB56B);
        } else {
            line(context, "Нажми на одну из карточек, чтобы выбрать её.", x, cardY + 116, 0xFFB99AA3);
            line(context, "Выбор сохраняется на самом предмете.", x, cardY + 131, 0xFFB99AA3);
        }
    }

    private void drawAbilityCard(DrawContext context, int x, int y, int w, int h, int mode, int active,
                                 String name, String description) {
        boolean chosen = mode == active;
        context.fill(x, y, x + w, y + h, chosen ? 0xFF57202E : 0xFF241820);
        context.fill(x, y, x + 3, y + h, chosen ? 0xFFFF526B : 0xFF59313B);
        context.drawTextWithShadow(textRenderer, name + (chosen ? "  [ВЫБРАНО]" : ""), x + 11, y + 8,
                chosen ? 0xFFFF7184 : 0xFFE2CDD2);
        context.drawTextWithShadow(textRenderer, description, x + 11, y + 27, 0xFFBDAAB0);
    }

    private void drawPage(DrawContext context, int x, int y) {
        switch (selectedTab) {
            case 2 -> { heading(context, "Ритуалы", x, y); line(context, "Ритуальная система подготовлена в ядре мода.", x, y + 27); line(context, "Алтари и игровые рецепты будут добавляться отдельно.", x, y + 45, 0xFFB99AA3); }
            case 3 -> { heading(context, "Кровь и ресурсы", x, y); line(context, "Ядро поддерживает пулы ресурсов и магические операции.", x, y + 27); line(context, "Эссенция временно усиливает силу, скорость и защиту.", x, y + 45, 0xFFB99AA3); }
            case 4 -> { heading(context, "Развитие гримуара", x, y); line(context, "Новые школы магии, предметы и ветки развития", x, y + 27); line(context, "будут появляться по мере развития Blood Magic.", x, y + 44); line(context, "Версия прототипа: 0.1.0", x, y + 76, 0xFFB99AA3); }
            default -> { heading(context, "Гримуар открыт", x, y); line(context, "Добро пожаловать в Blood Magic.", x, y + 28, 0xFFFF6578); line(context, "Здесь собраны знания о магии крови, способностях", x, y + 49); line(context, "и ритуалах. Выбери раздел выше.", x, y + 65); line(context, "Способности: Кровавый залп и Кровавая волна.", x, y + 98, 0xFFB99AA3); }
        }
    }

    private void heading(DrawContext context, String value, int x, int y) {
        context.drawTextWithShadow(textRenderer, Text.literal(value).formatted(Formatting.BOLD), x, y, 0xFFFF526B);
    }
    private void line(DrawContext context, String value, int x, int y) { line(context, value, x, y, 0xFFD4C3C9); }
    private void line(DrawContext context, String value, int x, int y, int color) { context.drawTextWithShadow(textRenderer, value, x, y, color); }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int panelWidth = Math.min(360, width - 24), left = (width - panelWidth) / 2;
            int top = (height - Math.min(238, height - 24)) / 2, tabY = top + 46;
            int tabWidth = (panelWidth - 24) / TABS.length;
            if (mouseY >= tabY && mouseY <= tabY + 22) {
                for (int i = 0; i < TABS.length; i++) {
                    int x = left + 12 + i * tabWidth;
                    if (mouseX >= x && mouseX < x + tabWidth - 2) { selectedTab = i; return true; }
                }
            }
            if (selectedTab == 1) {
                ItemStack held = heldConvergence();
                if (!held.isEmpty()) {
                    int x = left + 23, y = tabY + 38 + 12 + 28, w = Math.min(292, width - 90);
                    int mode = -1;
                    if (mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + 48) mode = BloodConvergenceItem.MODE_GLOBS;
                    if (mouseX >= x && mouseX <= x + w && mouseY >= y + 56 && mouseY <= y + 104) mode = BloodConvergenceItem.MODE_WAVE;
                    if (mode >= 0) {
                        BloodConvergenceItem.setMode(held, mode);
                        BloodMagicClient.selectAbility(mode);
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}