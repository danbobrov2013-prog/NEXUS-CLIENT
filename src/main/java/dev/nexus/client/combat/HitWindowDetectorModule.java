package dev.nexus.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class HitWindowDetectorModule {
    private boolean enabled = false;
    private float maxAngleDeg = 4.0F;
    private float maxDistance = 4.0F;
    private LivingEntity lastTarget;

    public void onTick(Minecraft mc) {
        if (!enabled || mc == null || mc.player == null || mc.level == null || mc.screen != null) {
            lastTarget = null;
            return;
        }

        Vec3 eye = mc.player.getEyePosition();
        Vec3 look = mc.player.getViewVector(1.0F).normalize();
        double cosLimit = Math.cos(Math.toRadians(Mth.clamp(maxAngleDeg, 1.0F, 15.0F)));

        List<LivingEntity> list = mc.level.getEntitiesOfClass(
                LivingEntity.class,
                mc.player.getBoundingBox().inflate(maxDistance),
                e -> e != null && e != mc.player
                        && !(e instanceof ArmorStand)
                        && !(e instanceof Player && e == mc.player)
                        && e.isAlive()
                        && e.getHealth() > 0.0F
                        && mc.player.distanceTo(e) <= maxDistance
        );

        LivingEntity best = null;
        double bestDot = cosLimit;

        for (LivingEntity e : list) {
            Vec3 to = e.getEyePosition().subtract(eye);
            double len = to.length();
            if (len < 1.0E-6) continue;
            double dot = look.dot(to.scale(1.0 / len));
            if (dot > bestDot) {
                bestDot = dot;
                best = e;
            }
        }
        lastTarget = best;
    }

    public LivingEntity getLastTarget() { return lastTarget; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean v) { this.enabled = v; if (!v) lastTarget = null; }
    public void toggle() { setEnabled(!enabled); }
    public float getMaxAngleDeg() { return maxAngleDeg; }
    public void setMaxAngleDeg(float v) { this.maxAngleDeg = Mth.clamp(v, 1.0F, 15.0F); }
    public float getMaxDistance() { return maxDistance; }
    public void setMaxDistance(float v) { this.maxDistance = Mth.clamp(v, 3.0F, 6.0F); }
}
