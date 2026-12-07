package com.synota.core.client;

import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DistantPlayerClientHelperTest {

    @Test
    void proxyScalePreservesExactPerspectiveProjectionAndAvoidsFarClip() {
        double depthFar = 768.0; // 12-chunk vanilla render distance -> zFar = 768
        double proxyDist = DistantPlayerClientHelper.computeProxyDistance(depthFar);
        assertTrue(proxyDist > 192.0 && proxyDist < depthFar,
                "Proxy distance must lie outside vanilla chunks and safely inside zFar: " + proxyDist);

        // Close/mid-range player inside proxyDist renders natively at scale 1.0
        assertEquals(1.0, DistantPlayerClientHelper.computeProxyScale(120.0, depthFar), 1e-9);
        assertEquals(1.0, DistantPlayerClientHelper.computeProxyScale(500.0, depthFar), 1e-9);

        // Friend 1,200 blocks away across a valley
        double dx = 960.0;
        double dy = 45.0;
        double dz = 720.0; // dist = sqrt(960^2 + 45^2 + 720^2) ~= 1200.84
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double scale = DistantPlayerClientHelper.computeProxyScale(dist, depthFar);
        assertTrue(scale > 0.0 && scale < 1.0);

        double px = dx * scale;
        double py = dy * scale;
        double pz = dz * scale;
        double proxyLen = Math.sqrt(px * px + py * py + pz * pz);
        assertEquals(proxyDist, proxyLen, 1e-6, "Proxy vector must land exactly at proxyDist inside zFar");

        // Verify perspective ratios (x/z, y/z) are sub-pixel invariant
        assertEquals(dx / dz, px / pz, 1e-12);
        assertEquals(dy / dz, py / pz, 1e-12);

        // Verify angular height of a 1.8-block player is identical
        double trueAngularHeight = 1.8 / dist;
        double proxyAngularHeight = (1.8 * scale) / proxyLen;
        assertEquals(trueAngularHeight, proxyAngularHeight, 1e-12);
    }

    @Test
    void proxyAabbScalingMapsEntityBoundsIntoViewConeInsideFarPlane() {
        double camX = 100.0, camY = 70.0, camZ = -200.0;
        double targetX = camX + 1200.0, targetY = camY + 30.0, targetZ = camZ;
        AABB aabb = new AABB(targetX - 0.8, targetY - 0.5, targetZ - 0.8, targetX + 0.8, targetY + 2.3, targetZ + 0.8);

        double scale = DistantPlayerClientHelper.computeProxyScale(1200.0, 512.0); // 8-chunk zFar = 512
        AABB scaled = DistantPlayerClientHelper.scaleAabbTowardCamera(aabb, camX, camY, camZ, scale);

        double maxDistFromCam = scaled.maxX - camX;
        assertTrue(maxDistFromCam < 512.0, "Scaled proxy AABB must stay inside 8-chunk zFar=512: " + maxDistFromCam);
        assertEquals((targetY - camY) / (targetX - camX),
                (((scaled.minY + scaled.maxY) * 0.5 - 0.9 * scale) - camY) / (((scaled.minX + scaled.maxX) * 0.5) - camX),
                1e-6);
    }
}
