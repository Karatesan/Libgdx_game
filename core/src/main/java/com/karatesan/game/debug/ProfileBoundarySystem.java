package com.karatesan.game.debug;

import com.badlogic.ashley.core.EntitySystem;

/**
 * Lightweight zero-GC Ashley boundary probe that records elapsed nanoseconds since the previous mark.
 */
public final class ProfileBoundarySystem extends EntitySystem {

    private final int bucketIndex;

    public ProfileBoundarySystem(String bucketName) {
        this.bucketIndex = FrameProfiler.registerBucket(bucketName);
    }

    @Override
    public void update(float deltaTime) {
        FrameProfiler.mark(bucketIndex);
    }
}
