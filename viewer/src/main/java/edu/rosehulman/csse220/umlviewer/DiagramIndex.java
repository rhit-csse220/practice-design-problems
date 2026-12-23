package edu.rosehulman.csse220.umlviewer;

import java.awt.BasicStroke;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/** Finds the clickable regions in a PlantUML class diagram SVG. */
public final class DiagramIndex {

    public record Region(DiagramElement element, Shape shape) {
    }

    private static final Pattern PATH_TOKEN = Pattern.compile("[A-Za-z]|-?\\d+(?:\\.\\d+)?");
    private static final float LINK_HIT_WIDTH = 10f;

    private final List<Region> regions;

    private DiagramIndex(List<Region> regions) {
        this.regions = regions;
    }

    public List<Region> regions() {
        return regions;
    }

    /** Members are listed before their class box, so the most specific region wins. */
    public Region at(Point2D point) {
        for (Region region : regions) {
            if (region.shape().contains(point)) {
                return region;
            }
        }
        return null;
    }

    public static DiagramIndex parse(String svg) throws IOException {
        List<Element> groups = elements(document(svg), "g");
        List<Region> members = new ArrayList<>();
        List<Region> boxes = new ArrayList<>();
        List<Region> links = new ArrayList<>();
        Map<String, String> namesById = new HashMap<>();
        for (Element group : groups) {
            if (group.getAttribute("class").equals("entity")) {
                String qualified = group.getAttribute("data-qualified-name");
                String name = qualified.substring(qualified.lastIndexOf('.') + 1);
                namesById.put(group.getAttribute("id"), name);
                indexEntity(group, name, boxes, members);
            }
        }
        for (Element group : groups) {
            if (group.getAttribute("class").equals("link")) {
                indexLink(group, namesById, links);
            }
        }
        List<Region> all = new ArrayList<>(members);
        all.addAll(boxes);
        all.addAll(links);
        return new DiagramIndex(all);
    }

    private static void indexEntity(Element group, String name, List<Region> boxes, List<Region> members) {
        List<Element> rects = elements(group, "rect");
        if (rects.isEmpty()) {
            return; // notes are drawn with paths
        }
        Rectangle2D box = rectangle(rects.get(0));
        boxes.add(new Region(new DiagramElement.ClassBox(name), box));

        double separator = elements(group, "line").stream()
                .mapToDouble(line -> number(line, "y1"))
                .min()
                .orElse(Double.MAX_VALUE);

        // One member row may be split into several <text> elements.
        Map<Double, TreeMap<Double, Element>> rows = new TreeMap<>();
        for (Element text : elements(group, "text")) {
            if (number(text, "y") > separator) {
                rows.computeIfAbsent(number(text, "y"), y -> new TreeMap<>()).put(number(text, "x"), text);
            }
        }
        rows.forEach((baseline, row) -> {
            StringBuilder label = new StringBuilder();
            row.values().forEach(t -> label.append(t.getTextContent().strip()).append(' '));
            double size = number(row.firstEntry().getValue(), "font-size");
            Rectangle2D bounds = new Rectangle2D.Double(box.getX() + 1, baseline - size,
                    box.getWidth() - 2, size * 1.3);
            members.add(new Region(new DiagramElement.Member(name, label.toString().strip()), bounds));
        });
    }

    private static void indexLink(Element group, Map<String, String> namesById, List<Region> links) {
        String first = namesById.get(group.getAttribute("data-entity-1"));
        String second = namesById.get(group.getAttribute("data-entity-2"));
        if (first == null || second == null) {
            return;
        }
        Area area = new Area();
        boolean dashed = false;
        BasicStroke wide = new BasicStroke(LINK_HIT_WIDTH, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        for (Element path : elements(group, "path")) {
            dashed |= path.getAttribute("style").contains("stroke-dasharray");
            area.add(new Area(wide.createStrokedShape(path(path.getAttribute("d")))));
        }
        for (Element polygon : elements(group, "polygon")) {
            String[] values = polygon.getAttribute("points").split("[ ,]+");
            Path2D outline = new Path2D.Double();
            for (int i = 0; i + 1 < values.length; i += 2) {
                double x = Double.parseDouble(values[i]);
                double y = Double.parseDouble(values[i + 1]);
                if (i == 0) {
                    outline.moveTo(x, y);
                } else {
                    outline.lineTo(x, y);
                }
            }
            outline.closePath();
            area.add(new Area(outline));
        }
        DiagramElement.Kind kind = group.getAttribute("data-link-type").equals("extension")
                ? DiagramElement.Kind.INHERITANCE
                : dashed ? DiagramElement.Kind.DEPENDENCY : DiagramElement.Kind.ASSOCIATION;
        links.add(new Region(new DiagramElement.Relation(first, second, kind), area));
    }

    /** Handles the absolute M, L and C commands that PlantUML emits. */
    private static Path2D path(String d) {
        Path2D path = new Path2D.Double();
        Matcher tokens = PATH_TOKEN.matcher(d);
        char command = 'M';
        List<Double> values = new ArrayList<>();
        while (tokens.find()) {
            String token = tokens.group();
            if (Character.isLetter(token.charAt(0))) {
                command = token.charAt(0);
                values.clear();
                continue;
            }
            values.add(Double.parseDouble(token));
            if (command == 'C' && values.size() == 6) {
                path.curveTo(values.get(0), values.get(1), values.get(2), values.get(3), values.get(4), values.get(5));
                values.clear();
            } else if (command != 'C' && values.size() == 2) {
                if (command == 'M') {
                    path.moveTo(values.get(0), values.get(1));
                    command = 'L';
                } else {
                    path.lineTo(values.get(0), values.get(1));
                }
                values.clear();
            }
        }
        return path;
    }

    private static Rectangle2D rectangle(Element rect) {
        return new Rectangle2D.Double(number(rect, "x"), number(rect, "y"),
                number(rect, "width"), number(rect, "height"));
    }

    private static double number(Element element, String attribute) {
        return Double.parseDouble(element.getAttribute(attribute));
    }

    private static List<Element> elements(Element parent, String tag) {
        NodeList nodes = parent.getElementsByTagName(tag);
        List<Element> result = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            result.add((Element) nodes.item(i));
        }
        return result;
    }

    private static Element document(String svg) throws IOException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            return factory.newDocumentBuilder()
                    .parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)))
                    .getDocumentElement();
        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException("Could not read the rendered diagram", e);
        }
    }
}
