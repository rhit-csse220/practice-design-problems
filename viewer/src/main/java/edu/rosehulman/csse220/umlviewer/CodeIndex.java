package edu.rosehulman.csse220.umlviewer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.RecordDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.nodeTypes.NodeWithSimpleName;
import com.github.javaparser.ast.type.ClassOrInterfaceType;

/** Where each declaration is in the Java files. Parses only; nothing is compiled. */
public final class CodeIndex {

    public enum Kind {
        TYPE, FIELD, METHOD
    }

    /** A source line, counted from 1. */
    public record Location(String file, int line) {
    }

    /**
     * @param owner     the class declaring a member, or the type itself
     * @param params    parameter count of a method or constructor
     * @param typeNames the types a field mentions, such as List and Book
     */
    public record Declaration(Kind kind, String owner, String name, int params, Set<String> typeNames,
            Location location, int firstLine, int lastLine) {
    }

    /** A mention of one type inside another: in extends/implements, or anywhere in the body. */
    public record Reference(String from, String to, Location location) {
    }

    private final List<Declaration> declarations = new ArrayList<>();
    private final List<Reference> supertypes = new ArrayList<>();
    private final List<Reference> usages = new ArrayList<>();
    private final List<String> unparsedFiles = new ArrayList<>();

    public static CodeIndex of(List<Design.SourceFile> sources) {
        CodeIndex index = new CodeIndex();
        JavaParser parser = new JavaParser(
                new ParserConfiguration().setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21));
        for (Design.SourceFile source : sources) {
            ParseResult<CompilationUnit> result = parser.parse(source.text());
            if (!result.isSuccessful()) {
                index.unparsedFiles.add(source.name());
            }
            result.getResult().ifPresent(unit -> unit.findAll(TypeDeclaration.class)
                    .forEach(type -> index.add(source.name(), type)));
        }
        return index;
    }

    private void add(String file, TypeDeclaration<?> type) {
        String owner = type.getNameAsString();
        declare(file, Kind.TYPE, owner, owner, 0, Set.of(), type, type.getName());

        List<ClassOrInterfaceType> parents = new ArrayList<>();
        if (type instanceof ClassOrInterfaceDeclaration declaration) {
            parents.addAll(declaration.getExtendedTypes());
            parents.addAll(declaration.getImplementedTypes());
        } else if (type instanceof EnumDeclaration declaration) {
            parents.addAll(declaration.getImplementedTypes());
            declaration.getEntries().forEach(entry -> declare(file, Kind.FIELD, owner, entry.getNameAsString(),
                    0, Set.of(), entry, entry.getName()));
        } else if (type instanceof RecordDeclaration declaration) {
            parents.addAll(declaration.getImplementedTypes());
            declaration.getParameters().forEach(component -> declare(file, Kind.FIELD, owner,
                    component.getNameAsString(), 0, typeNames(component.getType()), component, component.getName()));
        }
        parents.forEach(parent -> supertypes.add(
                new Reference(owner, parent.getNameAsString(), location(file, parent))));

        for (BodyDeclaration<?> member : type.getMembers()) {
            if (member instanceof FieldDeclaration field) {
                field.getVariables().forEach(variable -> declare(file, Kind.FIELD, owner,
                        variable.getNameAsString(), 0, typeNames(variable.getType()), field, variable.getName()));
            } else if (member instanceof MethodDeclaration method) {
                declare(file, Kind.METHOD, owner, method.getNameAsString(), method.getParameters().size(),
                        Set.of(), method, method.getName());
            } else if (member instanceof ConstructorDeclaration constructor) {
                declare(file, Kind.METHOD, owner, owner, constructor.getParameters().size(),
                        Set.of(), constructor, constructor.getName());
            }
        }

        type.findAll(ClassOrInterfaceType.class).forEach(used -> usages.add(
                new Reference(owner, used.getNameAsString(), location(file, used))));
        // Static calls such as Planet.create() name a type without a type node.
        type.findAll(NameExpr.class).forEach(used -> usages.add(
                new Reference(owner, used.getNameAsString(), location(file, used))));
    }

    private void declare(String file, Kind kind, String owner, String name, int params, Set<String> typeNames,
            Node whole, Node nameNode) {
        int first = whole.getRange().map(r -> r.begin.line).orElse(1);
        int last = whole.getRange().map(r -> r.end.line).orElse(first);
        declarations.add(new Declaration(kind, owner, name, params, typeNames,
                location(file, nameNode), first, last));
    }

    private static Location location(String file, Node node) {
        return new Location(file, node.getRange().map(r -> r.begin.line).orElse(1));
    }

    private static Set<String> typeNames(Node type) {
        Set<String> names = new LinkedHashSet<>();
        type.findAll(ClassOrInterfaceType.class).stream()
                .map(NodeWithSimpleName::getNameAsString)
                .forEach(names::add);
        return names;
    }

    public List<Declaration> declarations() {
        return declarations;
    }

    public boolean hasType(String name) {
        return declarations.stream().anyMatch(d -> d.kind() == Kind.TYPE && d.name().equals(name));
    }

    public List<Reference> supertypes(String from, String to) {
        return supertypes.stream().filter(r -> r.from().equals(from) && r.to().equals(to)).toList();
    }

    public Reference firstUsage(String from, String to) {
        return usages.stream()
                .filter(r -> r.from().equals(from) && r.to().equals(to))
                .min(Comparator.comparingInt(r -> r.location().line()))
                .orElse(null);
    }

    /** The innermost declaration containing a line, or null. */
    public Declaration declarationAt(String file, int line) {
        return declarations.stream()
                .filter(d -> d.location().file().equals(file) && d.firstLine() <= line && line <= d.lastLine())
                .min(Comparator.comparingInt(d -> d.lastLine() - d.firstLine()))
                .orElse(null);
    }

    public List<String> unparsedFiles() {
        return unparsedFiles;
    }
}
