/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.html.DialogAction;
import app.l2nx.highfive.html.DialogAction.FollowScriptLink;
import app.l2nx.highfive.html.DialogAction.ListPremiumItems;
import app.l2nx.highfive.html.DialogAction.OpenMultisell;
import app.l2nx.highfive.html.DialogAction.OpenPage;
import app.l2nx.highfive.html.DialogAction.OpenShop;
import app.l2nx.highfive.html.DialogAction.OpenTalk;
import app.l2nx.highfive.html.DialogAction.TalkToScript;
import app.l2nx.highfive.html.DialogAction.Unparsed;
import app.l2nx.highfive.html.DialogLinks;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

/**
 * Reads every link of every page and every page a script names: a player gets an answer to each of them. Whether a
 * script answers is read off its source, since most of them can only run in the whole server.
 */
class PageLinksOfTheDatapackTest {
    /** Commands no action type covers yet; the number only goes down. */
    private static final int UNPARSED = 2_675;

    private static final Pattern LINK = Pattern.compile("=\"(bypass|link) ([^\"]*)\"", Pattern.CASE_INSENSITIVE);
    private static final Path DATA = Path.of("data");
    private static final Path SCRIPTS = Path.of("../scripts/src/main/java");
    private static final Path SERVER = Path.of("../server/src/main/java");
    private static final Pattern PAGE_OF_AN_NPC = Pattern.compile("(\\d{4,6})\\D.*");
    private static final Pattern SUPERCLASS = Pattern.compile("class \\w+ extends (\\w+)");
    // Its pages lie with the scripts that take it.
    private static final Pattern SHARED_PART = Pattern.compile("private final (\\w+) \\w+;");
    private static final Pattern WORD = Pattern.compile("\"([^\" ;:?\\n]+)");

    private static final List<Offer> OFFERS = new ArrayList<>();

    private record Offer(String page, DialogAction action) {
        /** The NPC of the page, or 0. */
        int npcId() {
            final Matcher name = PAGE_OF_AN_NPC.matcher(page.substring(page.lastIndexOf('/') + 1));
            return name.matches() ? Integer.parseInt(name.group(1)) : 0;
        }
    }

    @BeforeAll
    static void readEveryPage() throws IOException {
        for (Path page : files(DATA, ".htm", ".html")) {
            final Matcher link = LINK.matcher(Files.readString(page, StandardCharsets.UTF_8));
            while (link.find()) {
                OFFERS.add(new Offer(
                        DATA.relativize(page).toString().replace('\\', '/'), action(link.group(1), link.group(2))));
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
    void theDimensionalMerchant_shouldOfferTheItemsThatWait() {
        assertThat(OFFERS)
                .filteredOn(offer -> offer.action() instanceof ListPremiumItems)
                .extracting(Offer::page)
                .containsExactly("html/warehouse/32478.htm");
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
                .filteredOn(offer -> offer.action() instanceof FollowScriptLink(String _, String event)
                        && event.matches("(exc_)?multisell \\d+")
                        && !lists.contains(Integer.parseInt(event.substring(event.indexOf(' ') + 1))))
                .isEmpty();
    }

    @Test
    void everyScript_shouldExistAndAnswerTheEvent() throws IOException {
        final Map<String, List<Path>> scripts =
                files(SCRIPTS, ".java").stream().collect(Collectors.groupingBy(PageLinksOfTheDatapackTest::stem));
        final Map<String, ScriptSource> sources = new HashMap<>();
        final Set<String> pages = pages();

        final List<Offer> unanswered = new ArrayList<>();
        for (Offer offer : OFFERS) {
            final String script;
            final String event;
            switch (offer.action()) {
                case TalkToScript(String name) -> {
                    script = name;
                    event = "";
                }
                case FollowScriptLink(String name, String asked) -> {
                    script = name;
                    event = asked;
                }
                default -> {
                    continue;
                }
            }
            if (script.contains("%") || event.contains("%")) {
                continue;
            }
            if (!scripts.containsKey(script)) {
                unanswered.add(offer);
            } else if (!event.isEmpty()) {
                final ScriptSource source = sources.computeIfAbsent(script, _ -> source(scripts, script));
                // What a script registers is asked on a started server; its source may put a link together.
                if (source.registersItsLinks()) {
                    continue;
                }
                // A script that does not know the event opens the page of that name.
                final boolean opened = !event.matches("\\S+\\.html?")
                        || source.compares(event)
                        || pageOf(pages, scripts.get(script), script, event);
                if (!opened || !source.answers(event)) {
                    unanswered.add(offer);
                }
            }
        }

        assertThat(unanswered).isEmpty();
    }

    @Test
    void everyPageAScriptNames_shouldExistUnderExactlyThisName() throws IOException {
        final Set<String> pages = pages();
        final Set<String> events = OFFERS.stream()
                .map(Offer::action)
                .<String>mapMulti((action, sink) -> {
                    if (action instanceof FollowScriptLink(String _, String event)) {
                        sink.accept(event);
                    }
                })
                .collect(Collectors.toSet());
        final Map<String, List<Path>> heirs = new HashMap<>();
        for (Path file : files(SCRIPTS, ".java")) {
            final String code = read(file);
            Stream.of(SUPERCLASS, SHARED_PART)
                    .flatMap(user -> user.matcher(code).results())
                    .forEach(used -> heirs.computeIfAbsent(used.group(1), _ -> new ArrayList<>())
                            .add(file));
        }

        final List<String> missing = new ArrayList<>();
        for (Path file : files(SCRIPTS, ".java")) {
            final String script = stem(file);
            final List<Path> folders = new ArrayList<>(heirs.getOrDefault(script, List.of()));
            folders.add(file);
            for (String page : new ScriptSource(read(file)).pages(events)) {
                if (!pageOf(pages, folders, script, page)) {
                    missing.add(script + ": " + page);
                }
            }
        }

        assertThat(missing).isEmpty();
    }

    @Test
    void everyFurtherPageOfAnNpc_shouldExist() throws IOException {
        final Set<String> names = pages().stream()
                .filter(page -> page.startsWith("html/"))
                .map(page -> page.substring(page.lastIndexOf('/') + 1))
                .collect(Collectors.toSet());

        assertThat(OFFERS)
                .filteredOn(offer -> offer.action() instanceof OpenTalk(int page)
                        && page > 0
                        && offer.npcId() > 0
                        && !names.contains(offer.npcId() + "-" + page + ".htm")
                        && !names.contains(offer.npcId() + "-0" + page + ".htm"))
                .isEmpty();
    }

    @Test
    void everyTeleport_shouldBeInTheListOfItsNpc() throws IOException {
        final Map<String, Integer> places = new HashMap<>();
        for (Path file : files(DATA.resolve("teleporters"), ".xml")) {
            for (Element npc : children(xml(file), "npc")) {
                for (Element list : children(npc, "teleport")) {
                    final String name =
                            list.hasAttribute("name") ? list.getAttribute("name") : list.getAttribute("type");
                    places.put(
                            npc.getAttribute("id") + " " + name,
                            children(list, "location").size());
                }
            }
        }

        assertThat(OFFERS)
                .filteredOn(offer -> {
                    if (offer.npcId() == 0 || !(offer.action() instanceof Unparsed(String command))) {
                        return false;
                    }
                    final String[] words =
                            command.replaceFirst("^npc_\\d+_", "").split(" ");
                    if (!words[0].equals("teleport") && !words[0].equals("showTeleports")) {
                        return false;
                    }
                    final String list = words.length > 1 ? words[1] : "NORMAL";
                    final int place = words.length > 2 ? Integer.parseInt(words[2]) : 0;
                    return places.getOrDefault(offer.npcId() + " " + list, 0) <= place;
                })
                .isEmpty();
    }

    /** Catches a command of another server or a misspelt one, not one that this NPC does not answer. */
    @Test
    void everyCommandWithoutAnActionType_shouldBeAWordOfTheServer() throws IOException {
        final Set<String> words = new HashSet<>();
        for (Path folder : List.of(SCRIPTS, SERVER)) {
            for (Path file : files(folder, ".java")) {
                WORD.matcher(read(file))
                        .results()
                        .forEach(word -> words.add(word.group(1).toLowerCase(Locale.ROOT)));
            }
        }

        assertThat(OFFERS)
                .filteredOn(offer -> {
                    if (!(offer.action() instanceof Unparsed(String command))) {
                        return false;
                    }
                    final String word = command.replaceFirst("^(npc|item)_\\d+_", "")
                            .split("[ ;:?]")[0]
                            .toLowerCase(Locale.ROOT);
                    return !word.matches("-?\\d+") && !word.contains("%") && !words.contains(word);
                })
                .isEmpty();
    }

    /** The source of a script with those of the scripts it extends. */
    private static ScriptSource source(Map<String, List<Path>> scripts, String script) {
        final StringBuilder source = new StringBuilder();
        String name = script;
        while (scripts.containsKey(name)) {
            final String code = scripts.get(name).stream()
                    .map(PageLinksOfTheDatapackTest::read)
                    .collect(Collectors.joining());
            source.append(code);
            final Matcher superclass = SUPERCLASS.matcher(code);
            name = superclass.find() ? superclass.group(1) : null;
        }
        return new ScriptSource(source.toString());
    }

    /** Where a script looks a page up; the name has to match to the letter, also on Windows. */
    private static boolean pageOf(Set<String> pages, List<Path> sources, String script, String page) {
        if (page.startsWith("data/")) {
            return pages.contains(page.substring("data/".length()));
        }
        return pages.contains("scripts/quests/" + script + "/" + page)
                || pages.contains("html/admin/" + page)
                || sources.stream().anyMatch(source -> {
                    final String path = source.getParent().toString().replace('\\', '/');
                    return pages.contains(
                            path.substring(path.indexOf("highfive/") + "highfive/".length()) + "/" + page);
                });
    }

    private static Set<String> pages() throws IOException {
        return files(DATA, ".htm", ".html").stream()
                .map(page -> DATA.relativize(page).toString().replace('\\', '/'))
                .collect(Collectors.toSet());
    }

    private static Element xml(Path file) {
        try {
            return DocumentBuilderFactory.newInstance()
                    .newDocumentBuilder()
                    .parse(file.toFile())
                    .getDocumentElement();
        } catch (IOException | ParserConfigurationException | SAXException e) {
            throw new IllegalStateException("Cannot read " + file, e);
        }
    }

    private static List<Element> children(Element parent, String name) {
        final List<Element> children = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && element.getTagName().equals(name)) {
                children.add(element);
            }
        }
        return children;
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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
