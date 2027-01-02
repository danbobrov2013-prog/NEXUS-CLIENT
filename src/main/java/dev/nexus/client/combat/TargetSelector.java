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
    private boolean requireLineOfSight = true;

    public void addFriend(UUID uuid) { if (uuid != null) friendUuids.add(uuid); }
    public void removeFriend(UUID uuid) { if (uuid != null) friendUuids.remove(uuid); }
    public void clearFriends() { friendUuids.clear(); }

    public boolean isIncludePlayers() { return includePlayers; }
    public void setIncludePlayers(boolean value) { includePlayers = value; }
    public boolean isIncludeMobs() { return includeMobs; }
    public void setIncludeMobs(boolean value) { includeMobs = value; }
    public boolean isRequireLineOfSight() { return requireLineOfSight; }
    public void setRequireLineOfSight(boolean value) { requireLineOfSight = value; }

    public void resetSettings() {
        includePlayers = true;
        includeMobs = true;
        requireLineOfSight = true;
        friendUuids.clear();
    }

    public LivingEntity findTarget(
            Minecraft mc, float range, float fov, TargetSort sort
    ) {
        List<LivingEntity> found = findTargets(mc, range, fov, sort, 1, entity -> true);
        return found.isEmpty() ? null : found.get(0);
    }

    public List<LivingEntity> findTargets(
            Minecraft mc,
            float range,
            float fov,
            TargetSort sort,
            int maxCount,
            Predicate<LivingEntity> extraFilter
    ) {
        List<LivingEntity> result = new ArrayList<>();
        if (mc == null || mc.player == null || mc.level == null
                || !Float.isFinite(range) || range <= 0.0F || maxCount <= 0) {
            return result;
        }

        float safeRange = Mth.clamp(range, 1.0F, 16.0F);
        float halfFov = Mth.clamp(fov, 0.0F, 180.0F) * 0.5F;
        Vec3 eyePosition = mc.player.getEyePosition();
        Vec3 look = mc.player.getViewVector(1.0F).normalize();

        List<LivingEntity> candidates = new ArrayList<>(
                mc.level.getEntitiesOfClass(
                        LivingEntity.class,
                        mc.player.getBoundingBox().inflate(safeRange),
                        entity -> {
                            if (entity == null || entity == mc.player) return false;
                            if (!entity.isAlive() || entity.getHealth() <= 0.0F) return false;
                            if (entity instanceof ArmorStand) return false;

                            boolean playerTarget = entity instanceof Player;
                            if (playerTarget && !includePlayers) return false;
                            if (!playerTarget && !includeMobs) return false;
                            if (playerTarget && entity instanceof Player player
                                    && (player.isSpectator() || player.isCreative())) {
                                return false;
                            }
                            if (friendUuids.contains(entity.getUUID())
                                    || mc.player.isAlliedTo(entity)) return false;
                            if (requireLineOfSight && !mc.player.hasLineOfSight(entity)) {
                                return false;
                            }
                            return extraFilter == null || extraFilter.test(entity);
                        }
                )
        );

        candidates.removeIf(entity -> {
            if (mc.player.distanceTo(entity) > safeRange) return true;
            Vec3 offset = entity.getBoundingBox().getCenter().subtract(eyePosition);
            double length = offset.length();
            if (length < 1.0E-6) return false;
            double dot = Mth.clamp(look.dot(offset.scale(1.0 / length)), -1.0, 1.0);
            double angle = Math.toDegrees(Math.acos(dot));
            return angle > halfFov;
        });

        TargetSort selectedSort = sort == null ? TargetSort.DISTANCE : sort;
        Comparator<LivingEntity> comparator = switch (selectedSort) {
            case HEALTH -> Comparator
                    .comparingDouble((LivingEntity entity) ->
                            entity.getHealth() / Math.max(1.0F, entity.getMaxHealth()))
                    .thenComparingDouble(mc.player::distanceTo);
            case ANGLE -> Comparator
                    .comparingDouble((LivingEntity entity) -> getAngle(mc, entity))
                    .thenComparingDouble(mc.player::distanceTo);
            case DISTANCE -> Comparator
                    .comparingDouble(mc.player::distanceTo)
                    .thenComparingDouble(entity -> getAngle(mc, entity));
        };
        candidates.sort(comparator);

        int limit = Math.min(maxCount, candidates.size());
        for (int i = 0; i < limit; i++) {
            result.add(candidates.get(i));
        }
        return result;
    }

    private double getAngle(Minecraft mc, LivingEntity entity) {
        Vec3 look = mc.player.getViewVector(1.0F).normalize();
        Vec3 offset = entity.getBoundingBox().getCenter()
                .subtract(mc.player.getEyePosition());
        double length = offset.length();
        if (length < 1.0E-6) return 0.0;
        double dot = Mth.clamp(look.dot(offset.scale(1.0 / length)), -1.0, 1.0);
        return Math.toDegrees(Math.acos(dot));
    }
}
