package edu.rosehulman.csse220.umlviewer;

import java.nio.file.Path;

import javax.swing.SwingUtilities;

import com.formdev.flatlaf.FlatLightLaf;

/** Usage: java -jar uml-viewer.jar [design-folder] */
public final class App {

    private App() {
    }

    public static void main(String[] args) {
        // Must be set before AWT starts. Some Linux desktops otherwise report no text smoothing.
        if (System.getProperty("awt.useSystemAAFontSettings") == null) {
            System.setProperty("awt.useSystemAAFontSettings", "on");
        }
        SwingUtilities.invokeLater(() -> {
            FlatLightLaf.setup();
            MainWindow window = new MainWindow(DesignLoader.bundled());
            window.setVisible(true);
            if (args.length > 0) {
                window.open(Path.of(args[0]));
            }
        });
    }
}
