package edu.rosehulman.csse220.umlviewer;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.parser.LoaderContext;
import com.github.weisj.jsvg.parser.SVGLoader;
import com.github.weisj.jsvg.view.ViewBox;

/** Draws the diagram, highlights clickable elements and reports clicks. */
final class DiagramPanel extends JPanel {

    private static final int MARGIN = 16;
    private static final double MIN_SCALE = 0.25;
    private static final double MAX_SCALE = 5;
    private static final Color HOVER = new Color(30, 110, 230, 45);
    private static final Color SELECTED = new Color(255, 170, 0, 80);
    private static final Color SELECTED_EDGE = new Color(200, 110, 0);

    private static final Pattern BACKGROUND = Pattern.compile("background:\\s*(#[0-9A-Fa-f]{6})");

    private final BiConsumer<DiagramElement, Point> onClick;
    private SVGDocument document;
    private DiagramIndex index;
    private String error = "";
    private double scale = 1;
    private DiagramIndex.Region hovered;
    private List<DiagramElement> selected = List.of();

    DiagramPanel(BiConsumer<DiagramElement, Point> onClick) {
        this.onClick = onClick;
        setBackground(Color.WHITE);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                hover(regionAt(e.getPoint()));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover(null);
            }

            @Override
            public void mousePressed(MouseEvent e) {
                DiagramIndex.Region region = regionAt(e.getPoint());
                if (region != null && SwingUtilities.isLeftMouseButton(e)) {
                    select(List.of(region.element()));
                    onClick.accept(region.element(), e.getPoint());
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    void show(String svg, DiagramIndex newIndex) throws IOException {
        load(svg);
        index = newIndex;
        error = "";
        reset();
    }

    /** Replaces the drawing with a differently coloured one, keeping zoom and selection. */
    void recolour(String svg) throws IOException {
        load(svg);
        repaint();
    }

    private void load(String svg) throws IOException {
        SVGDocument loaded = new SVGLoader().load(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)),
                null, LoaderContext.createDefault());
        if (loaded == null) {
            throw new IOException("Could not draw the diagram.");
        }
        document = loaded;
        // The area around the drawing matches the drawing's own background.
        Matcher background = BACKGROUND.matcher(svg);
        setBackground(background.find() ? Color.decode(background.group(1)) : Color.WHITE);
    }

    void showError(String message) {
        document = null;
        index = null;
        error = message;
        setBackground(null);
        reset();
    }

    private void reset() {
        hovered = null;
        selected = List.of();
        scale = 1;
        revalidate();
        repaint();
    }

    List<DiagramElement> elements() {
        return index == null ? List.of() : index.regions().stream().map(DiagramIndex.Region::element).toList();
    }

    void select(List<DiagramElement> elements) {
        selected = elements;
        repaint();
    }

    void zoom(double factor) {
        scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale * factor));
        revalidate();
        repaint();
    }

    /** Scales the diagram to the visible area. */
    void fit() {
        if (document == null || !(getParent() instanceof JViewport viewport) || viewport.getWidth() == 0) {
            return;
        }
        double width = (viewport.getWidth() - 2.0 * MARGIN) / document.size().width;
        double height = (viewport.getHeight() - 2.0 * MARGIN) / document.size().height;
        scale = 1;
        zoom(Math.min(2, Math.min(width, height)));
    }

    /** The centre of an element in panel coordinates, or null. */
    Point locate(DiagramElement element) {
        if (index == null) {
            return null;
        }
        return index.regions().stream()
                .filter(r -> r.element().equals(element))
                .map(r -> r.shape().getBounds2D())
                .map(b -> new Point((int) (b.getCenterX() * scale) + MARGIN, (int) (b.getCenterY() * scale) + MARGIN))
                .findFirst()
                .orElse(null);
    }

    private DiagramIndex.Region regionAt(Point point) {
        if (index == null) {
            return null;
        }
        return index.at(new Point2D.Double((point.x - MARGIN) / scale, (point.y - MARGIN) / scale));
    }

    private void hover(DiagramIndex.Region region) {
        if (region != hovered) {
            hovered = region;
            setCursor(Cursor.getPredefinedCursor(region == null ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
            repaint();
        }
    }

    @Override
    public Dimension getPreferredSize() {
        if (document == null) {
            return new Dimension(400, 300);
        }
        return new Dimension((int) Math.ceil(document.size().width * scale) + 2 * MARGIN,
                (int) Math.ceil(document.size().height * scale) + 2 * MARGIN);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (document == null) {
            graphics.setColor(getForeground());
            int y = MARGIN * 2;
            for (String line : error.split("\n")) {
                graphics.drawString(line, MARGIN, y);
                y += graphics.getFontMetrics().getHeight();
            }
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.translate(MARGIN, MARGIN);
        g.scale(scale, scale);
        document.render(this, g, new ViewBox(document.size()));
        for (DiagramIndex.Region region : index.regions()) {
            if (selected.contains(region.element())) {
                highlight(g, region.shape(), SELECTED, SELECTED_EDGE);
            } else if (region == hovered) {
                highlight(g, region.shape(), HOVER, null);
            }
        }
        g.dispose();
    }

    private static void highlight(Graphics2D g, Shape shape, Color fill, Color edge) {
        g.setColor(fill);
        g.fill(shape);
        if (edge != null) {
            g.setColor(edge);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(shape);
        }
    }
}
