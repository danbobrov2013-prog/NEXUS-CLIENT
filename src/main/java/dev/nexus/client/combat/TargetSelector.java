package dev.nexus.client.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class TargetSelector {
    public enum TargetSort { DISTANCE, HEALTH, ANGLE }

    private final Set<UUID> friendUuids = new HashSet<>();
    private boolean includePlayers = true;
    private boolean includeMobs = true;

    public void addFriend(UUID uuid) { if (uuid != null) friendUuids.add(uuid); }
    public void removeFriend(UUID uuid) { if (uuid != null) friendUuids.remove(uuid); }
    public void clearFriends() { friendUuids.clear(); }
    public boolean isIncludePlayers() { return includePlayers; }
    public void setIncludePlayers(boolean v) { includePlayers = v; }
    public boolean isIncludeMobs() { return includeMobs; }
    public void setIncludeMobs(boolean v) { includeMobs = v; }

    public LivingEntity findTarget(Minecraft mc, float range, float fov, TargetSort sort) {
        List<LivingEntity> list = findTargets(mc, range, fov, sort, 1, e -> true);
        return list.isEmpty() ? null : list.get(0);
    }

    public List<LivingEntity> findTargets(
            Minecraft mc, float range, float fov, TargetSort sort,
            int maxCount, Predicate<LivingEntity> extraFilter
    ) {
        List<LivingEntity> result = new ArrayList<>();
        if (mc == null || mc.player == null || mc.level == null || range <= 0.0F || maxCount <= 0) {
            return result;
        }

        float maxRange = range;
        float halfFov = Mth.clamp(fov, 0.0F, 360.0F) * 0.5F;
        Vec3 eyePosition = mc.player.getEyePosition();
        Vec3 look = mc.player.getViewVector(1.0F).normalize();

        List<LivingEntity> candidates = new ArrayList<>(
                mc.level.getEntitiesOfClass(
                        LivingEntity.class,
                        mc.player.getBoundingBox().inflate(maxRange),
                        entity -> {
                            if (entity == null || entity == mc.player) return false;
                            if (!entity.isAlive() || entity.getHealth() <= 0.0F) return false;
                            if (entity instanceof ArmorStand) return false;
                            boolean isPlayer = entity instanceof Player;
                            if (isPlayer && ((Player) entity).isSpectator()) return false;
                            if (isPlayer && !includePlayers) return false;
                            if (!isPlayer && !includeMobs) return false;
                            if (isFriend(mc, entity)) return false;
                            if (!mc.player.hasLineOfSight(entity)) return false;
                            if (extraFilter != null && !extraFilter.test(entity)) return false;
                            return true;
                        }
                )
        );

        candidates.removeIf(entity -> {
            double distance = mc.player.distanceTo(entity);
            if (distance > maxRange) return true;
            Vec3 offset = entity.getEyePosition().subtract(eyePosition);
            double length = offset.length();
            if (length < 1.0E-6) return false;
            double dot = Mth.clamp(look.dot(offset.scale(1.0 / length)), -1.0, 1.0);
            double angle = Math.toDegrees(Math.acos(dot));
            return angle > halfFov;
        });

        TargetSort selectedSort = sort == null ? TargetSort.DISTANCE : sort;
        Comparator<LivingEntity> comparator = switch (selectedSort) {
            case HEALTH -> Comparator.comparingDouble(LivingEntity::getHealth);
            case ANGLE -> Comparator.comparingDouble(entity -> getAngle(mc, entity));
            case DISTANCE -> Comparator.comparingDouble(mc.player::distanceTo);
        };
        candidates.sort(comparator);

        for (int i = 0; i < candidates.size() && i < maxCount; i++) {
            result.add(candidates.get(i));
        }
        return result;
    }

    private boolean isFriend(Minecraft mc, LivingEntity entity) {
        return friendUuids.contains(entity.getUUID()) || mc.player.isAlliedTo(entity);
    }

    private double getAngle(Minecraft mc, LivingEntity entity) {
        Vec3 look = mc.player.getViewVector(1.0F).normalize();
        Vec3 offset = entity.getEyePosition().subtract(mc.player.getEyePosition());
        double length = offset.length();
        if (length < 1.0E-6) return 0.0;
        double dot = Mth.clamp(look.dot(offset.scale(1.0 / length)), -1.0, 1.0);
        return Math.toDegrees(Math.acos(dot));
    }
}
