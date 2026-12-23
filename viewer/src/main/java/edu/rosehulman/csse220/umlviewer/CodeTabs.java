package edu.rosehulman.csse220.umlviewer;

import java.awt.Color;
import java.awt.Font;
import java.awt.Rectangle;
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
import org.fife.ui.rtextarea.RTextScrollPane;

/** One read-only, syntax-highlighted tab per Java file. */
final class CodeTabs extends JTabbedPane {

    private static final Color JUMP = new Color(255, 200, 80, 110);

    private final Map<String, RSyntaxTextArea> areas = new LinkedHashMap<>();
    private final BiConsumer<String, Integer> onCaretLine;
    private float fontSize = 14;
    private boolean jumping;

    CodeTabs(BiConsumer<String, Integer> onCaretLine) {
        this.onCaretLine = onCaretLine;
        setTabLayoutPolicy(SCROLL_TAB_LAYOUT);
    }

    void show(List<Design.SourceFile> sources) {
        removeAll();
        areas.clear();
        for (Design.SourceFile source : sources) {
            RSyntaxTextArea area = new RSyntaxTextArea();
            area.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_JAVA);
            area.setText(source.text());
            area.setEditable(false);
            area.setTabSize(4);
            area.setCaretPosition(0);
            area.getCaret().setVisible(true);
            resize(area);
            area.addCaretListener(e -> {
                if (!jumping) {
                    area.removeAllLineHighlights();
                    try {
                        onCaretLine.accept(source.name(), area.getLineOfOffset(e.getDot()) + 1);
                    } catch (BadLocationException impossible) {
                        throw new IllegalStateException(impossible);
                    }
                }
            });
            areas.put(source.name(), area);
            addTab(source.name(), new RTextScrollPane(area));
        }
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
            areas.values().forEach(RSyntaxTextArea::removeAllLineHighlights);
            int line = location.line() - 1;
            area.setCaretPosition(area.getLineStartOffset(line));
            area.addLineHighlight(line, JUMP);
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
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, (int) fontSize));
    }
}
