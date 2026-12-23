package edu.rosehulman.csse220.umlviewer;

import java.awt.Color;
import java.awt.Font;
import java.awt.Rectangle;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import javax.swing.JTabbedPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rtextarea.RTextScrollPane;

/** One read-only, syntax-highlighted tab per Java file. */
final class CodeTabs extends JTabbedPane {

    private static final Color JUMP = new Color(255, 200, 80, 110);

    private final Map<String, RSyntaxTextArea> areas = new LinkedHashMap<>();
    private final BiConsumer<String, Integer> onCaretLine;
    private float fontSize = 14;
    private boolean jumping;
    private boolean dark;
    private CodeIndex.Location marked;

    CodeTabs(BiConsumer<String, Integer> onCaretLine) {
        this.onCaretLine = onCaretLine;
        setTabLayoutPolicy(SCROLL_TAB_LAYOUT);
    }

    void show(List<Design.SourceFile> sources) {
        removeAll();
        areas.clear();
        marked = null;
        for (Design.SourceFile source : sources) {
            RSyntaxTextArea area = new RSyntaxTextArea();
            area.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_JAVA);
            area.setAntiAliasingEnabled(true);
            area.setText(source.text());
            area.setEditable(false);
            area.setTabSize(4);
            area.setCaretPosition(0);
            area.getCaret().setVisible(true);
            area.addCaretListener(e -> {
                if (!jumping) {
                    area.removeAllLineHighlights();
                    area.setHighlightCurrentLine(true);
                    marked = null;
                    try {
                        onCaretLine.accept(source.name(), area.getLineOfOffset(e.getDot()) + 1);
                    } catch (BadLocationException impossible) {
                        throw new IllegalStateException(impossible);
                    }
                }
            });
            areas.put(source.name(), area);
            addTab(source.name(), new RTextScrollPane(area));
            style(area); // after the scroll pane exists, so its line numbers are themed too
        }
    }

    void setDark(boolean newDark) {
        dark = newDark;
    }

    /** Runs a change to the look and feel or its fonts, then restyles the editors to match. */
    void restyle(Runnable lookAndFeel) {
        // Such a change moves carets and discards line highlights; neither is a user's click.
        jumping = true;
        try {
            lookAndFeel.run();
            areas.values().forEach(this::style);
            mark();
        } finally {
            jumping = false;
        }
    }

    private void mark() {
        if (marked == null) {
            return;
        }
        RSyntaxTextArea area = areas.get(marked.file());
        try {
            area.removeAllLineHighlights();
            // The current-line colour is painted on top and would hide the mark.
            area.setHighlightCurrentLine(false);
            area.addLineHighlight(marked.line() - 1, JUMP);
        } catch (BadLocationException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private void style(RSyntaxTextArea area) {
        String theme = "/org/fife/ui/rsyntaxtextarea/themes/" + (dark ? "dark.xml" : "default.xml");
        try (InputStream in = RSyntaxTextArea.class.getResourceAsStream(theme)) {
            Theme.load(in).apply(area);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        resize(area); // a theme brings its own font
    }

    /** Selects the file's tab, scrolls to the line and highlights it. */
    void jumpTo(CodeIndex.Location location) {
        RSyntaxTextArea area = areas.get(location.file());
        if (area == null) {
            return;
        }
        setSelectedIndex(indexOfTab(location.file()));
        jumping = true;
        try {
            areas.values().forEach(other -> {
                other.removeAllLineHighlights();
                other.setHighlightCurrentLine(true);
            });
            int line = location.line() - 1;
            area.setCaretPosition(area.getLineStartOffset(line));
            marked = location;
            mark();
            SwingUtilities.invokeLater(() -> centre(area, line));
        } catch (BadLocationException impossible) {
            throw new IllegalStateException(impossible);
        } finally {
            jumping = false;
        }
    }

    private static void centre(RSyntaxTextArea area, int line) {
        if (area.getParent() instanceof JViewport viewport) {
            try {
                Rectangle row = area.modelToView2D(area.getLineStartOffset(line)).getBounds();
                int top = row.y - viewport.getHeight() / 3;
                int lowest = Math.max(0, area.getHeight() - viewport.getHeight());
                viewport.setViewPosition(new java.awt.Point(0, Math.max(0, Math.min(top, lowest))));
            } catch (BadLocationException impossible) {
                throw new IllegalStateException(impossible);
            }
        }
    }

    void changeFontSize(int delta) {
        fontSize = Math.max(9, Math.min(36, fontSize + delta));
        areas.values().forEach(this::resize);
    }

    private void resize(RSyntaxTextArea area) {
        Font font = new Font(Font.MONOSPACED, Font.PLAIN, (int) fontSize);
        area.setFont(font);
        // Line numbers follow the code size, not the menu size.
        if (SwingUtilities.getAncestorOfClass(RTextScrollPane.class, area) instanceof RTextScrollPane pane) {
            pane.getGutter().setLineNumberFont(font);
        }
    }
}
