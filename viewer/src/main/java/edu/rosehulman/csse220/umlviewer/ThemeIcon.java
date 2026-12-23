package edu.rosehulman.csse220.umlviewer;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;

import javax.swing.Icon;

/** A sun or a moon, drawn in the button's text colour so it suits either theme. */
record ThemeIcon(boolean sun) implements Icon {

    private static final int DESIGN_SIZE = 16;
    private static final int SIZE = 20;

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.translate(x, y);
        g.scale((double) SIZE / DESIGN_SIZE, (double) SIZE / DESIGN_SIZE);
        g.setColor(component.getForeground());
        if (sun) {
            g.fill(new Ellipse2D.Double(4.5, 4.5, 7, 7));
            g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int ray = 0; ray < 8; ray++) {
                double angle = ray * Math.PI / 4;
                g.draw(new Line2D.Double(8 + 5.5 * Math.cos(angle), 8 + 5.5 * Math.sin(angle),
                        8 + 7 * Math.cos(angle), 8 + 7 * Math.sin(angle)));
            }
        } else {
            Area crescent = new Area(new Ellipse2D.Double(1.5, 1.5, 13, 13));
            crescent.subtract(new Area(new Ellipse2D.Double(6, -1, 11, 11)));
            g.fill(crescent);
        }
        g.dispose();
    }

    @Override
    public int getIconWidth() {
        return SIZE;
    }

    @Override
    public int getIconHeight() {
        return SIZE;
    }
}
