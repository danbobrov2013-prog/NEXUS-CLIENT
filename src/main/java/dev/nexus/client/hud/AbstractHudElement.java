package dev.nexus.client.hud;

public abstract class AbstractHudElement implements HudElement {
    private final String id;
    private final String displayName;
    private final int defaultX;
    private final int defaultY;
    private boolean enabled;
    private int x;
    private int y;
    private float scale = 1.0F;
    private float opacity = 1.0F;

    protected AbstractHudElement(String id, String displayName, boolean enabled, int x, int y) {
        this.id = id;
        this.displayName = displayName;
        this.enabled = enabled;
        this.x = x;
        this.y = y;
        this.defaultX = x;
        this.defaultY = y;
    }

    @Override public final String getId() { return id; }
    @Override public final String getDisplayName() { return displayName; }
    @Override public final boolean isEnabled() { return enabled; }
    @Override public final void setEnabled(boolean enabled) { this.enabled = enabled; }
    @Override public final int getX() { return x; }
    @Override public final int getY() { return y; }
    @Override public final void setX(int x) { this.x = Math.max(0, Math.min(10000, x)); }
    @Override public final void setY(int y) { this.y = Math.max(0, Math.min(10000, y)); }
    @Override public final float getScale() { return scale; }
    @Override public final void setScale(float scale) { this.scale = Math.max(0.5F, Math.min(2.0F, scale)); }
    @Override public final float getOpacity() { return opacity; }
    @Override public final void setOpacity(float opacity) { this.opacity = Math.max(0.2F, Math.min(1.0F, opacity)); }

    public final int defaultX() { return defaultX; }
    public final int defaultY() { return defaultY; }
    public final void resetToDefaults() {
        x = defaultX;
        y = defaultY;
        scale = 1.0F;
        opacity = 1.0F;
        enabled = id.equals("watermark") || id.equals("fps");
    }
}
