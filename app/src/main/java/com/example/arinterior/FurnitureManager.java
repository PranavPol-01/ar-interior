package com.example.arinterior;

import android.content.Context;
import android.util.Log;

import com.google.ar.core.Anchor;
import com.google.ar.core.Pose;

import java.nio.Buffer;
import java.util.ArrayList;
import java.util.List;

import io.github.sceneview.ar.ARSceneView;
import io.github.sceneview.ar.node.AnchorNode;
import io.github.sceneview.node.ModelNode;

import kotlin.jvm.functions.Function1;

/**
 * Manages placed furniture models in the AR scene.
 * Tracks metadata for undo/redo, delete, export.
 */
public class FurnitureManager {

    private static final String TAG = "FurnitureManager";

    private ARSceneView sceneView;
    private Context context;
    private List<PlacedObject> placedObjects = new ArrayList<>();

    /**
     * Metadata for a placed object.
     */
    public static class PlacedObject {
        public AnchorNode anchorNode;
        public ModelNode modelNode;
        public String modelFile;
        public float scale;
        public String materialColor;
        public Anchor anchor;

        public PlacedObject(AnchorNode anchorNode, ModelNode modelNode,
                String modelFile, float scale, Anchor anchor) {
            this.anchorNode = anchorNode;
            this.modelNode = modelNode;
            this.modelFile = modelFile;
            this.scale = scale;
            this.anchor = anchor;
            this.materialColor = "Default";
        }

        public Pose getPose() {
            if (anchor != null) {
                return anchor.getPose();
            }
            return null;
        }
    }

    public FurnitureManager(ARSceneView sceneView, Context context) {
        this.sceneView = sceneView;
        this.context = context;
    }

    /**
     * Place a 3D model at the given anchor.
     * 
     * @return The PlacedObject if successful, null otherwise.
     */
    public PlacedObject placeModel(Anchor anchor, String modelFile, float scaleToUnits) {
        try {
            AnchorNode anchorNode = new AnchorNode(sceneView.getEngine(), anchor, null, null, null, null);

            Function1<String, Buffer> resourceResolver = resourceFileName -> {
                String folder = modelFile.contains("/") ? modelFile.substring(0, modelFile.lastIndexOf('/') + 1) : "";
                try {
                    java.io.InputStream is = context.getAssets().open(folder + resourceFileName);
                    byte[] bytes = new byte[is.available()];
                    is.read(bytes);
                    is.close();
                    return java.nio.ByteBuffer.wrap(bytes);
                } catch (Exception e) {
                    Log.e(TAG, "Failed to resolve resource: " + resourceFileName, e);
                    return null;
                }
            };

            ModelNode modelNode = new ModelNode(
                    sceneView.getModelLoader().createModelInstance(modelFile, resourceResolver),
                    true,
                    scaleToUnits,
                    null);

            anchorNode.addChildNode(modelNode);
            sceneView.addChildNode(anchorNode);

            PlacedObject placed = new PlacedObject(anchorNode, modelNode, modelFile, scaleToUnits, anchor);
            placedObjects.add(placed);

            Log.d(TAG, "Model placed: " + modelFile + " (total: " + placedObjects.size() + ")");
            return placed;
        } catch (Exception e) {
            Log.e(TAG, "Failed to place model: " + modelFile, e);
            return null;
        }
    }

    /**
     * Remove a specific placed object from the scene.
     */
    public boolean removeObject(PlacedObject obj) {
        if (obj == null)
            return false;
        try {
            sceneView.removeChildNode(obj.anchorNode);
            placedObjects.remove(obj);
            Log.d(TAG, "Removed model: " + obj.modelFile);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to remove model", e);
            return false;
        }
    }

    /**
     * Remove the last placed object.
     * 
     * @return The removed PlacedObject, or null if none exist.
     */
    public PlacedObject removeLastPlaced() {
        if (placedObjects.isEmpty())
            return null;
        PlacedObject last = placedObjects.get(placedObjects.size() - 1);
        removeObject(last);
        return last;
    }

    /**
     * Re-add a previously removed object to the scene (for redo).
     */
    public boolean reAddObject(PlacedObject obj) {
        if (obj == null)
            return false;
        try {
            sceneView.addChildNode(obj.anchorNode);
            placedObjects.add(obj);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to re-add model", e);
            return false;
        }
    }

    /**
     * Clear all placed objects.
     */
    public void clearAll() {
        for (PlacedObject obj : new ArrayList<>(placedObjects)) {
            try {
                sceneView.removeChildNode(obj.anchorNode);
            } catch (Exception e) {
                Log.e(TAG, "Error clearing node", e);
            }
        }
        placedObjects.clear();
    }

    public List<PlacedObject> getPlacedObjects() {
        return placedObjects;
    }

    public int getPlacedCount() {
        return placedObjects.size();
    }

    /**
     * Build exportable objects list for LayoutExporter.
     */
    /**
     * Move an existing object to a new anchor position.
     */
    public void moveObject(PlacedObject obj, Anchor newAnchor) {
        if (obj == null || newAnchor == null)
            return;

        try {
            // Create a new AnchorNode for the new position
            AnchorNode newAnchorNode = new AnchorNode(sceneView.getEngine(), newAnchor, null, null, null, null);

            // Re-parent the model node to the new anchor node
            // Note: SceneView's Node can be re-parented by just adding it to new parent
            newAnchorNode.addChildNode(obj.modelNode);

            // Add new anchor node to scene
            sceneView.addChildNode(newAnchorNode);

            // Remove old anchor node from scene
            sceneView.removeChildNode(obj.anchorNode);

            // Update the object's metadata
            obj.anchorNode = newAnchorNode;
            obj.anchor = newAnchor;

            Log.d(TAG, "Moved model: " + obj.modelFile);
        } catch (Exception e) {
            Log.e(TAG, "Failed to move model", e);
        }
    }

    public List<LayoutExporter.ExportableObject> getExportableObjects() {
        List<LayoutExporter.ExportableObject> list = new ArrayList<>();
        for (PlacedObject obj : placedObjects) {
            Pose pose = obj.getPose();
            if (pose != null) {
                float[] t = pose.getTranslation();
                float[] r = pose.getRotationQuaternion();
                list.add(new LayoutExporter.ExportableObject(
                        obj.modelFile,
                        t[0], t[1], t[2],
                        r[0], r[1], r[2], r[3],
                        obj.scale,
                        obj.materialColor));
            }
        }
        return list;
    }
}
