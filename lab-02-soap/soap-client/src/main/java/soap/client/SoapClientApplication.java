package soap.client;

import client.ui.ClientWindow;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Entry point for the SOAP version; it reuses the same GUI as the TCP client. */
public final class SoapClientApplication {
    private SoapClientApplication() { }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // Keep the default Swing look and feel.
            }
            new ClientWindow(new SoapClient(), "SOAP", "8080").show();
        });
    }
}
