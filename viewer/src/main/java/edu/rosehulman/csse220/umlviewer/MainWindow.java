package edu.rosehulman.csse220.umlviewer;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

final class MainWindow extends JFrame {

    /** Text size of the toolbar, tab labels, status bar, menus and dialogs. */
    private static final int DEFAULT_INTERFACE_SIZE = 16;
    private static final int MIN_INTERFACE_SIZE = 12;
    private static final int MAX_INTERFACE_SIZE = 22;

    /** Bundled designs by problem, then by variant (A, B). */
    private final Map<String, Map<String, Design>> problems = new LinkedHashMap<>();
    private final JComboBox<String> problemPicker = new JComboBox<>() {
        @Override
        public java.awt.Dimension getMaximumSize() {
            return getPreferredSize(); // follows the text size; the toolbar would otherwise stretch it
        }
    };
    private final Map<String, JToggleButton> variantButtons = new LinkedHashMap<>();
    private final ButtonGroup variantGroup = new ButtonGroup();
    final DiagramPanel diagram = new DiagramPanel(this::diagramClicked);
    final CodeTabs code = new CodeTabs(this::caretMoved);
    final JLabel status = new JLabel(" ");
    private LinkResolver resolver;
    private int interfaceSize;
    private Design current;
    private boolean dark;
    private File lastFolder;

    MainWindow(List<Design> bundled) {
        super("UML Viewer");
        bundled.forEach(d -> problems.computeIfAbsent(d.problem(), p -> new LinkedHashMap<>()).put(d.variant(), d));

        JScrollPane diagramScroll = new JScrollPane(diagram);
        diagramScroll.getVerticalScrollBar().setUnitIncrement(16);
        diagramScroll.getHorizontalScrollBar().setUnitIncrement(16);
        diagramScroll.setWheelScrollingEnabled(false);
        diagramScroll.addMouseWheelListener(e -> {
            if ((e.getModifiersEx() & (InputEvent.CTRL_DOWN_MASK | InputEvent.META_DOWN_MASK)) != 0) {
                diagram.zoom(Math.pow(1.1, -e.getPreciseWheelRotation()));
            } else {
                var bar = e.isShiftDown() ? diagramScroll.getHorizontalScrollBar()
                        : diagramScroll.getVerticalScrollBar();
                bar.setValue(bar.getValue() + (int) Math.round(e.getPreciseWheelRotation() * 48));
            }
        });
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, diagramScroll, code);
        split.setResizeWeight(0.55);
        // Drag the divider to resize; its arrows collapse one side, for example when projecting.
        split.setOneTouchExpandable(true);
        split.setContinuousLayout(true);
        split.setDividerSize(10);

        status.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        add(toolBar(), BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);
        bindTextSize();

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        var screen = Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(1400, screen.width), Math.min(850, screen.height));
        setLocationRelativeTo(null);
        split.setDividerLocation((int) (getWidth() * 0.55));
        setInterfaceSize(DEFAULT_INTERFACE_SIZE);
    }

    private JToolBar toolBar() {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);

        problems.keySet().forEach(problemPicker::addItem);
        problemPicker.setSelectedIndex(-1);
        problemPicker.setPrototypeDisplayValue("Practice problem…__");
        problemPicker.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean isSelected, boolean hasFocus) {
                return super.getListCellRendererComponent(list, value == null ? "Practice problem…" : value,
                        index, isSelected, hasFocus);
            }
        });
        problemPicker.addActionListener(e -> {
            String problem = (String) problemPicker.getSelectedItem();
            if (problem != null) {
                show(problems.get(problem).values().iterator().next());
            }
        });
        bar.add(problemPicker);
        bar.addSeparator();

        for (String variant : List.of("A", "B")) {
            JToggleButton button = new JToggleButton("Solution " + variant);
            button.setEnabled(false);
            button.addActionListener(e -> show(problems.get((String) problemPicker.getSelectedItem()).get(variant)));
            variantGroup.add(button);
            variantButtons.put(variant, button);
            bar.add(button);
        }
        bar.addSeparator();
        bar.add(button("Open folder…", this::openFolder));
        bar.add(Box.createHorizontalGlue());
        bar.add(new JLabel("Menu "));
        bar.add(button("A−", () -> setInterfaceSize(interfaceSize - 2), "Smaller menu, tab and status text"));
        bar.add(button("A+", () -> setInterfaceSize(interfaceSize + 2), "Larger menu, tab and status text"));
        bar.addSeparator();
        bar.add(new JLabel("Diagram "));
        bar.add(button("−", () -> diagram.zoom(1 / 1.2)));
        bar.add(button("+", () -> diagram.zoom(1.2)));
        bar.add(button("Fit", diagram::fit));
        bar.addSeparator();
        bar.add(new JLabel("Code "));
        bar.add(button("A−", () -> code.changeFontSize(-2), "Smaller code text"));
        bar.add(button("A+", () -> code.changeFontSize(2), "Larger code text"));
        bar.addSeparator();
        // The icon shows the theme that a click switches to.
        JToggleButton theme = new JToggleButton(new ThemeIcon(false));
        theme.setSelectedIcon(new ThemeIcon(true));
        theme.setToolTipText("Toggle Light/Dark Mode");
        theme.getAccessibleContext().setAccessibleName("Toggle Light/Dark Mode");
        theme.addActionListener(e -> setDark(theme.isSelected()));
        bar.add(theme);
        return bar;
    }

    private static JButton button(String text, Runnable action) {
        JButton button = new JButton(text);
        button.addActionListener(e -> action.run());
        return button;
    }

    private static JButton button(String text, Runnable action, String tooltip) {
        JButton button = button(text, action);
        button.setToolTipText(tooltip);
        return button;
    }

    void setInterfaceSize(int size) {
        interfaceSize = Math.max(MIN_INTERFACE_SIZE, Math.min(MAX_INTERFACE_SIZE, size));
        code.restyle(() -> {
            // FlatLaf derives every component's font from this one, in both themes.
            UIManager.put("defaultFont", UIManager.getFont("defaultFont").deriveFont((float) interfaceSize));
            FlatLaf.updateUI();
        });
    }

    /** Ctrl (or Cmd) with plus and minus changes the code text size, for projection. */
    private void bindTextSize() {
        int menu = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_EQUALS, menu), "larger", 2);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_EQUALS, menu | InputEvent.SHIFT_DOWN_MASK), "larger", 2);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_ADD, menu), "larger", 2);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_MINUS, menu), "smaller", -2);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_SUBTRACT, menu), "smaller", -2);
    }

    private void bind(KeyStroke key, String name, int delta) {
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(key, name);
        getRootPane().getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                code.changeFontSize(delta);
            }
        });
    }

    void setDark(boolean newDark) {
        dark = newDark;
        code.setDark(dark);
        code.restyle(() -> {
            if (dark) {
                FlatDarkLaf.setup();
            } else {
                FlatLightLaf.setup();
            }
            FlatLaf.updateUI();
        });
        if (current != null) {
            try {
                diagram.recolour(DiagramRenderer.toSvg(current.puml(), dark));
            } catch (IOException | RuntimeException e) {
                diagram.showError("The diagram cannot be shown.\n" + e.getMessage());
            }
        }
    }

    /** Shows a practice problem, selecting it in the toolbar. */
    void showBundled(String problem) {
        problemPicker.setSelectedItem(problem);
    }

    private void openFolder() {
        JFileChooser chooser = new JFileChooser(lastFolder);
        chooser.setDialogTitle("Folder with one .puml file and its .java files");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            lastFolder = chooser.getSelectedFile();
            open(lastFolder.toPath());
        }
    }

    void open(Path folder) {
        try {
            Design design = DesignLoader.load(folder);
            problemPicker.setSelectedIndex(-1);
            show(design);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Cannot open folder", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void show(Design design) {
        current = design;
        variantGroup.clearSelection();
        Map<String, Design> variants = problems.getOrDefault((String) problemPicker.getSelectedItem(), Map.of());
        variantButtons.forEach((name, button) -> {
            button.setEnabled(variants.containsKey(name));
            button.setSelected(variants.get(name) == design);
        });
        setTitle("UML Viewer — " + design.title());

        CodeIndex index = CodeIndex.of(design.sources());
        resolver = new LinkResolver(index);
        code.show(design.sources());
        status.setText(index.unparsedFiles().isEmpty()
                ? "Click a class, member or arrow to see its code."
                : "Some code could not be read, so links may be missing: " + String.join(", ", index.unparsedFiles()));
        try {
            String svg = DiagramRenderer.toSvg(design.puml(), dark);
            diagram.show(svg, DiagramIndex.parse(svg));
            SwingUtilities.invokeLater(diagram::fit);
        } catch (IOException | RuntimeException e) {
            // PlantUML can fail in unexpected ways on unusual input; the code stays readable.
            diagram.showError("The diagram cannot be shown.\n" + e.getMessage());
        }
    }

    private void diagramClicked(DiagramElement element, Point point) {
        LinkResolver.Resolution result = resolver.resolve(element);
        List<LinkResolver.Target> targets = result.targets();
        if (targets.isEmpty()) {
            status.setText(result.message());
        } else if (targets.size() == 1) {
            jump(targets.get(0));
        } else {
            JPopupMenu menu = new JPopupMenu();
            for (LinkResolver.Target target : targets) {
                JMenuItem item = new JMenuItem(target.label() + "  (line " + target.location().line() + ")");
                item.addActionListener(e -> jump(target));
                menu.add(item);
            }
            status.setText("Several places in the code match: choose one.");
            menu.show(diagram, point.x, point.y);
        }
    }

    private void jump(LinkResolver.Target target) {
        code.jumpTo(target.location());
        status.setText(target.label() + " — " + target.location().file() + " line " + target.location().line());
    }

    private void caretMoved(String file, int line) {
        List<DiagramElement> elements = resolver.elementsFor(file, line, diagram.elements());
        diagram.select(elements);
        if (!elements.isEmpty()) {
            Point point = diagram.locate(elements.get(0));
            diagram.scrollRectToVisible(new java.awt.Rectangle(point.x - 40, point.y - 20, 80, 40));
        }
    }
}
