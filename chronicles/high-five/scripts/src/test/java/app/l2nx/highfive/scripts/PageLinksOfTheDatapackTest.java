/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.html.DialogAction;
import app.l2nx.highfive.html.DialogAction.OpenMultisell;
import app.l2nx.highfive.html.DialogAction.OpenPage;
import app.l2nx.highfive.html.DialogAction.OpenShop;
import app.l2nx.highfive.html.DialogAction.ScriptEvent;
import app.l2nx.highfive.html.DialogAction.TalkToScript;
import app.l2nx.highfive.html.DialogAction.Unparsed;
import app.l2nx.highfive.html.DialogLinks;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Reads every link of every page, so a page cannot point at a list, a page or a script that is not there. */
class PageLinksOfTheDatapackTest {
    /** Commands no action type covers yet; the number only goes down. */
    private static final int UNPARSED = 2_703;

    /** Scripts the server does not have; the set only gets smaller. */
    private static final Set<String> MISSING_SCRIPTS = Set.of(
            "225_TestOfSearcher",
            "HallOfSuffering",
            "IceFairySirra",
            "NewbieCoupons",
            "NewbieTravelToken",
            "NpcLocationInfo",
            "Stage1");

    private static final Pattern LINK = Pattern.compile("=\"(bypass|link) ([^\"]*)\"", Pattern.CASE_INSENSITIVE);
    private static final Path DATA = Path.of("data");
    private static final Path SCRIPTS = Path.of("../scripts/src/main/java");

    private static final List<Offer> OFFERS = new ArrayList<>();

    private record Offer(String page, DialogAction action) {}

    @BeforeAll
    static void readEveryPage() throws IOException {
        for (Path page : files(DATA, ".htm", ".html")) {
            final Matcher link = LINK.matcher(Files.readString(page, StandardCharsets.UTF_8));
            while (link.find()) {
                OFFERS.add(new Offer(DATA.relativize(page).toString(), action(link.group(1), link.group(2))));
            }
        }
    }

    @Test
    void everyLink_shouldHaveAnActionType_exceptThePinnedNumber() {
        assertThat(OFFERS)
                .filteredOn(offer -> offer.action() instanceof Unparsed)
                .hasSize(UNPARSED);
    }

    @Test
    void everyLinkToAPage_shouldFindIt() {
        assertThat(OFFERS)
                .filteredOn(offer -> offer.action() instanceof OpenPage(String path)
                        && !path.contains("%")
                        // The tutorial gives its links a meaning of its own.
                        && !path.startsWith("tutorial_close")
                        && Files.notExists(DATA.resolve("html").resolve(path)))
                .isEmpty();
    }

    @Test
    void everyShop_shouldHaveItsList() throws IOException {
        final Set<Integer> lists = numbers(DATA.resolve("buylists"));

        assertThat(OFFERS)
                .filteredOn(offer -> offer.action() instanceof OpenShop(int list) && !lists.contains(list))
                .isEmpty();
    }

    @Test
    void everyMultisell_shouldHaveItsList() throws IOException {
        final Set<Integer> lists = numbers(DATA.resolve("multisell"));

        assertThat(OFFERS)
                .filteredOn(
                        offer -> offer.action() instanceof OpenMultisell(int list, boolean _) && !lists.contains(list))
                .isEmpty();
        // The script of the page opens it, with the right it asks for.
        assertThat(OFFERS)
                .filteredOn(offer -> offer.action() instanceof ScriptEvent(String _, String event)
                        && event.matches("(exc_)?multisell \\d+")
                        && !lists.contains(Integer.parseInt(event.substring(event.indexOf(' ') + 1))))
                .isEmpty();
    }

    @Test
    void everyScript_shouldExist_exceptThePinnedOnes() throws IOException {
        final Set<String> scripts = files(SCRIPTS, ".java").stream()
                .map(PageLinksOfTheDatapackTest::stem)
                .collect(Collectors.toSet());

        final Set<String> missing = OFFERS.stream()
                .map(Offer::action)
                .<String>mapMulti((action, sink) -> {
                    switch (action) {
                        case TalkToScript(String script) -> sink.accept(script);
                        case ScriptEvent(String script, String _) -> sink.accept(script);
                        default -> {}
                    }
                })
                .filter(script -> !scripts.contains(script) && !script.contains("%"))
                .collect(Collectors.toSet());

        assertThat(missing).isEqualTo(MISSING_SCRIPTS);
    }

    private static DialogAction action(String kind, String text) {
        final String link = kind.equalsIgnoreCase("link") ? "link " + text : text.trim();
        return DialogLinks.parse(link.replaceFirst("(?i)^-h ", "").trim().replaceFirst("%\\w+%_", "1_"));
    }

    private static Set<Integer> numbers(Path lists) throws IOException {
        return files(lists, ".xml").stream()
                .map(PageLinksOfTheDatapackTest::stem)
                .map(Integer::valueOf)
                .collect(Collectors.toSet());
    }

    private static List<Path> files(Path folder, String... extensions) throws IOException {
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(file -> Stream.of(extensions).anyMatch(file.toString()::endsWith))
                    .toList();
        }
    }

    private static String stem(Path file) {
        final String name = file.getFileName().toString();
        return name.substring(0, name.lastIndexOf('.'));
    }
}
