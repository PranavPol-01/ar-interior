package com.example.arinterior;

import dev.romainguy.kotlin.math.Float3;

import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.ar.core.Anchor;
import com.google.ar.core.Config;
import com.google.ar.core.Frame;
import com.google.ar.core.HitResult;
import com.google.ar.core.Plane;
import com.google.ar.core.Pose;
import com.google.ar.core.Session;
import com.google.ar.core.TrackingState;

import java.nio.Buffer;
import java.util.List;

import io.github.sceneview.ar.ARSceneView;
import io.github.sceneview.ar.node.AnchorNode;
import io.github.sceneview.node.ModelNode;

import kotlin.jvm.functions.Function1;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "ARInterior";

    // AR
    private ARSceneView sceneView;
    private Frame latestFrame;

    // Managers
    private FurnitureManager furnitureManager;
    private UndoRedoManager undoRedoManager;
    private WallDetector wallDetector;
    private MeasurementTool measurementTool;

    // State
    private String currentModel = null;
    private FurnitureManager.PlacedObject selectedObject = null;

    // Mode: "place", "measure", "delete"
    private String currentMode = "place";

    // UI
    private TextView statusText;
    private TextView measurementText;
    private HorizontalScrollView materialPalette;
    private View editControls; // Container for Done button and Slider
    private View placementReticle;
    private android.widget.SeekBar rotationSlider;
    private Button btnUndo, btnRedo, btnDelete, btnMeasure, btnWalls, btnAI, btnExport, btnDone;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Initialize UI
        statusText = findViewById(R.id.statusText);
        measurementText = findViewById(R.id.measurementText);
        materialPalette = findViewById(R.id.materialPalette);
        rotationSlider = findViewById(R.id.rotationSlider);
        editControls = findViewById(R.id.editControls);
        btnDone = findViewById(R.id.btnDone);
        placementReticle = findViewById(R.id.placementReticle);

        btnDone.setOnClickListener(v -> {
            // "Done" button clicked -> Deselect and hide UI
            selectedObject = null;
            editControls.setVisibility(View.GONE);
            materialPalette.setVisibility(View.GONE);
            statusText.setText("Select an object to edit or choose new furniture");
        });

        // Rotation slider listener
        rotationSlider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar seekBar, int progress, boolean fromUser) {
                try {
                    if (selectedObject != null && selectedObject.modelNode != null) {
                        // Rotate around Y axis (up)
                        // SceneView uses degrees for rotation. We assume X/Z are 0 (flat on floor).
                        selectedObject.modelNode.setRotation(new Float3(0.0f, (float) progress, 0.0f));
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error rotating object", e);
                }
            }

            @Override
            public void onStartTrackingTouch(android.widget.SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(android.widget.SeekBar seekBar) {
            }
        });

        // AR SceneView
        sceneView = findViewById(R.id.sceneView);
        sceneView.setLifecycle(getLifecycle());
        sceneView.getPlaneRenderer().setEnabled(true);

        // Configure AR session - HORIZONTAL ONLY for floor placement
        sceneView.configureSession((session, config) -> {
            config.setPlaneFindingMode(Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL);
            config.setLightEstimationMode(Config.LightEstimationMode.ENVIRONMENTAL_HDR); // Revert to HDR for PBR
                                                                                         // materials
            config.setInstantPlacementMode(Config.InstantPlacementMode.LOCAL_Y_UP);
            config.setFocusMode(Config.FocusMode.AUTO);
            return null;
        });

        // Store latest frame for hit testing
        sceneView.setOnSessionUpdated((session, frame) -> {
            latestFrame = frame;

            // Throttle reticle updates to avoid RESOURCE_EXHAUSTED (run every ~15 frames)
            if (frame.getTimestamp() % 15 != 0)
                return kotlin.Unit.INSTANCE;

            // Check if any planes are detected to guide user
            if (currentMode.equals("place") && currentModel != null && selectedObject == null) {
                boolean hasPlanes = !session.getAllTrackables(Plane.class).isEmpty();
                if (!hasPlanes) {
                    // Update status text periodically or just ensure it says scan
                    // We can't update UI on every frame comfortably, but setting text is cheap if
                    // string matches
                    String scanText = "Move device side-to-side to scan floor...";
                    if (!statusText.getText().toString().equals(scanText)) {
                        statusText.setText(scanText);
                    }
                    if (placementReticle != null) {
                        placementReticle.setBackgroundColor(android.graphics.Color.RED);
                        placementReticle.setAlpha(0.5f);
                    }
                } else {
                    // Planes exist, check if center hits a plane
                    if (sceneView.getWidth() > 0) {
                        float x = sceneView.getWidth() / 2f;
                        float y = sceneView.getHeight() / 2f;
                        List<HitResult> hits = frame.hitTest(x, y);
                        boolean hitPlane = false;
                        for (HitResult hit : hits) {
                            if (hit.getTrackable() instanceof Plane
                                    && ((Plane) hit.getTrackable()).getType() == Plane.Type.HORIZONTAL_UPWARD_FACING) {
                                hitPlane = true;
                                break;
                            }
                        }

                        if (placementReticle != null) {
                            if (hitPlane) {
                                placementReticle.setBackgroundColor(android.graphics.Color.GREEN);
                                placementReticle.setAlpha(1.0f);
                                if (statusText.getText().toString().contains("scan floor")) {
                                    statusText.setText("Tap floor to place " + (currentModel.contains("table") ? "Table"
                                            : currentModel.contains("Chair") ? "Chair" : "Sofa"));
                                }
                            } else {
                                placementReticle.setBackgroundColor(android.graphics.Color.WHITE);
                                placementReticle.setAlpha(0.5f);
                            }
                        }
                    }
                }
            }

            // Update wall detector if enabled
            if (wallDetector != null && wallDetector.isEnabled()) {
                wallDetector.detectWalls(session);
            }
            return kotlin.Unit.INSTANCE;
        });

        // Initialize managers
        furnitureManager = new FurnitureManager(sceneView, this);
        undoRedoManager = new UndoRedoManager();
        wallDetector = new WallDetector();

        measurementTool = new MeasurementTool(new MeasurementTool.MeasurementListener() {
            @Override
            public void onFirstPointSet(Pose point) {
                runOnUiThread(() -> {
                    measurementText.setVisibility(View.VISIBLE);
                    measurementText.setText("Tap second point...");
                });
            }

            @Override
            public void onMeasurementComplete(Pose start, Pose end, float distanceMeters) {
                String formatted = MeasurementTool.formatDistance(distanceMeters);
                runOnUiThread(() -> {
                    measurementText.setVisibility(View.VISIBLE);
                    measurementText.setText("Distance: " + formatted);
                    statusText.setText("Tap to measure again or switch mode");
                });
            }

            @Override
            public void onMeasurementReset() {
                runOnUiThread(() -> measurementText.setVisibility(View.GONE));
            }
        });

        // Undo/redo listener
        undoRedoManager.setChangeListener((canUndo, canRedo) -> runOnUiThread(() -> {
            btnUndo.setEnabled(canUndo);
            btnRedo.setEnabled(canRedo);
            btnUndo.setAlpha(canUndo ? 1.0f : 0.4f);
            btnRedo.setAlpha(canRedo ? 1.0f : 0.4f);
        }));

        setupButtons();
        setupTouchListener();
    }

    private void setupButtons() {
        // Furniture selection
        Button btnTable = findViewById(R.id.btnDrawTable);
        Button btnChair = findViewById(R.id.btnChair);
        Button btnSofa = findViewById(R.id.btnSofa);

        btnTable.setOnClickListener(v -> selectModel("table.glb", "Table"));
        btnChair.setOnClickListener(v -> selectModel("Chair.glb", "Chair"));
        btnSofa.setOnClickListener(v -> selectModel("sofa.glb", "Sofa"));

        // Top bar actions
        btnUndo = findViewById(R.id.btnUndo);
        btnRedo = findViewById(R.id.btnRedo);
        btnDelete = findViewById(R.id.btnDelete);
        btnMeasure = findViewById(R.id.btnMeasure);
        btnWalls = findViewById(R.id.btnWalls);
        btnAI = findViewById(R.id.btnAI);
        btnExport = findViewById(R.id.btnExport);

        btnUndo.setEnabled(false);
        btnUndo.setAlpha(0.4f);
        btnRedo.setEnabled(false);
        btnRedo.setAlpha(0.4f);

        btnUndo.setOnClickListener(v -> {
            if (undoRedoManager.undo()) {
                Toast.makeText(this, "Undone", Toast.LENGTH_SHORT).show();
            }
        });

        btnRedo.setOnClickListener(v -> {
            if (undoRedoManager.redo()) {
                Toast.makeText(this, "Redone", Toast.LENGTH_SHORT).show();
            }
        });

        btnDelete.setOnClickListener(v -> {
            if (currentMode.equals("delete")) {
                setMode("place");
            } else {
                setMode("delete");
            }
        });

        btnMeasure.setOnClickListener(v -> {
            if (currentMode.equals("measure")) {
                setMode("place");
            } else {
                setMode("measure");
            }
        });

        btnWalls.setOnClickListener(v -> {
            wallDetector.toggle();
            if (wallDetector.isEnabled()) {
                btnWalls.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF336699));
                Session session = sceneView.getSession();
                if (session != null) {
                    wallDetector.detectWalls(session);
                    showWallInfo();
                }
            } else {
                btnWalls.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF555555));
                Toast.makeText(this, "Wall detection OFF", Toast.LENGTH_SHORT).show();
            }
        });

        btnAI.setOnClickListener(v -> showAISuggestion());
        btnExport.setOnClickListener(v -> exportLayout());

        // Material buttons
        findViewById(R.id.matWood).setOnClickListener(v -> applyMaterial(MaterialManager.COLOR_WOOD, "Wood"));
        findViewById(R.id.matWhite).setOnClickListener(v -> applyMaterial(MaterialManager.COLOR_WHITE, "White"));
        findViewById(R.id.matGray).setOnClickListener(v -> applyMaterial(MaterialManager.COLOR_GRAY, "Gray"));
        findViewById(R.id.matBlue).setOnClickListener(v -> applyMaterial(MaterialManager.COLOR_BLUE, "Blue"));
        findViewById(R.id.matRed).setOnClickListener(v -> applyMaterial(MaterialManager.COLOR_RED, "Red"));
        findViewById(R.id.matGreen).setOnClickListener(v -> applyMaterial(MaterialManager.COLOR_GREEN, "Green"));
    }

    private void selectModel(String modelFile, String displayName) {
        currentModel = modelFile;
        setMode("place");
        statusText.setText(displayName + " selected — tap floor to place");
        materialPalette.setVisibility(View.GONE);
        editControls.setVisibility(View.GONE);

        // If we were editing an object, deselect it
        selectedObject = null;
    }

    private void setMode(String mode) {
        currentMode = mode;
        measurementTool.setMeasuring(false);
        measurementText.setVisibility(View.GONE);

        // Hide object-specific UI when changing modes (unless placing)
        if (!mode.equals("place")) {
            editControls.setVisibility(View.GONE);
            materialPalette.setVisibility(View.GONE);
            selectedObject = null;
            if (placementReticle != null)
                placementReticle.setVisibility(View.GONE);
        } else {
            if (placementReticle != null)
                placementReticle.setVisibility(View.VISIBLE);
        }

        // Reset button highlights
        btnDelete.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFCC3333));
        btnMeasure.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF555555));

        switch (mode) {
            case "place":
                statusText.setText(currentModel != null ? "Tap floor to place" : "Select furniture below");
                break;
            case "delete":
                statusText.setText("Tap on a placed object to delete it");
                btnDelete.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFFF4444));
                currentModel = null;
                break;
            case "measure":
                statusText.setText("Tap two points on floor to measure");
                btnMeasure.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF336699));
                measurementTool.setMeasuring(true);
                currentModel = null;
                break;
        }
    }

    private void setupTouchListener() {
        sceneView.setOnTouchListener((view, event) -> {

            // Handle Dragging (Moving) Selected Object
            if (event.getAction() == MotionEvent.ACTION_MOVE && selectedObject != null && currentMode.equals("place")) {
                // Throttle detection to avoid log spam and performance hit
                // Only check every 5th event or similar?
                // Or just do it. The log "No point hit" happens if we drag OFF the plane.
                // We can check if point is on plane using performHitTest.

                HitResult hit = performHitTest(event);
                if (hit != null) {
                    // ... existing move logic
                    Pose pose = hit.getHitPose();
                    Anchor newAnchor = hit.createAnchor();
                    moveSelectedObject(newAnchor);
                }
                return true;
            }

            if (event.getAction() != MotionEvent.ACTION_DOWN)
                return false;

            HitResult hit = performHitTest(event);
            if (hit == null) {
                // ... (existing feedback)
                return true;
            }

            switch (currentMode) {
                case "place":
                    // If we have a selected object, we might be moving it (start of drag)
                    // OR we might want to select a DIFFERENT object.

                    // Try to finding an object at tap
                    FurnitureManager.PlacedObject tappedObj = findObjectAt(hit);

                    if (tappedObj != null) {
                        // Select the tapped object
                        selectObject(tappedObj);
                    } else if (currentModel != null) {
                        // Place NEW object if no object tapped and we have a model selected
                        placeFurniture(hit);
                    } else {
                        // Tapped floor with no model selected -> Deselect current if any
                        if (selectedObject != null) {
                            // Optional: Move selected object here?
                            // User asked to "allow to move". Usually drag.
                            // Tap to move is also possible ("Teleport").
                            // Let's stick to Drag for move.
                            // Tap on empty space just deselects?
                            // Or maybe "Done" button is the ONLY way to deselect?
                            // User said "then on click remove...". Implicitly confirm.
                        }
                    }
                    break;
                case "delete":
                    deleteNearestObject(hit);
                    break;
                case "measure":
                    measurementTool.processHit(hit);
                    break;
            }
            return true; // Consume event
        });
    }

    private FurnitureManager.PlacedObject findObjectAt(HitResult hit) {
        Pose tapPose = hit.getHitPose();
        for (FurnitureManager.PlacedObject obj : furnitureManager.getPlacedObjects()) {
            Pose objPose = obj.getPose();
            if (objPose != null && Utils.calculateDistance(tapPose, objPose) < 0.5f) { // 0.5m radius
                return obj;
            }
        }
        return null;
    }

    private void selectObject(FurnitureManager.PlacedObject obj) {
        selectedObject = obj;
        currentModel = null; // Clear new placement model so we don't place extra

        editControls.setVisibility(View.VISIBLE);
        materialPalette.setVisibility(View.VISIBLE);
        // Set slider to current rotation?
        // Rotation is stored in ModelNode.
        // float yRot = obj.modelNode.getRotation().y;
        // rotationSlider.setProgress((int) yRot);
        statusText.setText("Editing " + obj.modelFile + " — Drag to move, Slide to rotate");
    }

    private void moveSelectedObject(Anchor newAnchor) {
        if (selectedObject == null)
            return;

        // Helper in FurnitureManager to move?
        // We need to detach old anchorNode and attach logic
        furnitureManager.moveObject(selectedObject, newAnchor);
    }

    /**
     * Hit test filtering to ONLY horizontal upward-facing planes (floor).
     */
    /**
     * Hit test with priority: Plane > Instant Placement > Feature Point.
     */
    private HitResult performHitTest(MotionEvent event) {
        Frame frame = latestFrame;
        if (frame == null || frame.getCamera().getTrackingState() != TrackingState.TRACKING)
            return null;

        try {
            List<HitResult> hits = frame.hitTest(event);

            // 1. Priority: Tracked Horizontal Floor Planets
            for (HitResult hit : hits) {
                if (hit.getTrackable() instanceof Plane) {
                    Plane plane = (Plane) hit.getTrackable();
                    if (plane.getTrackingState() == TrackingState.TRACKING
                            && plane.getType() == Plane.Type.HORIZONTAL_UPWARD_FACING) {
                        return hit;
                    }
                }
            }

            // 2. Priority: Instant Placement Points (if enabled)
            for (HitResult hit : hits) {
                if (hit.getTrackable() instanceof com.google.ar.core.InstantPlacementPoint) {
                    return hit;
                }
            }

            // 3. Priority: Feature Points (depth points) - acting as fall-back
            // Only if we are not strictly filtering for floor
            for (HitResult hit : hits) {
                if (hit.getTrackable() instanceof com.google.ar.core.Point) {
                    com.google.ar.core.Point point = (com.google.ar.core.Point) hit.getTrackable();
                    if (point
                            .getOrientationMode() == com.google.ar.core.Point.OrientationMode.ESTIMATED_SURFACE_NORMAL) {
                        // Check if the hit pose normal is pointing up (roughly vertical)
                        // The Y-axis of the hit pose represents the surface normal
                        Pose pose = hit.getHitPose();
                        float[] q = new float[4];

                        // Get rotation quaternion (x, y, z, w)
                        pose.getRotationQuaternion(q, 0);

                        // Calculate the Y component of the up vector (local Y-axis (0,1,0) rotated by
                        // q)
                        // up_y = 1 - 2(x^2 + z^2)
                        float upY = 1.0f - 2.0f * (q[0] * q[0] + q[2] * q[2]);

                        // If upY is close to 1, it's a floor. If close to 0, it's a wall.
                        // Relaxed threshold to 0.5f to accept more surface normals as "floor-like"
                        if (Math.abs(upY) > 0.5f) {
                            return hit;
                        }
                    }
                }
            }

        } catch (Exception e) {
            Log.e(TAG, "Hit test failed", e);
        }
        return null;
    }

    private void placeFurniture(HitResult hit) {
        Anchor anchor = hit.createAnchor();
        FurnitureManager.PlacedObject placed = furnitureManager.placeModel(anchor, currentModel, 0.5f);

        if (placed != null) {
            selectObject(placed);
            rotationSlider.setProgress(0);

            // Single placement: clear current model so user has to select again
            currentModel = null;

            // Register undo action
            final FurnitureManager.PlacedObject obj = placed;
            undoRedoManager.executeAction(new UndoRedoManager.Action() {
                @Override
                public void execute() {
                    // Already placed — re-add if previously undone
                    if (!furnitureManager.getPlacedObjects().contains(obj)) {
                        furnitureManager.reAddObject(obj);
                    }
                }

                @Override
                public void undo() {
                    furnitureManager.removeObject(obj);
                }

                @Override
                public String getDescription() {
                    return "Place " + obj.modelFile;
                }
            });

            Toast.makeText(this, "Placed! Rotate or select another object.", Toast.LENGTH_SHORT).show();
            statusText.setText("Object placed (" + furnitureManager.getPlacedCount() + " total) — Select next item");
        } else {
            Toast.makeText(this, "Failed to place model", Toast.LENGTH_SHORT).show();
        }
    }

    private void deleteNearestObject(HitResult hit) {
        Pose tapPose = hit.getHitPose();
        FurnitureManager.PlacedObject nearest = null;
        float minDist = Float.MAX_VALUE;

        for (FurnitureManager.PlacedObject obj : furnitureManager.getPlacedObjects()) {
            Pose objPose = obj.getPose();
            if (objPose != null) {
                float dist = Utils.calculateDistance(tapPose, objPose);
                if (dist < minDist && dist < 1.0f) {
                    minDist = dist;
                    nearest = obj;
                }
            }
        }

        if (nearest != null) {
            final FurnitureManager.PlacedObject toDelete = nearest;
            furnitureManager.removeObject(toDelete);

            // Hide selection UI if we deleted the selected object
            if (selectedObject == toDelete) {
                selectedObject = null;
                materialPalette.setVisibility(View.GONE);
                editControls.setVisibility(View.GONE);
            }

            // Register undo action for deletion
            undoRedoManager.executeAction(new UndoRedoManager.Action() {
                @Override
                public void execute() {
                    // Already removed — re-remove if redo
                    if (furnitureManager.getPlacedObjects().contains(toDelete)) {
                        furnitureManager.removeObject(toDelete);
                    }
                }

                @Override
                public void undo() {
                    furnitureManager.reAddObject(toDelete);
                }

                @Override
                public String getDescription() {
                    return "Delete " + toDelete.modelFile;
                }
            });

            Toast.makeText(this, "Deleted!", Toast.LENGTH_SHORT).show();
            statusText.setText(furnitureManager.getPlacedCount() + " objects remaining");
        } else {
            Toast.makeText(this, "No object found near tap", Toast.LENGTH_SHORT).show();
        }
    }

    private void applyMaterial(float[] color, String name) {
        try {
            // 1. Validate 'selectedObject' is still tracked by manager (not a zombie)
            if (selectedObject != null) {
                if (!furnitureManager.getPlacedObjects().contains(selectedObject)) {
                    selectedObject = null; // It was deleted/invalid
                    editControls.setVisibility(View.GONE);
                    materialPalette.setVisibility(View.GONE);
                    Toast.makeText(this, "Object invalid (deselected)", Toast.LENGTH_SHORT).show();
                    return;
                }
            }

            if (selectedObject != null && selectedObject.modelNode != null) {
                // Double check if node is attached to scene (has parent)
                if (selectedObject.modelNode.getParent() == null) {
                    Toast.makeText(this, "Object detached from scene", Toast.LENGTH_SHORT).show();
                    return;
                }
                MaterialManager.applyColor(selectedObject.modelNode, color);
                selectedObject.materialColor = name;
                Toast.makeText(this, name + " material applied", Toast.LENGTH_SHORT).show();
            } else {
                // Apply to last placed if no selection
                List<FurnitureManager.PlacedObject> objects = furnitureManager.getPlacedObjects();
                if (objects != null && !objects.isEmpty()) {
                    FurnitureManager.PlacedObject last = objects.get(objects.size() - 1);
                    if (last != null && last.modelNode != null) {
                        MaterialManager.applyColor(last.modelNode, color);
                        last.materialColor = name;
                        Toast.makeText(this, name + " applied to last object", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    Toast.makeText(this, "Place an object first", Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error applying material", e);
            Toast.makeText(this, "Failed to apply material", Toast.LENGTH_SHORT).show();
        }
    }

    private void showWallInfo() {
        String summary = wallDetector.getWallSummary();
        new AlertDialog.Builder(this)
                .setTitle("🧱 Wall Detection")
                .setMessage(summary)
                .setPositiveButton("OK", null)
                .show();
    }

    private void showAISuggestion() {
        Session session = sceneView.getSession();
        if (session == null) {
            Toast.makeText(this, "AR session not ready", Toast.LENGTH_SHORT).show();
            return;
        }

        float[] roomSize = wallDetector.estimateRoomSize(session);
        RoomSuggestionEngine.RoomSuggestion suggestion = RoomSuggestionEngine.suggestLayout(roomSize[0], roomSize[1]);

        String msg = RoomSuggestionEngine.formatSuggestion(suggestion);
        msg += "\n\nDetected floor area: " + String.format("%.1f", roomSize[0]) + "m × "
                + String.format("%.1f", roomSize[1]) + "m";

        final RoomSuggestionEngine.RoomSuggestion finalSuggestion = suggestion;

        new AlertDialog.Builder(this)
                .setTitle("🤖 AI Room Suggestion")
                .setMessage(msg)
                .setPositiveButton("Apply", (dialog, which) -> applyAISuggestion(finalSuggestion))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void applyAISuggestion(RoomSuggestionEngine.RoomSuggestion suggestion) {
        Session session = sceneView.getSession();
        if (session == null || suggestion.items.isEmpty())
            return;

        // Find the center of the largest floor plane
        Pose floorCenter = null;
        float maxArea = 0;

        try {
            for (Plane plane : session.getAllTrackables(Plane.class)) {
                if (plane.getTrackingState() == TrackingState.TRACKING
                        && plane.getType() == Plane.Type.HORIZONTAL_UPWARD_FACING) {
                    float area = plane.getExtentX() * plane.getExtentZ();
                    if (area > maxArea) {
                        maxArea = area;
                        floorCenter = plane.getCenterPose();
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error finding floor", e);
        }

        if (floorCenter == null) {
            Toast.makeText(this, "No floor detected", Toast.LENGTH_SHORT).show();
            return;
        }

        int placed = 0;
        for (RoomSuggestionEngine.FurnitureSuggestion item : suggestion.items) {
            float[] t = floorCenter.getTranslation();
            Pose offsetPose = new Pose(
                    new float[] { t[0] + item.offsetX, t[1], t[2] + item.offsetZ },
                    floorCenter.getRotationQuaternion());

            try {
                Anchor anchor = session.createAnchor(offsetPose);
                FurnitureManager.PlacedObject obj = furnitureManager.placeModel(anchor, item.modelFile, 0.5f);
                if (obj != null)
                    placed++;
            } catch (Exception e) {
                Log.e(TAG, "Failed to place suggested item: " + item.displayName, e);
            }
        }

        Toast.makeText(this, "Placed " + placed + " suggested items!", Toast.LENGTH_SHORT).show();
        statusText.setText(furnitureManager.getPlacedCount() + " objects total");
    }

    private void exportLayout() {
        List<LayoutExporter.ExportableObject> objects = furnitureManager.getExportableObjects();
        if (objects.isEmpty()) {
            Toast.makeText(this, "No objects to export", Toast.LENGTH_SHORT).show();
            return;
        }

        String json = LayoutExporter.toJSON(objects);

        new AlertDialog.Builder(this)
                .setTitle("📤 Export Layout")
                .setMessage("Export " + objects.size() + " objects?\n\nSave to Downloads or Share?")
                .setPositiveButton("Save", (dialog, which) -> {
                    Uri uri = LayoutExporter.saveToFile(this, json);
                    if (uri != null) {
                        Toast.makeText(this, "Saved to Downloads!", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(this, "Save failed", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Share", (dialog, which) -> LayoutExporter.shareJSON(this, json))
                .setNegativeButton("Cancel", null)
                .show();
    }
}
