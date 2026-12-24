/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.html.DialogAction.FollowScriptLink;
import app.l2nx.highfive.html.DialogLinks;
import app.l2nx.highfive.html.HtmlActionScope;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.view.HtmlDialogShown;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Names a shown page by its text, not by what the script asked for, so two APIs give the same record.
 * A page the script changed before showing has only a hash.
 */
final class QuestPages {
    private static final List<String> SHARED = List.of("data/html/noquest.htm", "data/html/alreadycompleted.htm");
    // Handles start at 0x10000000 and differ from run to run.
    private static final Pattern HANDLE = Pattern.compile("(?<!\\d)\\d{9,10}(?!\\d)");
    private static final Pattern LINK = Pattern.compile("=\"bypass\\s+(?:-h\\s+)?([^\"]*)\"", Pattern.CASE_INSENSITIVE);
    private static final String MASK = "#";

    private final Map<String, String> names = new HashMap<>();
    private final String playerName;

    /** World loop only: the page cache is read there. */
    QuestPages(Path folder, String playerName) {
        this.playerName = playerName;
        for (Path page : pagesIn(folder)) {
            add(page.toString().replace('\\', '/'), page.getFileName().toString());
        }
        SHARED.forEach(page -> add(page, page));
    }

    static List<Path> pagesIn(Path folder) {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file ->
                            file.toString().endsWith(".htm") || file.toString().endsWith(".html"))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String masked(String text) {
        return HANDLE.matcher(text).replaceAll(MASK);
    }

    /** The quest window of the client is another one than the window of the NPC. */
    String nameOf(HtmlDialogShown page) {
        final String text = masked(page.html());
        final String name = names.get(text);
        final String window = page.scope() == HtmlActionScope.NPC_QUEST_HTML ? "quest " : "";
        return window + (name != null ? name : "text:" + UUID.nameUUIDFromBytes(text.getBytes(StandardCharsets.UTF_8)));
    }

    /** What the player can click on the page and the script then answers. */
    static Set<String> eventsOn(HtmlDialogShown page, String questName) {
        final Set<String> events = new LinkedHashSet<>();
        final Matcher link = LINK.matcher(page.html());
        while (link.find()) {
            // What the player types into an input has no end.
            if ((link.group(1).indexOf(HtmlDialog.VAR_PARAM_START_CHAR) < 0)
                    && (DialogLinks.parse(link.group(1)) instanceof FollowScriptLink event)
                    && event.script().equals(questName)) {
                events.add(event.event());
            }
        }
        return events;
    }

    private void add(String path, String name) {
        final String content = HtmCache.getInstance().getHtm(null, path);
        if (content != null) {
            final HtmlDialog dialog = new HtmlDialog(content.replace("%objectId%", MASK));
            dialog.replace("%playername%", playerName);
            // Two files of one text: the first name stands for both.
            names.putIfAbsent(masked(dialog.getHtml()), name);
        }
    }
}
