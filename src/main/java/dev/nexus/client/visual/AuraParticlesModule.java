package dev.nexus.client.visual;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;

public class AuraParticlesModule {
    private boolean enabled = false;
    private String particleName = "END_ROD";
    private float radius = 0.9F;
    private float height = 0.1F;
    private int count = 6;
    private float speed = 2.0F; // радиан/сек
    private double angle = 0.0;

    public void onTick(Minecraft mc, float dt) {
        if (!enabled || mc == null || mc.player == null || mc.level == null) return;

        Player p = mc.player;
        angle += speed * dt;
        if (angle > Math.PI * 2) angle -= Math.PI * 2;

        ParticleOptions particle = resolveParticle();

        for (int i = 0; i < count; i++) {
            double a = angle + (Math.PI * 2 / count) * i;
            double x = p.getX() + Math.cos(a) * radius;
            double y = p.getY() + height;
            double z = p.getZ() + Math.sin(a) * radius;
            mc.level.addParticle(particle, x, y, z, 0.0, 0.0, 0.0);
        }
    }

    private ParticleOptions resolveParticle() {
        return switch (particleName) {
            case "FLAME" -> ParticleTypes.FLAME;
            case "HEART" -> ParticleTypes.HEART;
            case "NOTE" -> ParticleTypes.NOTE;
            case "PORTAL" -> ParticleTypes.PORTAL;
            case "SOUL_FIRE_FLAME" -> ParticleTypes.SOUL_FIRE_FLAME;
            default -> ParticleTypes.END_ROD;
        };
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean v) { this.enabled = v; }
    public void toggle() { setEnabled(!enabled); }

    public String getParticleName() { return particleName; }
    public void setParticleName(String v) { this.particleName = v; }

    public float getRadius() { return radius; }
    public void setRadius(float v) { this.radius = Math.max(0.3F, Math.min(3.0F, v)); }

    public float getHeight() { return height; }
    public void setHeight(float v) { this.height = v; }

    public int getCount() { return count; }
    public void setCount(int v) { this.count = Math.max(2, Math.min(16, v)); }

    public float getSpeed() { return speed; }
    public void setSpeed(float v) { this.speed = Math.max(0.1F, Math.min(10.0F, v)); }
}
