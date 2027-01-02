package dev.nexus.client.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public class SpiderModule {
    private boolean enabled = false;
    private boolean autoMode = true;
    private String mode = "Vanilla"; // Vanilla / Polar / Vulcan / Matrix

    private float vanillaSpeed = 0.30F;
    private float polarJump = 0.55F;
    private float vulcanBoost = 0.36F;
    private float matrixSpeed = 0.42F;
    private int matrixEveryNTicks = 4;
    private int vulcanWait = 2;

    private int vulcanTick = 0;
    private int matrixTick = 0;

    public void onTick(Minecraft mc, float dt) {
        if (!enabled || mc == null || mc.player == null) return;
        if (mc.screen != null) return;

        Player p = mc.player;
        if (p.isSpectator() || p.isInWater() || p.isFallFlying()) return;
        if (!p.horizontalCollision) return;

        String active = resolveMode();
        Vec3 motion = p.getDeltaMovement();

        switch (active) {
            case "Polar":
                p.setDeltaMovement(motion.x, polarJump, motion.z);
                p.fallDistance = 0.0F;
                break;

            case "Vulcan":
                vulcanTick++;
                if (vulcanTick <= vulcanWait) {
                    p.setDeltaMovement(motion.x, 0.0, motion.z);
                } else if (vulcanTick <= vulcanWait + 2) {
                    p.setDeltaMovement(motion.x, vulcanBoost, motion.z);
                } else if (vulcanTick <= vulcanWait + 4) {
                    p.setDeltaMovement(motion.x, 0.0, motion.z);
                } else {
                    vulcanTick = 0;
                }
                p.fallDistance = 0.0F;
                break;

            case "Matrix":
                matrixTick++;
                if (matrixTick % Math.max(1, matrixEveryNTicks) == 0) {
                    p.setDeltaMovement(motion.x, matrixSpeed, motion.z);
                } else {
                    p.setDeltaMovement(motion.x, 0.0, motion.z);
                }
                p.fallDistance = 0.0F;
                break;

            default: // Vanilla
                p.setDeltaMovement(motion.x, vanillaSpeed, motion.z);
                p.fallDistance = 0.0F;
                break;
        }
    }

    private String resolveMode() {
        if (autoMode) {
            String auto = ServerProfileManager.get().getSpiderMode();
            return auto == null ? "Vanilla" : auto;
        }
        return mode;
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean v) {
        this.enabled = v;
        if (!v) { vulcanTick = 0; matrixTick = 0; }
    }
    public void toggle() { setEnabled(!enabled); }

    public boolean isAutoMode() { return autoMode; }
    public void setAutoMode(boolean v) { this.autoMode = v; }

    public String getMode() { return mode; }
    public void setMode(String v) { this.mode = v; vulcanTick = 0; matrixTick = 0; }

    public float getVanillaSpeed() { return vanillaSpeed; }
    public void setVanillaSpeed(float v) { this.vanillaSpeed = clamp(v, 0.05F, 0.80F); }

    public float getPolarJump() { return polarJump; }
    public void setPolarJump(float v) { this.polarJump = clamp(v, 0.42F, 0.60F); }

    public float getVulcanBoost() { return vulcanBoost; }
    public void setVulcanBoost(float v) { this.vulcanBoost = clamp(v, 0.20F, 0.50F); }

    public float getMatrixSpeed() { return matrixSpeed; }
    public void setMatrixSpeed(float v) { this.matrixSpeed = clamp(v, 0.10F, 0.60F); }

    public int getMatrixEveryNTicks() { return matrixEveryNTicks; }
    public void setMatrixEveryNTicks(int v) { this.matrixEveryNTicks = clampInt(v, 1, 10); }

    public int getVulcanWait() { return vulcanWait; }
    public void setVulcanWait(int v) { this.vulcanWait = clampInt(v, 1, 4); }

    // Compatibility methods used by NexusClient and ClickGUI.
    public void loadSettings() { }
    public void saveSettings() { }

    public float getClimbSpeed() { return getVanillaSpeed(); }
    public void setClimbSpeed(float value) { setVanillaSpeed(value); }

    public void resetSettings() {
        setAutoMode(true);
        setMode("Vanilla");
        setVanillaSpeed(0.30F);
        setPolarJump(0.55F);
        setVulcanBoost(0.36F);
        setMatrixSpeed(0.42F);
        setMatrixEveryNTicks(4);
        setVulcanWait(2);
        saveSettings();
    }

    private static float clamp(float v, float min, float max) { return Math.max(min, Math.min(max, v)); }
    private static int clampInt(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }
}
