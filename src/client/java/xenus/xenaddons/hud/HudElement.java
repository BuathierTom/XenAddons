package xenus.xenaddons.hud;

import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class HudElement {
    public static final float CENTER = Float.NaN;
    public static final float MIN_SCALE = 0.5f;
    public static final float MAX_SCALE = 6.0f;

    @FunctionalInterface
    public interface Renderer {
        Size render(GuiGraphicsExtractor context, boolean example);
    }

    public record Size(float width, float height) {
        public static final Size NONE = new Size(0.0f, 0.0f);
    }

    private final String name;
    private final Renderer renderer;
    private BooleanSupplier enabled;
    private BooleanSupplier visible = () -> true;
    private boolean centered;
    private boolean guiDefaults;
    private boolean followingDefaults = true;
    private float defaultX = 20.0f;
    private float defaultY = 20.0f;
    private float defaultScale = 1.0f;
    private float x = defaultX;
    private float y = defaultY;
    private float scale = defaultScale;
    private float width;
    private float height;

    public HudElement(String name, BooleanSupplier enabled, Renderer renderer) {
        this.name = name;
        this.enabled = enabled;
        this.renderer = renderer;
    }

    public HudElement enabledWhen(BooleanSupplier enabled) {
        this.enabled = enabled;
        return this;
    }

    public HudElement visibleWhen(BooleanSupplier visible) {
        this.visible = visible;
        return this;
    }

    public HudElement centered() {
        this.centered = true;
        return this;
    }

    public HudElement defaults(float x, float y, float scale) {
        this.defaultX = x;
        this.defaultY = y;
        this.defaultScale = scale;
        reset();
        return this;
    }

    public HudElement guiDefaults(float x, float y, float scale) {
        this.guiDefaults = true;
        return defaults(x, y, scale);
    }

    public boolean hasGuiDefaults() {
        return guiDefaults;
    }

    public boolean followsGuiDefaults() {
        return guiDefaults && followingDefaults;
    }

    public String name() {
        return name;
    }

    public boolean isEnabled() {
        return enabled.getAsBoolean();
    }

    public boolean shouldDraw() {
        return visible.getAsBoolean();
    }

    public boolean isCentered() {
        return centered;
    }

    public float x() {
        if (followsGuiDefaults()) return HudResolution.toVirtual(defaultX);
        return Float.isNaN(x) ? HudResolution.width() / 2.0f : x;
    }

    public float y() {
        if (followsGuiDefaults()) return HudResolution.toVirtual(defaultY);
        return Float.isNaN(y) ? HudResolution.height() / 2.0f : y;
    }

    public float scale() {
        if (followsGuiDefaults()) return Math.clamp(defaultScale / HudResolution.scale(), MIN_SCALE, MAX_SCALE);
        return scale;
    }

    public float scaledWidth() {
        return width * scale();
    }

    public float scaledHeight() {
        return height * scale();
    }

    public float left() {
        return centered ? x() - scaledWidth() / 2.0f : x();
    }

    public float top() {
        return y();
    }

    public boolean hasStoredX() {
        return !Float.isNaN(x);
    }

    public boolean hasStoredY() {
        return !Float.isNaN(y);
    }

    public void setPosition(float x, float y) {
        leaveGuiDefaults();
        this.x = x;
        this.y = y;
    }

    public void setScale(float scale) {
        leaveGuiDefaults();
        this.scale = Math.clamp(scale, MIN_SCALE, MAX_SCALE);
    }

    public void reset() {
        x = defaultX;
        y = defaultY;
        scale = defaultScale;
        followingDefaults = true;
    }

    private void leaveGuiDefaults() {
        if (!followsGuiDefaults()) return;

        float resolvedX = x();
        float resolvedY = y();
        float resolvedScale = scale();
        followingDefaults = false;
        x = resolvedX;
        y = resolvedY;
        scale = resolvedScale;
    }

    public boolean contains(float mouseX, float mouseY) {
        float left = left();
        float top = top();
        return mouseX >= left && mouseX <= left + Math.max(1.0f, scaledWidth())
            && mouseY >= top && mouseY <= top + Math.max(1.0f, scaledHeight());
    }

    public void render(GuiGraphicsExtractor context, boolean example) {
        context.pose().pushMatrix();
        float scale = scale();
        context.pose().translate(x(), y());
        context.pose().scale(scale, scale);
        Size size = renderer.render(context, example);
        context.pose().popMatrix();
        width = size.width();
        height = size.height();
    }
}
