package client;

import client.ui.ClientWindow;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Entry point of the desktop TCP client. Uses only Swing from the JDK. */
public final class ClientApplication {
    private ClientApplication() { }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // Keep the default Swing look and feel if the system one is unavailable.
            }
            new ClientWindow().show();
        });
    }
}
