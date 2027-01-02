package dev.nexus.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public interface HudElement {
    String getId();
    String getDisplayName();
    int getWidth(Minecraft mc);
    int getHeight(Minecraft mc);
    default void update(Minecraft mc) {}
    void render(GuiGraphicsExtractor gfx, Minecraft mc, int x, int y, float scale, float opacity);
    boolean isEnabled();
    void setEnabled(boolean enabled);
    int getX();
    int getY();
    void setX(int x);
    void setY(int y);
    float getScale();
    void setScale(float scale);
    float getOpacity();
    void setOpacity(float opacity);
}
