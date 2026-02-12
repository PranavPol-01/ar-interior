package com.example.arinterior;

import com.google.ar.core.Pose;

public class Utils {

    public static float calculateDistance(Pose p1, Pose p2) {
        float dx = p1.tx() - p2.tx();
        float dy = p1.ty() - p2.ty();
        float dz = p1.tz() - p2.tz();
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
