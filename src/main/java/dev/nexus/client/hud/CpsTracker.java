package dev.nexus.client.hud;

import net.minecraft.client.Minecraft;

import java.util.ArrayDeque;
import java.util.Deque;

public final class CpsTracker {
    public static final CpsTracker INSTANCE = new CpsTracker();
    private final Deque<Long> leftClicks = new ArrayDeque<>();
    private final Deque<Long> rightClicks = new ArrayDeque<>();
    private boolean leftWasDown;
    private boolean rightWasDown;
    private CpsTracker() {}

    public void tick(Minecraft mc) {
        if (mc.options == null) return;
        long now = System.currentTimeMillis();
        boolean left = mc.options.keyAttack.isDown();
        boolean right = mc.options.keyUse.isDown();
        if (left && !leftWasDown) leftClicks.addLast(now);
        if (right && !rightWasDown) rightClicks.addLast(now);
        leftWasDown = left;
        rightWasDown = right;
        trim(leftClicks, now);
        trim(rightClicks, now);
    }

    private void trim(Deque<Long> clicks, long now) {
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000L) clicks.removeFirst();
    }

    public int leftCps() {
        trim(leftClicks, System.currentTimeMillis());
        return leftClicks.size();
    }
    public int rightCps() {
        trim(rightClicks, System.currentTimeMillis());
        return rightClicks.size();
    }
}
