/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What the source of a script says about the events it answers and the pages it opens. */
final class ScriptSource {
    private static final Pattern COMMENT = Pattern.compile("(?m)^\\s*(//|/?\\*).*$|\\s//\\s.*$");
    private static final Pattern LITERAL = Pattern.compile("\"((?:[^\"\\\\\n]|\\\\.)*)\"");
    private static final Pattern PAGE = Pattern.compile("(\\S+)\\s*\"([^\"\\s%-][^\"\\s%]*\\.html?)\"");
    private static final Pattern PAGE_EVENT = Pattern.compile("\\S+\\.html?");
    private static final Pattern NUMBERS = Pattern.compile("-?\\d+([;_ ].*)?");
    private static final Pattern ON_EVENT =
            Pattern.compile("String onEvent\\(\\s*String (\\w+)[^)]*\\)[^{]*\\{\n(.*?)\n    }\n", Pattern.DOTALL);

    private final String code;
    private final Set<String> literals = new HashSet<>();
    private boolean answersEverything;
    private boolean opensThePageItIsAskedFor;

    ScriptSource(String source) {
        code = COMMENT.matcher(source.replace("\r", "")).replaceAll("");
        final Matcher literal = LITERAL.matcher(code);
        while (literal.find()) {
            literals.add(literal.group(1).toLowerCase(Locale.ROOT));
        }
        final Matcher onEvent = ON_EVENT.matcher(code);
        while (onEvent.find()) {
            final String event = "\\b" + onEvent.group(1) + "\\b";
            final String body = onEvent.group(2);
            answersEverything |= !Pattern.compile(event).matcher(body).find();
            opensThePageItIsAskedFor |= Pattern.compile("(?m)^ {8}(String |final String )?(\\w+ = |return )" + event
                            + ";"
                            + "|default: \\{\\s*(\\w+ = |return )" + event + ";|default -> " + event + ";|" + event
                            + "\\.(endsWith|contains)\\(\"\\.htm")
                    .matcher(body)
                    .find();
        }
    }

    /** A script of the new API. */
    boolean registersItsLinks() {
        return code.contains("(ScriptRegistration on)");
    }

    boolean answers(String event) {
        final String asked = event.toLowerCase(Locale.ROOT);
        if (answersEverything || literals.contains(asked)) {
            return true;
        }
        if (PAGE_EVENT.matcher(asked).matches()) {
            return opensThePageItIsAskedFor || opensABuiltPage(asked);
        }
        return literals.contains(asked.split(" ")[0])
                || literals.stream().anyMatch(literal -> literal.length() > 2 && asked.startsWith(literal))
                || (NUMBERS.matcher(asked).matches() && (code.contains("parseInt(") || code.contains("isNumeric(")));
    }

    boolean compares(String event) {
        return literals.contains(event.toLowerCase(Locale.ROOT));
    }

    /** The name is put together from the id of the NPC and an ending. */
    private boolean opensABuiltPage(String page) {
        return Pattern.compile("\\+\\s*\"([^\"\\s]*\\.html?)\"")
                .matcher(code)
                .results()
                .anyMatch(ending -> page.endsWith(ending.group(1)));
    }

    /** The pages named in full: an ending says nothing without the id before it, an event is no page. */
    Set<String> pages(Set<String> events) {
        final Set<String> pages = new TreeSet<>();
        final Matcher page = PAGE.matcher(code);
        while (page.find()) {
            final String before = page.group(1);
            final String name = page.group(2);
            final boolean compared =
                    before.equals("case") || before.matches(".*(equals(IgnoreCase)?\\(|\\blink\\(\\w+,)");
            if (!before.matches(".*(\\+=?|notifyEvent\\()") && !(compared && events.contains(name))) {
                pages.add(name);
            }
        }
        return pages;
    }
}
