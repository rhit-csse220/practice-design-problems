package edu.rosehulman.csse220.umlviewer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import net.sourceforge.plantuml.FileFormat;
import net.sourceforge.plantuml.FileFormatOption;
import net.sourceforge.plantuml.SourceStringReader;
import net.sourceforge.plantuml.error.PSystemError;
import net.sourceforge.plantuml.klimt.color.ColorMapper;

/** PlantUML source to SVG, without requiring Graphviz. */
public final class DiagramRenderer {

    static {
        // Folders may come from anywhere: do not let a diagram include files or URLs.
        System.setProperty("PLANTUML_SECURITY_PROFILE", "SANDBOX");
    }

    private DiagramRenderer() {
    }

    public static String toSvg(String puml) throws IOException {
        return toSvg(puml, false);
    }

    /** With dark set, colours are remapped for a dark background; the layout is unchanged. */
    public static String toSvg(String puml, boolean dark) throws IOException {
        SourceStringReader reader = new SourceStringReader(prepare(puml));
        if (reader.getBlocks().isEmpty()) {
            throw new IOException("The file contains no PlantUML diagram.");
        }
        if (reader.getBlocks().get(0).getDiagram() instanceof PSystemError error) {
            throw new IOException("PlantUML could not read the diagram: " + error.getDescription());
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        reader.outputImage(out, new FileFormatOption(FileFormat.SVG)
                .withColorMapper(dark ? ColorMapper.LIGTHNESS_INVERSE : ColorMapper.IDENTITY));
        return out.toString(StandardCharsets.UTF_8);
    }

    /** Adds the @startuml wrapper if missing and selects the built-in Smetana layout. */
    static String prepare(String puml) {
        String source = puml.replace("\uFEFF", "");
        if (!source.contains("@startuml")) {
            source = "@startuml\n" + source + "\n@enduml\n";
        }
        if (source.contains("!pragma layout")) {
            return source;
        }
        return source.replaceFirst("@startuml[^\\n]*", "$0\n!pragma layout smetana");
    }
}
