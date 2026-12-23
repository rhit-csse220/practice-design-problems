package edu.rosehulman.csse220.umlviewer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Connects diagram elements to code, in both directions. Nothing is guessed when names do not match. */
public final class LinkResolver {

    public record Target(String label, CodeIndex.Location location) {
    }

    /** @param message why there are no targets; empty otherwise */
    public record Resolution(List<Target> targets, String message) {
    }

    private final CodeIndex code;

    public LinkResolver(CodeIndex code) {
        this.code = code;
    }

    public Resolution resolve(DiagramElement element) {
        if (element instanceof DiagramElement.ClassBox box) {
            return type(box.name());
        }
        if (element instanceof DiagramElement.Member member) {
            return member(member);
        }
        return relation((DiagramElement.Relation) element);
    }

    private Resolution type(String name) {
        List<Target> targets = code.declarations().stream()
                .filter(d -> d.kind() == CodeIndex.Kind.TYPE && d.name().equals(name))
                .map(d -> new Target(name, d.location()))
                .toList();
        return result(targets, "No class " + name + " in the code");
    }

    private Resolution member(DiagramElement.Member member) {
        if (!code.hasType(member.owner())) {
            return result(List.of(), "No class " + member.owner() + " in the code");
        }
        MemberLabel label = MemberLabel.parse(member.text());
        CodeIndex.Kind kind = label.method() ? CodeIndex.Kind.METHOD : CodeIndex.Kind.FIELD;
        List<CodeIndex.Declaration> named = code.declarations().stream()
                .filter(d -> d.kind() == kind && d.owner().equals(member.owner()) && d.name().equals(label.name()))
                .toList();
        List<CodeIndex.Declaration> sameArity = named.stream().filter(d -> d.params() == label.params()).toList();
        if (label.method() && !sameArity.isEmpty()) {
            named = sameArity;
        }
        List<Target> targets = named.stream()
                .map(d -> new Target(d.owner() + "." + d.name() + (label.method() ? "(" + d.params() + " parameters)" : ""),
                        d.location()))
                .toList();
        return result(targets, "No " + (label.method() ? "method " : "field ") + label.name() + " in " + member.owner());
    }

    private Resolution relation(DiagramElement.Relation relation) {
        String a = relation.first();
        String b = relation.second();
        Set<Target> targets = new LinkedHashSet<>();
        addTargets(targets, relation.kind(), a, b);
        addTargets(targets, relation.kind(), b, a);
        String message = switch (relation.kind()) {
            case ASSOCIATION -> "No field connects " + a + " and " + b;
            case INHERITANCE -> "No extends or implements connects " + a + " and " + b;
            case DEPENDENCY -> "Neither " + a + " nor " + b + " mentions the other";
        };
        return result(List.copyOf(targets), message);
    }

    private void addTargets(Set<Target> targets, DiagramElement.Kind kind, String from, String to) {
        switch (kind) {
            case ASSOCIATION -> code.declarations().stream()
                    .filter(d -> d.kind() == CodeIndex.Kind.FIELD && d.owner().equals(from)
                            && d.typeNames().contains(to))
                    .forEach(d -> targets.add(new Target(from + "." + d.name(), d.location())));
            case INHERITANCE -> code.supertypes(from, to)
                    .forEach(r -> targets.add(new Target(from + " → " + to, r.location())));
            case DEPENDENCY -> {
                CodeIndex.Reference use = code.firstUsage(from, to);
                if (use != null) {
                    targets.add(new Target(from + " uses " + to, use.location()));
                }
            }
        }
    }

    private static Resolution result(List<Target> targets, String message) {
        return new Resolution(targets, targets.isEmpty() ? message : "");
    }

    /**
     * The diagram elements for a line of code: the member's row if the diagram lists it; for an unlisted
     * field, the arrows it implements; otherwise the class.
     */
    public List<DiagramElement> elementsFor(String file, int line, List<DiagramElement> diagram) {
        CodeIndex.Declaration declaration = code.declarationAt(file, line);
        if (declaration == null) {
            return List.of();
        }
        if (declaration.kind() != CodeIndex.Kind.TYPE) {
            List<DiagramElement> matches = new ArrayList<>();
            for (DiagramElement element : diagram) {
                if (element instanceof DiagramElement.Member member && member.owner().equals(declaration.owner())
                        && resolve(member).targets().stream()
                                .anyMatch(t -> t.location().equals(declaration.location()))) {
                    matches.add(element);
                }
            }
            if (matches.isEmpty() && declaration.kind() == CodeIndex.Kind.FIELD) {
                for (DiagramElement element : diagram) {
                    if (element instanceof DiagramElement.Relation relation
                            && relation.kind() == DiagramElement.Kind.ASSOCIATION
                            && resolve(relation).targets().stream()
                                    .anyMatch(t -> t.location().equals(declaration.location()))) {
                        matches.add(element);
                    }
                }
            }
            if (!matches.isEmpty()) {
                return matches;
            }
        }
        return diagram.stream()
                .filter(e -> e instanceof DiagramElement.ClassBox box && box.name().equals(declaration.owner()))
                .toList();
    }
}
