package dev.nexus.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;

public final class TriggerAttackModule {
    private boolean enabled = false;
    private int delayMs = 100;
    private long lastAttackMs = 0L;

    private HitWindowDetectorModule detector;

    public void onTick(Minecraft mc, HitWindowDetectorModule detector, float dt) {
        this.detector = detector;
        if (!enabled || mc == null || mc.player == null || mc.gameMode == null || mc.screen != null) {
            return;
        }
        if (detector == null) return;

        LivingEntity target = detector.getLastTarget();
        if (target == null || !target.isAlive()) return;
        if (!mc.player.getBoundingBox().intersects(target.getBoundingBox().inflate(0.3))) return;
        if (mc.player.getAttackStrengthScale(0.5F) < 0.95F) return;

        long now = System.currentTimeMillis();
        if (now - lastAttackMs < Math.max(50, delayMs)) return;

        mc.gameMode.attack(mc.player, target);
        mc.player.swing(InteractionHand.MAIN_HAND);
        lastAttackMs = now;
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean v) { this.enabled = v; }
    public void toggle() { setEnabled(!enabled); }
    public int getDelayMs() { return delayMs; }
    public void setDelayMs(int v) { this.delayMs = Math.max(50, Math.min(200, v)); }
}
