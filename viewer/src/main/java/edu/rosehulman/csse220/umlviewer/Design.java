package edu.rosehulman.csse220.umlviewer;

import java.util.List;

/** One diagram and the Java files that implement it. */
public record Design(String group, String problem, String variant, String puml, List<SourceFile> sources) {

    public record SourceFile(String name, String text) {
    }

    public String title() {
        return variant.isEmpty() ? problem : problem + " " + variant;
    }
}
