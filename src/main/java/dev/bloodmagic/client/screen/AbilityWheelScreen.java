package dev.bloodmagic.client.screen;

import dev.bloodmagic.client.BloodMagicClient;
import dev.bloodmagic.item.BloodConvergenceItem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Hold-to-open radial selector. Move into a half of the wheel and release G to confirm. */
public final class AbilityWheelScreen extends Screen {
    private int selectedMode;
    private boolean hasMoved;
    private boolean closed;

    public AbilityWheelScreen() {
        super(Text.literal("Blood Magic — Ability Wheel"));
        this.selectedMode = BloodMagicClient.getSelectedAbility();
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
        int radius = Math.min(106, Math.max(72, Math.min(width, height) / 4));

        // Outer blood-red rim, then the two selectable sectors.
        drawDisk(context, cx, cy, radius + 7, 0xFF5A1726, 0xFF5A1726);
        int leftColor = selectedMode == BloodConvergenceItem.MODE_GLOBS ? 0xF2A52A42 : 0xE52A1722;
        int rightColor = selectedMode == BloodConvergenceItem.MODE_WAVE ? 0xF2A52A42 : 0xE52A1722;
        drawDisk(context, cx, cy, radius, leftColor, rightColor);

        // Sector divider and a dark central hub.
        context.fill(cx - 1, cy - radius + 8, cx + 1, cy - 30, 0xFFFF8291);
        context.fill(cx - 1, cy + 30, cx + 1, cy + radius - 8, 0xFFFF8291);
        drawDisk(context, cx, cy, 29, 0xFF170B11, 0xFF170B11);
        drawDisk(context, cx, cy, 25, 0xFF32101C, 0xFF32101C);

        context.drawCenteredTextWithShadow(textRenderer, "ВЫБОР СПОСОБНОСТИ", cx, cy - radius - 30, 0xFFFF7589);
        context.drawCenteredTextWithShadow(textRenderer, "G", cx, cy - 5, 0xFFFFA6B1);
        context.drawCenteredTextWithShadow(textRenderer, "ОТПУСТИ", cx, cy + 7, 0xFFCFAAB2);

        int leftX = cx - radius / 2;
        int rightX = cx + radius / 2;
        context.drawCenteredTextWithShadow(textRenderer, "КРОВАВЫЙ", leftX, cy - 13, 0xFFFFE4E9);
        context.drawCenteredTextWithShadow(textRenderer, "ЗАЛП", leftX, cy + 1, 0xFFFFA6B4);
        context.drawCenteredTextWithShadow(textRenderer, "КРОВАВАЯ", rightX, cy - 13, 0xFFFFE4E9);
        context.drawCenteredTextWithShadow(textRenderer, "ВОЛНА", rightX, cy + 1, 0xFFFFA6B4);

        String detail = selectedMode == BloodConvergenceItem.MODE_GLOBS
                ? "Веер пульсирующих кровавых сгустков"
                : "Широкая волна крови перед игроком";
        context.drawCenteredTextWithShadow(textRenderer, detail, cx, cy + radius + 20, 0xFFE8D2D8);
        context.drawCenteredTextWithShadow(textRenderer,
                "Наведи мышь на левую или правую половину • отпусти G",
                cx, cy + radius + 34, 0xFFAA9299);

        // Cursor-direction indicator, kept outside the central hub.
        if (hasMoved) {
            int markerX = selectedMode == BloodConvergenceItem.MODE_GLOBS ? cx - radius + 20 : cx + radius - 20;
            context.fill(markerX - 3, cy - 3, markerX + 4, cy + 4, 0xFFFFE0E5);
        }
    }

    private void drawDisk(DrawContext context, int cx, int cy, int radius, int leftColor, int rightColor) {
        int r2 = radius * radius;
        for (int dy = -radius; dy <= radius; dy++) {
            int half = (int)Math.sqrt(r2 - dy * dy);
            int y = cy + dy;
            if (half > 0) {
                context.fill(cx - half, y, cx, y + 1, leftColor);
                context.fill(cx, y, cx + half + 1, y + 1, rightColor);
            }
        }
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        super.mouseMoved(mouseX, mouseY);
        double dx = mouseX - width / 2.0;
        double dy = mouseY - height / 2.0;
        if (Math.sqrt(dx * dx + dy * dy) > 31.0) {
            hasMoved = true;
            selectedMode = dx < 0
                    ? BloodConvergenceItem.MODE_GLOBS
                    : BloodConvergenceItem.MODE_WAVE;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount != 0) {
            selectedMode = selectedMode == BloodConvergenceItem.MODE_GLOBS
                    ? BloodConvergenceItem.MODE_WAVE : BloodConvergenceItem.MODE_GLOBS;
            hasMoved = true;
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