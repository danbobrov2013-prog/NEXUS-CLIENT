package dev.nexus.client.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/**
 * NoClip — отключает клиентские коллизии (noPhysics = true).
 *
 * На серверах без античита: проходишь сквозь блоки.
 * На серверах с античитом (Grim/Vulcan/Matrix): сервер откатывает позицию.
 * Для серверов нужен MixinNoClip (см. отдельный файл), иначе смысла мало.
 */
public class NoClipModule {
    private boolean enabled = false;
    private boolean autoMode = true;
    private String mode = "Client"; // Client / Mixin / Off

    private float speed = 1.0F;
    private float verticalBoost = 0.0F;
    private boolean resetFall = true;

    private Boolean previousNoPhysics = null;

    public void onTick(Minecraft mc, float dt) {
        if (!enabled || mc == null || mc.player == null) return;

        Player p = mc.player;
        String active = resolveMode();

        if ("Off".equals(active)) return;

        if (previousNoPhysics == null) {
            previousNoPhysics = p.noPhysics;
        }

        p.noPhysics = true;
        p.setOnGround(false);
        if (resetFall) p.fallDistance = 0.0F;

        var m = p.getDeltaMovement();
        if (speed != 1.0F) {
            p.setDeltaMovement(m.x * speed, m.y, m.z * speed);
        }
        if (verticalBoost != 0.0F) {
            var m2 = p.getDeltaMovement();
            p.setDeltaMovement(m2.x, m2.y + verticalBoost, m2.z);
        }
    }

    public void onDisable() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.player != null && previousNoPhysics != null) {
            mc.player.noPhysics = previousNoPhysics;
        }
        previousNoPhysics = null;
    }

    private String resolveMode() {
        if (autoMode) {
            String auto = ServerProfileManager.get().getNoClipMode();
            return auto == null ? "Client" : auto;
        }
        return mode;
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean v) {
        this.enabled = v;
        if (!v) onDisable();
    }
    public void toggle() { setEnabled(!enabled); }

    public boolean isAutoMode() { return autoMode; }
    public void setAutoMode(boolean v) { this.autoMode = v; }

    public String getMode() { return mode; }
    public void setMode(String v) { this.mode = v; }

    public float getSpeed() { return speed; }
    public void setSpeed(float v) { this.speed = clamp(v, 0.1F, 5.0F); }

    public float getVerticalBoost() { return verticalBoost; }
    public void setVerticalBoost(float v) { this.verticalBoost = clamp(v, -0.5F, 0.5F); }

    public boolean isResetFall() { return resetFall; }
    public void setResetFall(boolean v) { this.resetFall = v; }

    // Compatibility methods used by NexusClient and ClickGUI.
    public void loadSettings() { }
    public void saveSettings() { }

    public void resetSettings() {
        setAutoMode(true);
        setMode("Client");
        setSpeed(1.0F);
        setVerticalBoost(0.0F);
        setResetFall(true);
        saveSettings();
    }

    private static float clamp(float v, float min, float max) { return Math.max(min, Math.min(max, v)); }
}
