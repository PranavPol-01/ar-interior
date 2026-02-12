package com.example.arinterior;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Exports placed furniture layout as JSON and screenshots.
 */
public class LayoutExporter {

    private static final String TAG = "LayoutExporter";

    /**
     * Represents a placed object for export.
     */
    public static class ExportableObject {
        public String modelFile;
        public float posX, posY, posZ;
        public float rotX, rotY, rotZ, rotW;
        public float scale;
        public String materialColor;

        public ExportableObject(String modelFile,
                float posX, float posY, float posZ,
                float rotX, float rotY, float rotZ, float rotW,
                float scale, String materialColor) {
            this.modelFile = modelFile;
            this.posX = posX;
            this.posY = posY;
            this.posZ = posZ;
            this.rotX = rotX;
            this.rotY = rotY;
            this.rotZ = rotZ;
            this.rotW = rotW;
            this.scale = scale;
            this.materialColor = materialColor;
        }
    }

    /**
     * Export objects to JSON string.
     */
    public static String toJSON(List<ExportableObject> objects) {
        try {
            JSONObject root = new JSONObject();
            root.put("appName", "AR Interior");
            root.put("exportDate", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()));
            root.put("objectCount", objects.size());

            JSONArray arr = new JSONArray();
            for (ExportableObject obj : objects) {
                JSONObject item = new JSONObject();
                item.put("model", obj.modelFile);

                JSONObject pos = new JSONObject();
                pos.put("x", obj.posX);
                pos.put("y", obj.posY);
                pos.put("z", obj.posZ);
                item.put("position", pos);

                JSONObject rot = new JSONObject();
                rot.put("x", obj.rotX);
                rot.put("y", obj.rotY);
                rot.put("z", obj.rotZ);
                rot.put("w", obj.rotW);
                item.put("rotation", rot);

                item.put("scale", obj.scale);
                item.put("material", obj.materialColor);
                arr.put(item);
            }
            root.put("objects", arr);
            return root.toString(2);
        } catch (Exception e) {
            Log.e(TAG, "JSON export failed", e);
            return "{}";
        }
    }

    /**
     * Save JSON to a file in the Downloads folder.
     * 
     * @return The file URI, or null on failure.
     */
    public static Uri saveToFile(Context context, String jsonContent) {
        try {
            String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            String fileName = "ar_interior_layout_" + timestamp + ".json";

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, "application/json");
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);

                Uri uri = context.getContentResolver().insert(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri != null) {
                    OutputStream os = context.getContentResolver().openOutputStream(uri);
                    if (os != null) {
                        os.write(jsonContent.getBytes());
                        os.close();
                    }
                    return uri;
                }
            } else {
                File downloads = Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_DOWNLOADS);
                File file = new File(downloads, fileName);
                FileOutputStream fos = new FileOutputStream(file);
                fos.write(jsonContent.getBytes());
                fos.close();
                return Uri.fromFile(file);
            }
        } catch (Exception e) {
            Log.e(TAG, "File save failed", e);
        }
        return null;
    }

    /**
     * Share the exported JSON via share intent.
     */
    public static void shareJSON(Context context, String jsonContent) {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "AR Interior Layout Export");
        shareIntent.putExtra(Intent.EXTRA_TEXT, jsonContent);
        context.startActivity(Intent.createChooser(shareIntent, "Share Layout"));
    }

    /**
     * Take a screenshot of the provided view.
     */
    public static Bitmap captureScreenshot(View view) {
        try {
            view.setDrawingCacheEnabled(true);
            Bitmap bitmap = Bitmap.createBitmap(view.getDrawingCache());
            view.setDrawingCacheEnabled(false);
            return bitmap;
        } catch (Exception e) {
            Log.e(TAG, "Screenshot capture failed", e);
            return null;
        }
    }
}
