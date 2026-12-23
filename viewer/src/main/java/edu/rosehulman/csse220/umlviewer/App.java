package edu.rosehulman.csse220.umlviewer;

import java.nio.file.Path;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Usage: java -jar uml-viewer.jar [design-folder] */
public final class App {

    private App() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException e) {
                // The default look and feel works too.
            }
            MainWindow window = new MainWindow(DesignLoader.bundled());
            window.setVisible(true);
            if (args.length > 0) {
                window.open(Path.of(args[0]));
            }
        });
    }
}
