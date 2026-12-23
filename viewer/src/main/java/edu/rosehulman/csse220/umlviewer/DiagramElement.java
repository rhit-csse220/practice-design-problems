package edu.rosehulman.csse220.umlviewer;

/** Something in the diagram that can be linked to code. */
public sealed interface DiagramElement {

    record ClassBox(String name) implements DiagramElement {
    }

    record Member(String owner, String text) implements DiagramElement {
    }

    record Relation(String first, String second, Kind kind) implements DiagramElement {
    }

    enum Kind {
        ASSOCIATION, INHERITANCE, DEPENDENCY
    }
}
