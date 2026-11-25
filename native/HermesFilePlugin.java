package pe.hermes.app;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.util.Base64;

import androidx.activity.result.ActivityResult;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

@CapacitorPlugin(name = "HermesFile")
public class HermesFilePlugin extends Plugin {

    /** Texto seleccionado en otra app (menú «Hermes» o Compartir), a la espera de que la web lo lea. */
    public static volatile String pendiente = null;

    @PluginMethod
    public void textoPendiente(PluginCall call) {
        JSObject out = new JSObject();
        String t = pendiente;
        pendiente = null;
        out.put("texto", t == null ? "" : t);
        call.resolve(out);
    }

    /** Abre el selector del sistema y guarda el permiso de lectura de forma permanente. */
    @PluginMethod
    public void pick(PluginCall call) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/pdf", "application/epub+zip"});
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(call, intent, "pickResult");
    }

    @ActivityCallback
    private void pickResult(PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (result.getResultCode() != Activity.RESULT_OK
                || result.getData() == null
                || result.getData().getData() == null) {
            call.reject("cancelado");
            return;
        }
        Uri uri = result.getData().getData();
        try {
            getContext().getContentResolver()
                    .takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
        }
        JSObject out = new JSObject();
        out.put("uri", uri.toString());
        out.put("name", nameOf(uri));
        call.resolve(out);
    }

    /** Lee el archivo por su dirección guardada y lo devuelve en base64. */
    @PluginMethod
    public void read(PluginCall call) {
        String s = call.getString("uri");
        if (s == null) {
            call.reject("sin uri");
            return;
        }
        Uri uri = Uri.parse(s);
        try (InputStream in = getContext().getContentResolver().openInputStream(uri);
             ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            if (in == null) {
                call.reject("sin acceso");
                return;
            }
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                bytes.write(buf, 0, n);
            }
            JSObject out = new JSObject();
            out.put("data", Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP));
            out.put("name", nameOf(uri));
            call.resolve(out);
        } catch (Exception e) {
            call.reject("sin acceso: " + e.getMessage());
        }
    }

    /** Guarda un archivo (Excel, respaldo) en Descargas/Hermes. */
    @PluginMethod
    public void save(PluginCall call) {
        String name = call.getString("name");
        String mime = call.getString("mime", "application/octet-stream");
        String data = call.getString("data");
        if (name == null || data == null) {
            call.reject("faltan datos");
            return;
        }
        try {
            byte[] bytes = Base64.decode(data, Base64.DEFAULT);
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                values.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Hermes");
                Uri target = getContext().getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (target == null) {
                    call.reject("no se pudo crear el archivo");
                    return;
                }
                try (OutputStream os = getContext().getContentResolver().openOutputStream(target)) {
                    if (os == null) {
                        call.reject("no se pudo escribir");
                        return;
                    }
                    os.write(bytes);
                }
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Hermes");
                dir.mkdirs();
                try (FileOutputStream os = new FileOutputStream(new File(dir, name))) {
                    os.write(bytes);
                }
            }
            JSObject out = new JSObject();
            out.put("path", "Descargas/Hermes");
            call.resolve(out);
        } catch (Exception e) {
            call.reject("no se pudo guardar: " + e.getMessage());
        }
    }

    private String nameOf(Uri uri) {
        String name = "libro";
        try (Cursor c = getContext().getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) name = c.getString(i);
            }
        } catch (Exception ignored) {
        }
        return name;
    }
}
