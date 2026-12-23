package edu.rosehulman.csse220.umlviewer;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The parts of a UML member row needed to find it in code.
 *
 * @param params parameter count, meaningful only for methods
 */
public record MemberLabel(String name, boolean method, int params) {

    private static final Pattern LAST_IDENTIFIER = Pattern.compile("([\\p{javaJavaIdentifierPart}]+)[^\\p{javaJavaIdentifierPart}]*$");

    /** Accepts forms such as "name", "- kids : List&lt;Kid&gt;", "void add(Kid)" and "getSalary() : double". */
    public static MemberLabel parse(String row) {
        String text = row.replaceAll("\\{[^}]*}", "").strip().replaceFirst("^[-+#~]\\s*", "");
        int open = text.indexOf('(');
        if (open >= 0) {
            int close = text.lastIndexOf(')');
            String inside = text.substring(open + 1, close > open ? close : text.length());
            return new MemberLabel(lastIdentifier(text.substring(0, open)), true, count(inside));
        }
        String declared = text.split("[:=]", 2)[0];
        return new MemberLabel(lastIdentifier(declared), false, 0);
    }

    private static String lastIdentifier(String text) {
        Matcher matcher = LAST_IDENTIFIER.matcher(text);
        return matcher.find() ? matcher.group(1) : "";
    }

    private static int count(String parameters) {
        if (parameters.isBlank()) {
            return 0;
        }
        int count = 1;
        int depth = 0;
        for (char c : parameters.toCharArray()) {
            if (c == '<') {
                depth++;
            } else if (c == '>') {
                depth--;
            } else if (c == ',' && depth == 0) {
                count++;
            }
        }
        return count;
    }
}
