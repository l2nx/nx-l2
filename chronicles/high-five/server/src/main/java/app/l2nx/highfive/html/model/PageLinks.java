/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.html.model;

import app.l2nx.highfive.html.DialogAction;
import app.l2nx.highfive.html.DialogAction.AdminCommand;
import app.l2nx.highfive.html.DialogLinks;
import app.l2nx.highfive.html.HtmlDialog;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

/** What the finished page offers: its links, and the write forms of a community board page. */
@Slf4j
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class PageLinks {
    public static final PageLinks NONE = new PageLinks(Map.of(), List.of(), List.of());

    /** The largest page of the datapack, the geodata editor, has 209. */
    private static final int MAX_LINKS = 500;

    private static final int LOGGED_PAGE_LENGTH = 80;
    private static final String INPUT = String.valueOf(HtmlDialog.VAR_PARAM_START_CHAR);

    private static final Pattern LINK = Pattern.compile("=\"(bypass|link) ([^\"]*)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern FORM =
            Pattern.compile("action\\s*=\\s*\"write\\s+([^\"]*)\"", Pattern.CASE_INSENSITIVE);
    // Inside the tag of an input only: text of a player on the page may read "var=Name" too.
    private static final Pattern INPUT_NAME = Pattern.compile(
            "<(?:edit|multiedit|combobox)\\b[^>]*?\\bvar\\s*=\\s*\"?([^\"\\s>]+)", Pattern.CASE_INSENSITIVE);

    private final Map<String, OfferedLink> links;
    private final List<OfferedLink> linksWithInput;
    private final List<List<String>> forms;

    /** @param name for the log, {@code null} for a page built in code */
    public static PageLinks of(String page, String name) {
        final Map<String, OfferedLink> links = new HashMap<>();
        final List<OfferedLink> linksWithInput = new ArrayList<>();
        final Matcher found = LINK.matcher(page);
        for (int count = 1; found.find(); count++) {
            if (count > MAX_LINKS) {
                log.warn("A page offers more than {} links, the rest do nothing: {}", MAX_LINKS, named(page, name));
                break;
            }

            final String link = found.group(1).equalsIgnoreCase("link") ? link(found.group(2)) : bypass(found.group(2));
            // A link that is all input would admit every command.
            if ((link == null) || link.isEmpty() || link.startsWith(INPUT)) {
                log.warn("A page has a link [{}] that leads nowhere: {}", found.group(2), named(page, name));
                continue;
            }

            final OfferedLink offered = OfferedLink.of(link);
            if (offered.takesInput()) {
                linksWithInput.add(offered);
            } else {
                links.put(offered.text(), offered);
            }
        }
        return new PageLinks(links, linksWithInput, List.of());
    }

    /**
     * A board page also has write forms. The client sends the tokens of a form with every token that names an input of
     * the page replaced by the player's text, so such a token is kept as a mark.
     */
    public static PageLinks ofBoard(String page) {
        final Set<String> inputs = new HashSet<>();
        final Matcher input = INPUT_NAME.matcher(page);
        while (input.find()) {
            inputs.add(input.group(1));
        }

        final List<List<String>> forms = new ArrayList<>();
        final Matcher form = FORM.matcher(page);
        while (form.find()) {
            forms.add(Arrays.stream(form.group(1).trim().split("\\s+"))
                    .map(token -> inputs.contains(token) ? INPUT : token)
                    .toList());
        }
        final PageLinks plain = of(page, null);
        return new PageLinks(plain.links, plain.linksWithInput, forms);
    }

    /** @return {@code null} when the page does not offer the link */
    public OfferedLink find(String link) {
        final OfferedLink offered = links.get(link);
        if (offered != null) {
            return offered;
        }

        for (OfferedLink withInput : linksWithInput) {
            if (withInput.admitsWithInput(link)) {
                return withInput;
            }
        }
        return null;
    }

    /** Every fixed token has to match, an input admits any text. */
    public boolean admitsForm(List<String> tokens) {
        return forms.stream().anyMatch(form -> matches(form, tokens));
    }

    private static boolean matches(List<String> form, List<String> tokens) {
        if (form.size() != tokens.size()) {
            return false;
        }

        for (int i = 0; i < form.size(); i++) {
            if (!form.get(i).equals(INPUT) && !form.get(i).equals(tokens.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static String bypass(String text) {
        final String link = text.trim();
        // "-h" hides the window, the client does not send it.
        return StringUtils.startsWithIgnoreCase(link, "-h ") ? link.substring(3).trim() : link;
    }

    /** @return {@code null} for a path that leaves the pages */
    private static String link(String path) {
        return (path.isBlank() || path.contains("..")) ? null : "link " + path.trim();
    }

    public static String named(String page, String name) {
        return (name != null) ? name : StringUtils.abbreviate(page.replaceAll("\\s+", " "), LOGGED_PAGE_LENGTH);
    }

    /**
     * A link a page offered.
     *
     * @param text what the client sends back; with input, the fixed part before it
     * @param takesInput whether the client appends what the player typed
     */
    @Builder(toBuilder = true)
    public record OfferedLink(String text, DialogAction action, boolean takesInput) {
        static OfferedLink of(String link) {
            final int input = link.indexOf(HtmlDialog.VAR_PARAM_START_CHAR);
            final String text = (input < 0) ? link : link.substring(0, input);
            return builder()
                    .text(text)
                    .action(DialogLinks.parse(text))
                    .takesInput(input >= 0)
                    .build();
        }

        /** The text keeps the space before the input, so "cmd 1 $" does not admit "cmd 1234"; without it the input is empty. */
        boolean admitsWithInput(String link) {
            return link.startsWith(text) || link.equals(text.trim());
        }

        /** An admin command is a line of text with its input in it; the right to it is checked when it runs. */
        public DialogAction actionOf(String link) {
            return (action instanceof AdminCommand) ? DialogLinks.parse(link) : action;
        }

        /** @return {@code null} when the player typed nothing */
        public String inputOf(String link) {
            return (takesInput && link.startsWith(text)) ? StringUtils.trimToNull(link.substring(text.length())) : null;
        }
    }
}
