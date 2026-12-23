# UML Viewer

A read-only, side-by-side view of a PlantUML class diagram and the Java that implements it,
for exploring the [design principles](../workflow/OODPs.md).

## Run

Requires Java 17 or newer. Graphviz is not needed.

```
java -jar uml-viewer.jar                  # pick a practice problem
java -jar uml-viewer.jar path/to/folder   # open a design folder
```

## Use

| Action | Result |
|---|---|
| Click a class name | Shows the class declaration |
| Click a field or method | Shows that line of code |
| Click an arrow | Shows the field, `extends`/`implements` clause or use behind it. A menu appears if there are several |
| Click in the code | Highlights the matching part of the diagram |
| Ctrl (Cmd) + mouse wheel over the diagram | Zooms the diagram |
| Ctrl (Cmd) + `+` / `-` | Changes the code text size |
| Drag the divider | Resizes the diagram and code panes. Its arrows collapse or restore a pane |
| **Menu A−** / **A+** | Changes the text size of the toolbar, tab labels, status bar, menus and dialogs |
| **Code A−** / **A+** | Changes the code text size |
| Moon / sun button | Switches between light and dark themes |

If the diagram shows something that the code does not have, the status bar says so.
That mismatch may be worth thinking about.

Diagram layouts can differ slightly from the images in the problem descriptions.

## Open your own design

Put these in one folder, then choose **Open folder…**:

- exactly one `.puml` file containing a class diagram
- the `.java` files (subfolders are not searched)

Names in the diagram must match names in the code. `!include` of files or web addresses is disabled.

## Build

Requires Maven and JDK 17 or newer. From this folder:

```
mvn clean package
```

The result is `target/uml-viewer.jar`, which contains the practice problems.
Use `clean`, so that the JAR is not assembled on top of a previous one.

## Add a practice problem

Put `<name>.puml` next to the Java files in `principlesX-Y/<Problem>/<Problem>Source/src/<name>A/`
(or `...B/`), then rebuild. `mvn test` lists diagram elements that have no matching code.

The diagram is a separate copy of the one in the problem's `README.md`; change both together.

## License

GPLv3, as for this repository. The JAR includes PlantUML (GPL), JSVG (MIT),
RSyntaxTextArea (BSD), FlatLaf (Apache 2.0) and JavaParser (LGPL or Apache 2.0).
