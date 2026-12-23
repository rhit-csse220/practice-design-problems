package edu.rosehulman.csse220.umlviewer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystemAlreadyExistsException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Reads design folders: a folder with one .puml file and its .java files. */
public final class DesignLoader {

    private DesignLoader() {
    }

    /** Loads a folder chosen by a user. */
    public static Design load(Path folder) throws IOException {
        Path name = folder.toAbsolutePath().normalize().getFileName();
        return load(folder, "", name == null ? folder.toString() : name.toString(), "");
    }

    private static Design load(Path folder, String group, String problem, String variant) throws IOException {
        List<Path> diagrams = files(folder, ".puml");
        if (diagrams.size() != 1) {
            throw new IOException("Expected exactly one .puml file in " + folder + " but found " + diagrams.size());
        }
        List<Design.SourceFile> sources = new ArrayList<>();
        for (Path java : files(folder, ".java")) {
            sources.add(new Design.SourceFile(java.getFileName().toString(), read(java)));
        }
        if (sources.isEmpty()) {
            throw new IOException("No .java files in " + folder);
        }
        return new Design(group, problem, variant, read(diagrams.get(0)), sources);
    }

    private static List<Path> files(Path folder, String suffix) throws IOException {
        try (Stream<Path> children = Files.list(folder)) {
            return children.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(suffix))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
        }
    }

    private static String read(Path file) throws IOException {
        try {
            return Files.readString(file);
        } catch (MalformedInputException e) {
            // Eclipse on Windows may save files in a legacy encoding.
            return Files.readString(file, StandardCharsets.ISO_8859_1);
        }
    }

    /** The practice problems packaged with the viewer, under /designs on the class path. */
    public static List<Design> bundled() {
        URL root = DesignLoader.class.getResource("/designs");
        if (root == null) {
            return List.of();
        }
        try {
            if (root.getProtocol().equals("jar")) {
                return scan(jarFileSystem(root).getPath("/designs"));
            }
            return scan(Path.of(root.toURI()));
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static FileSystem jarFileSystem(URL url) throws IOException, URISyntaxException {
        try {
            return FileSystems.newFileSystem(url.toURI(), Map.of());
        } catch (FileSystemAlreadyExistsException e) {
            return FileSystems.getFileSystem(url.toURI());
        }
    }

    /** Layout: group/Problem/SomethingSource/src/nameA/ */
    private static List<Design> scan(Path root) throws IOException {
        List<Path> folders;
        try (Stream<Path> all = Files.walk(root)) {
            folders = all.filter(p -> p.getFileName().toString().endsWith(".puml"))
                    .map(Path::getParent)
                    .toList();
        }
        List<Design> designs = new ArrayList<>();
        for (Path folder : folders) {
            Path relative = root.relativize(folder);
            String last = folder.getFileName().toString();
            String variant = last.matches(".*[A-Z]") ? last.substring(last.length() - 1) : "";
            designs.add(load(folder, relative.getName(0).toString(), relative.getName(1).toString(), variant));
        }
        designs.sort(Comparator.comparing(Design::group)
                .thenComparing(Design::problem)
                .thenComparing(Design::variant));
        return designs;
    }
}
