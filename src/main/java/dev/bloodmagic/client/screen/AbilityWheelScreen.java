package dev.bloodmagic.client.screen;

import dev.bloodmagic.client.BloodMagicClient;
import dev.bloodmagic.item.BloodAbilityState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Four-sector hold-to-open radial selector for the blood abilities. */
public final class AbilityWheelScreen extends Screen {
    private int selectedMode;
    private boolean closed;

    public AbilityWheelScreen() {
        super(Text.literal("Blood Magic — Ability Wheel"));
        selectedMode = BloodMagicClient.getSelectedAbility();
    }

    @Override public boolean shouldPause() { return false; }

    @Override
    public void tick() {
        super.tick();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.getWindow() == null) {
            closeWithoutSelection();
            return;
        }
        if (GLFW.glfwGetKey(client.getWindow().getHandle(), GLFW.GLFW_KEY_G) != GLFW.GLFW_PRESS) {
            confirmSelection();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xB9000000);
        int cx = width / 2;
        int cy = height / 2;
        int radius = Math.min(118, Math.max(82, Math.min(width, height) / 4));
        drawSectorDisk(context, cx, cy, radius + 7,
                0xFF5A1726, 0xFF5A1726, 0xFF5A1726, 0xFF5A1726);
        int inactive = 0xE52A1722;
        int active = 0xF2A52A42;
        drawSectorDisk(context, cx, cy, radius,
                selectedMode == BloodAbilityState.MODE_THRALL ? active : inactive,
                selectedMode == BloodAbilityState.MODE_WAVE ? active : inactive,
                selectedMode == BloodAbilityState.MODE_GLOBS ? active : inactive,
                selectedMode == BloodAbilityState.MODE_TENTACLES ? active : inactive);

        drawDisk(context, cx, cy, 29, 0xFF170B11);
        drawDisk(context, cx, cy, 25, 0xFF32101C);
        context.drawCenteredTextWithShadow(textRenderer, "КРОВАВАЯ МАГИЯ", cx, cy - radius - 30, 0xFFFF7589);
        context.drawCenteredTextWithShadow(textRenderer, "G", cx, cy - 5, 0xFFFFA6B1);
        context.drawCenteredTextWithShadow(textRenderer, "ОТПУСТИ", cx, cy + 7, 0xFFCFAAB2);

        context.drawCenteredTextWithShadow(textRenderer, "БИОМАССА", cx, cy - radius / 2 - 5, 0xFFFFE4E9);
        context.drawCenteredTextWithShadow(textRenderer, "Призыв слизней", cx, cy - radius / 2 + 9, 0xFFFFA6B4);
        context.drawCenteredTextWithShadow(textRenderer, "КРОВАВАЯ", cx + radius / 2 + 3, cy - 7, 0xFFFFE4E9);
        context.drawCenteredTextWithShadow(textRenderer, "ВОЛНА", cx + radius / 2 + 3, cy + 7, 0xFFFFA6B4);
        context.drawCenteredTextWithShadow(textRenderer, "КРОВАВЫЙ", cx, cy + radius / 2 - 5, 0xFFFFE4E9);
        context.drawCenteredTextWithShadow(textRenderer, "ЗАЛП", cx, cy + radius / 2 + 9, 0xFFFFA6B4);
        context.drawCenteredTextWithShadow(textRenderer, "ЖИВЫЕ", cx - radius / 2 - 4, cy - 7, 0xFFFFE4E9);
        context.drawCenteredTextWithShadow(textRenderer, "ЩУПАЛЬЦА", cx - radius / 2 - 4, cy + 7, 0xFFFFA6B4);

        String detail = switch (selectedMode) {
            case BloodAbilityState.MODE_THRALL -> "Раскалывает землю и призывает до трёх кровавых слизней";
            case BloodAbilityState.MODE_WAVE -> "Широкая волна крови перед игроком";
            case BloodAbilityState.MODE_TENTACLES -> "Преобразует обе руки; V — хлёсткая атака";
            default -> "Веер пульсирующих кровавых сгустков";
        };
        context.drawCenteredTextWithShadow(textRenderer, detail, cx, cy + radius + 17, 0xFFE8D2D8);
        context.drawCenteredTextWithShadow(textRenderer,
                "Наведи на сектор • отпусти G • удерживай R для каста",
                cx, cy + radius + 31, 0xFFAA9299);
    }

    private void drawDisk(DrawContext context, int cx, int cy, int radius, int color) {
        int r2 = radius * radius;
        for (int dy = -radius; dy <= radius; dy++) {
            int half = (int)Math.sqrt(r2 - dy * dy);
            if (half > 0) context.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, color);
        }
    }

    private void drawSectorDisk(DrawContext context, int cx, int cy, int radius,
                                int thrallColor, int waveColor, int globColor, int tentacleColor) {
        int r2 = radius * radius;
        for (int dy = -radius; dy <= radius; dy++) {
            int half = (int)Math.sqrt(r2 - dy * dy);
            if (half <= 0) continue;
            int runStart = -half;
            int previous = sectorColor(Math.atan2(dy, runStart),
                    thrallColor, waveColor, globColor, tentacleColor);
            for (int dx = -half + 1; dx <= half + 1; dx++) {
                int color = dx <= half
                        ? sectorColor(Math.atan2(dy, dx), thrallColor, waveColor, globColor, tentacleColor)
                        : Integer.MIN_VALUE;
                if (color != previous) {
                    context.fill(cx + runStart, cy + dy, cx + dx, cy + dy + 1, previous);
                    runStart = dx;
                    previous = color;
                }
            }
        }
    }

    private int sectorColor(double angle, int thrall, int wave, int globs, int tentacles) {
        if (angle >= -Math.PI * 3.0 / 4.0 && angle < -Math.PI / 4.0) return thrall;
        if (angle >= -Math.PI / 4.0 && angle < Math.PI / 4.0) return wave;
        if (angle >= Math.PI / 4.0 && angle < Math.PI * 3.0 / 4.0) return globs;
        return tentacles;
    }

    private int sectorAt(double dx, double dy) {
        double angle = Math.atan2(dy, dx);
        if (angle >= -Math.PI * 3.0 / 4.0 && angle < -Math.PI / 4.0)
            return BloodAbilityState.MODE_THRALL;
        if (angle >= -Math.PI / 4.0 && angle < Math.PI / 4.0)
            return BloodAbilityState.MODE_WAVE;
        if (angle >= Math.PI / 4.0 && angle < Math.PI * 3.0 / 4.0)
            return BloodAbilityState.MODE_GLOBS;
        return BloodAbilityState.MODE_TENTACLES;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        super.mouseMoved(mouseX, mouseY);
        double dx = mouseX - width / 2.0;
        double dy = mouseY - height / 2.0;
        if (Math.sqrt(dx * dx + dy * dy) > 31.0) selectedMode = sectorAt(dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount != 0) {
            selectedMode = (selectedMode + (verticalAmount > 0 ? 1 : 3)) % 4;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            mouseMoved(mouseX, mouseY);
            confirmSelection();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            closeWithoutSelection();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void confirmSelection() {
        if (closed) return;
        closed = true;
        BloodMagicClient.selectAbility(selectedMode);
        MinecraftClient.getInstance().setScreen(null);
    }

    private void closeWithoutSelection() {
        if (closed) return;
        closed = true;
        MinecraftClient.getInstance().setScreen(null);
    }
}
