package edu.rosehulman.csse220.umlviewer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DesignLoaderTest {

    @TempDir
    Path folder;

    @Test
    void requiresOneDiagramAndSomeCode() throws IOException {
        assertThrows(IOException.class, () -> DesignLoader.load(folder));
        Files.writeString(folder.resolve("a.puml"), "class A");
        assertThrows(IOException.class, () -> DesignLoader.load(folder));
        Files.writeString(folder.resolve("A.java"), "class A {}");
        assertEquals(1, DesignLoader.load(folder).sources().size());
        Files.writeString(folder.resolve("b.puml"), "class B");
        assertThrows(IOException.class, () -> DesignLoader.load(folder));
    }

    @Test
    void readsLegacyEncodedFiles() throws IOException {
        Files.writeString(folder.resolve("a.puml"), "class A");
        Files.write(folder.resolve("A.java"), "// café\nclass A {}".getBytes(StandardCharsets.ISO_8859_1));
        assertTrue(DesignLoader.load(folder).sources().get(0).text().contains("café"));
    }

    @Test
    void diagramWithoutWrapperRenders() throws IOException {
        assertEquals(1, DiagramIndex.parse(DiagramRenderer.toSvg("class A")).regions().size());
    }

    @Test
    void badDiagramIsReported() {
        assertThrows(IOException.class, () -> DiagramRenderer.toSvg("@startuml\nclass {{{\n@enduml\n"));
    }

    @Test
    void brokenJavaIsListed() {
        CodeIndex code = CodeIndex.of(java.util.List.of(new Design.SourceFile("A.java", "class A {")));
        assertEquals(java.util.List.of("A.java"), code.unparsedFiles());
    }
}
