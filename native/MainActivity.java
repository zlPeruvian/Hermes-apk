package pe.hermes.app;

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
    }
}
