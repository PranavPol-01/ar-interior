package com.example.arinterior;

import android.util.Log;

import com.google.ar.core.Plane;
import com.google.ar.core.Pose;
import com.google.ar.core.Session;
import com.google.ar.core.TrackingState;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Detects vertical planes (walls) and calculates room boundaries.
 */
public class WallDetector {

    private static final String TAG = "WallDetector";

    private boolean enabled = false;
    private List<WallInfo> detectedWalls = new ArrayList<>();

    public static class WallInfo {
        public Pose centerPose;
        public float width;
        public float height;
        public Plane plane;

        public WallInfo(Plane plane) {
            this.plane = plane;
            this.centerPose = plane.getCenterPose();
            this.width = plane.getExtentX();
            this.height = plane.getExtentZ();
        }

        @Override
        public String toString() {
            return String.format("Wall: %.1fm x %.1fm", width, height);
        }
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void toggle() {
        this.enabled = !this.enabled;
    }

    /**
     * Analyze the current session frame for vertical planes.
     * Call this from onSessionUpdated.
     */
    public List<WallInfo> detectWalls(Session session) {
        detectedWalls.clear();

        if (!enabled || session == null)
            return detectedWalls;

        try {
            Collection<Plane> allPlanes = session.getAllTrackables(Plane.class);
            for (Plane plane : allPlanes) {
                if (plane.getTrackingState() == TrackingState.TRACKING
                        && plane.getType() == Plane.Type.VERTICAL) {
                    detectedWalls.add(new WallInfo(plane));
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Wall detection failed", e);
        }

        return detectedWalls;
    }

    /**
     * Get info about detected walls for UI display.
     */
    public String getWallSummary() {
        if (detectedWalls.isEmpty()) {
            return "No walls detected. Point camera at walls.";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(detectedWalls.size()).append(" wall(s) detected:\n");
        for (int i = 0; i < detectedWalls.size(); i++) {
            sb.append("  Wall ").append(i + 1).append(": ").append(detectedWalls.get(i).toString()).append("\n");
        }
        return sb.toString();
    }

    /**
     * Estimate room dimensions from detected floor and wall planes.
     */
    public float[] estimateRoomSize(Session session) {
        if (session == null)
            return new float[] { 0, 0 };

        float maxX = 0, maxZ = 0;

        try {
            Collection<Plane> allPlanes = session.getAllTrackables(Plane.class);
            for (Plane plane : allPlanes) {
                if (plane.getTrackingState() == TrackingState.TRACKING
                        && plane.getType() == Plane.Type.HORIZONTAL_UPWARD_FACING) {
                    float extX = plane.getExtentX();
                    float extZ = plane.getExtentZ();
                    if (extX > maxX)
                        maxX = extX;
                    if (extZ > maxZ)
                        maxZ = extZ;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Room size estimation failed", e);
        }

        return new float[] { maxX, maxZ };
    }

    public List<WallInfo> getDetectedWalls() {
        return detectedWalls;
    }
}
