package pe.hermes.app;

import android.content.Intent;
import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(HermesFilePlugin.class);
        super.onCreate(savedInstanceState);
        try {
            // Evita que el tamaño de letra del sistema agrande el texto seleccionable del PDF
            getBridge().getWebView().getSettings().setTextZoom(100);
        } catch (Exception ignored) {
        }
        manejar(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        manejar(intent);
    }

    /** Texto seleccionado en otra app: menú de selección «Hermes» (PROCESS_TEXT) o Compartir. */
    private void manejar(Intent intent) {
        if (intent == null) return;
        String texto = null;
        String accion = intent.getAction();
        if (Intent.ACTION_PROCESS_TEXT.equals(accion)) {
            CharSequence cs = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
            if (cs != null) texto = cs.toString();
        } else if (Intent.ACTION_SEND.equals(accion) && "text/plain".equals(intent.getType())) {
            texto = intent.getStringExtra(Intent.EXTRA_TEXT);
        }
        if (texto == null || texto.trim().isEmpty()) return;
        HermesFilePlugin.pendiente = texto.trim();
        intent.setAction(Intent.ACTION_MAIN); // no repetir al girar la pantalla
        try {
            getBridge().triggerWindowJSEvent("textoExterno", "{}");
        } catch (Exception ignored) {
            // si la web aún no cargó, la leerá al iniciar
        }
    }
}
