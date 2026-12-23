package edu.rosehulman.csse220.umlviewer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class LinkResolverTest {

    private final LinkResolver resolver = new LinkResolver(CodeIndex.of(List.of(
            new Design.SourceFile("Book.java", """
                    import java.util.*;
                    class Book extends Item {
                        Map<String, Kid> readers;
                        Kid[] recent;
                        void add(Kid kid) {
                        }
                        void add(Kid kid, int times) {
                        }
                        Book() {
                        }
                    }
                    """),
            new Design.SourceFile("Kid.java", """
                    class Kid {
                        void greet() {
                            Item.count();
                        }
                    }
                    """),
            new Design.SourceFile("Item.java", """
                    class Item {
                        static int count() {
                            return 0;
                        }
                    }
                    """))));

    private List<Integer> lines(DiagramElement element) {
        return resolver.resolve(element).targets().stream().map(t -> t.location().line()).toList();
    }

    private static DiagramElement.Relation relation(String a, String b, DiagramElement.Kind kind) {
        return new DiagramElement.Relation(a, b, kind);
    }

    @Test
    void overloadsAreNarrowedByParameterCount() {
        assertEquals(List.of(7), lines(new DiagramElement.Member("Book", "add(kid, times)")));
        assertEquals(List.of(5), lines(new DiagramElement.Member("Book", "+ add(Kid) : void")));
    }

    @Test
    void constructorsAreFound() {
        assertEquals(List.of(9), lines(new DiagramElement.Member("Book", "Book()")));
    }

    @Test
    void associationsFindGenericAndArrayFieldsInEitherDirection() {
        assertEquals(List.of(3, 4), lines(relation("Book", "Kid", DiagramElement.Kind.ASSOCIATION)));
        assertEquals(List.of(3, 4), lines(relation("Kid", "Book", DiagramElement.Kind.ASSOCIATION)));
    }

    @Test
    void inheritanceAndDependency() {
        assertEquals(List.of(2), lines(relation("Item", "Book", DiagramElement.Kind.INHERITANCE)));
        assertEquals(List.of(3), lines(relation("Kid", "Item", DiagramElement.Kind.DEPENDENCY)));
    }

    @Test
    void missingMatchesExplainThemselves() {
        LinkResolver.Resolution result = resolver.resolve(new DiagramElement.Member("Kid", "name"));
        assertTrue(result.targets().isEmpty());
        assertEquals("No field name in Kid", result.message());
        assertEquals("No field connects Kid and Item",
                resolver.resolve(relation("Kid", "Item", DiagramElement.Kind.ASSOCIATION)).message());
    }

    @Test
    void codeLinesMapBackToTheDiagram() {
        DiagramElement box = new DiagramElement.ClassBox("Book");
        DiagramElement add = new DiagramElement.Member("Book", "add(kid)");
        DiagramElement arrow = relation("Book", "Kid", DiagramElement.Kind.ASSOCIATION);
        List<DiagramElement> diagram = List.of(add, box, arrow);
        assertEquals(List.of(add), resolver.elementsFor("Book.java", 6, diagram));
        assertEquals(List.of(arrow), resolver.elementsFor("Book.java", 3, diagram));
        assertEquals(List.of(box), resolver.elementsFor("Book.java", 9, diagram));
        assertEquals(List.of(), resolver.elementsFor("Book.java", 1, diagram));
    }

    @Test
    void memberLabelsInDifferentStyles() {
        assertEquals("workLogs", MemberLabel.parse("~ java.util.List<WorkLog> workLogs").name());
        assertEquals("salary", MemberLabel.parse("salary: double").name());
        assertEquals(1, MemberLabel.parse("{static} void main(String[])").params());
        assertEquals("getSalary", MemberLabel.parse("getSalary() : double").name());
        assertEquals(1, MemberLabel.parse("put(Map<String, Kid> m)").params());
    }
}
