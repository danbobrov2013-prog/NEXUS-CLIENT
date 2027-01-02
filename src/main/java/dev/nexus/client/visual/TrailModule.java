package dev.nexus.client.visual;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public class TrailModule {
    private boolean enabled = false;
    private String particleName = "FLAME";
    private int intervalMs = 50;
    private long lastSpawn = 0L;
    private static final double MOVE_EPS = 0.05;

    public void onTick(Minecraft mc, float dt) {
        if (!enabled || mc == null || mc.player == null || mc.level == null) return;

        Player p = mc.player;
        long now = System.currentTimeMillis();
        if (now - lastSpawn < intervalMs) return;

        Vec3 delta = p.getDeltaMovement();
        if (delta.lengthSqr() < MOVE_EPS) return;

        ParticleOptions particle = resolveParticle();
        double x = p.getX();
        double y = p.getY() + 0.1;
        double z = p.getZ();

        mc.level.addParticle(particle, x, y, z, 0.0, 0.0, 0.0);
        lastSpawn = now;
    }

    private ParticleOptions resolveParticle() {
        return switch (particleName) {
            case "HEART" -> ParticleTypes.HEART;
            case "NOTE" -> ParticleTypes.NOTE;
            case "ENCHANT" -> ParticleTypes.ENCHANT;
            case "END_ROD" -> ParticleTypes.END_ROD;
            case "SOUL_FIRE_FLAME" -> ParticleTypes.SOUL_FIRE_FLAME;
            case "PORTAL" -> ParticleTypes.PORTAL;
            default -> ParticleTypes.FLAME;
        };
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean v) { this.enabled = v; }
    public void toggle() { setEnabled(!enabled); }

    public String getParticleName() { return particleName; }
    public void setParticleName(String v) { this.particleName = v; }

    public int getIntervalMs() { return intervalMs; }
    public void setIntervalMs(int v) { this.intervalMs = Math.max(10, Math.min(500, v)); }
}
