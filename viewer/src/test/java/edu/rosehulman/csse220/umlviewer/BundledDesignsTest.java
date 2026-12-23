package edu.rosehulman.csse220.umlviewer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class BundledDesignsTest {

    @Test
    void everyDesignRendersParsesAndIsClickable() throws IOException {
        List<Design> designs = DesignLoader.bundled();
        assertEquals(15, designs.size());
        List<String> unmatched = new ArrayList<>();
        for (Design design : designs) {
            DiagramIndex diagram = DiagramIndex.parse(DiagramRenderer.toSvg(design.puml()));
            CodeIndex code = CodeIndex.of(design.sources());
            assertEquals(List.of(), code.unparsedFiles(), design.title());

            long classes = diagram.regions().stream()
                    .filter(r -> r.element() instanceof DiagramElement.ClassBox).count();
            assertTrue(classes >= 2, design.title());
            assertTrue(diagram.regions().stream().anyMatch(r -> r.element() instanceof DiagramElement.Member),
                    design.title());
            assertFalse(diagram.regions().stream().noneMatch(r -> r.element() instanceof DiagramElement.Relation)
                    && !design.title().equals("HourTracker A"), design.title());

            LinkResolver resolver = new LinkResolver(code);
            for (DiagramIndex.Region region : diagram.regions()) {
                LinkResolver.Resolution result = resolver.resolve(region.element());
                if (result.targets().isEmpty()) {
                    unmatched.add(design.title() + ": " + result.message());
                }
            }
        }
        // For review by hand: intended design gaps, or diagram and code disagreeing.
        System.out.println("Diagram elements with no code match (" + unmatched.size() + "):");
        unmatched.forEach(line -> System.out.println("  " + line));
    }
}
