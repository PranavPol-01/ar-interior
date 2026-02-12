package com.example.arinterior;

import android.util.Log;

import com.google.ar.core.Anchor;
import com.google.ar.core.HitResult;
import com.google.ar.core.Pose;

import io.github.sceneview.ar.ARSceneView;

/**
 * Tool for measuring distances between two tapped points on a surface.
 */
public class MeasurementTool {

    private static final String TAG = "MeasurementTool";

    private boolean measuring = false;
    private Pose firstPoint = null;
    private Pose secondPoint = null;
    private float lastMeasurement = -1f;

    private MeasurementListener listener;

    public interface MeasurementListener {
        void onFirstPointSet(Pose point);

        void onMeasurementComplete(Pose start, Pose end, float distanceMeters);

        void onMeasurementReset();
    }

    public MeasurementTool(MeasurementListener listener) {
        this.listener = listener;
    }

    public boolean isMeasuring() {
        return measuring;
    }

    public void setMeasuring(boolean measuring) {
        this.measuring = measuring;
        if (!measuring) {
            reset();
        }
    }

    public void toggle() {
        measuring = !measuring;
        if (!measuring) {
            reset();
        }
    }

    /**
     * Process a hit result for measurement.
     * First tap sets point A, second tap sets point B and calculates distance.
     */
    public void processHit(HitResult hitResult) {
        if (!measuring)
            return;

        Pose hitPose = hitResult.getHitPose();

        if (firstPoint == null) {
            firstPoint = hitPose;
            Log.d(TAG, "First measurement point set");
            if (listener != null) {
                listener.onFirstPointSet(hitPose);
            }
        } else {
            secondPoint = hitPose;
            lastMeasurement = Utils.calculateDistance(firstPoint, secondPoint);
            Log.d(TAG, "Measurement: " + lastMeasurement + "m");

            if (listener != null) {
                listener.onMeasurementComplete(firstPoint, secondPoint, lastMeasurement);
            }

            // Reset for next measurement
            firstPoint = null;
            secondPoint = null;
        }
    }

    /**
     * Reset the measurement state.
     */
    public void reset() {
        firstPoint = null;
        secondPoint = null;
        lastMeasurement = -1f;
        if (listener != null) {
            listener.onMeasurementReset();
        }
    }

    public float getLastMeasurement() {
        return lastMeasurement;
    }

    /**
     * Format distance for display.
     */
    public static String formatDistance(float meters) {
        if (meters < 1.0f) {
            return String.format("%.0f cm", meters * 100);
        }
        return String.format("%.2f m", meters);
    }
}
