package dev.nexus.client.visual;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;

public class JumpEffectModule {
    private boolean enabled = false;
    private boolean onLand = true;

    private boolean wasOnGround = true;

    public void onTick(Minecraft mc, float dt) {
        if (!enabled || mc == null || mc.player == null || mc.level == null) return;

        Player p = mc.player;
        boolean onGround = p.onGround();

        // прыжок
        if (wasOnGround && !onGround) {
            spawnRing(mc, p, ParticleTypes.CLOUD, 8, 0.4, 0.05);
        }
        // приземление
        if (onLand && !wasOnGround && onGround) {
            spawnRing(mc, p, ParticleTypes.POOF, 12, 0.6, 0.05);
        }

        wasOnGround = onGround;
    }

    private void spawnRing(Minecraft mc, Player p, net.minecraft.core.particles.SimpleParticleType type,
                           int count, double radius, double yOffset) {
        for (int i = 0; i < count; i++) {
            double a = (Math.PI * 2 / count) * i;
            double x = p.getX() + Math.cos(a) * radius;
            double y = p.getY() + yOffset;
            double z = p.getZ() + Math.sin(a) * radius;
            mc.level.addParticle(type, x, y, z, 0.0, 0.02, 0.0);
        }
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean v) { this.enabled = v; }
    public void toggle() { setEnabled(!enabled); }

    public boolean isOnLand() { return onLand; }
    public void setOnLand(boolean v) { this.onLand = v; }
}
