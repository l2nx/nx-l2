/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.boot.integration.recording.RecordedFight.Characters;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.html.DialogAction.FollowScriptLink;
import app.l2nx.highfive.html.DialogAction.TalkToScript;
import app.l2nx.highfive.html.DialogActionHandler;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillSee;
import app.l2nx.highfive.mechanics.script.LongTimeEvent;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.shape.Shapes;
import io.netty.buffer.ByteBufUtil;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.context.ApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

/** What the scripts of the events with dates do. A throwaway: it never goes into a train. */
public final class EventRecorder {
    private static final Pattern PAGE =
            Pattern.compile("^\\d+ hero gets 19(?:[0-9a-f]{8}|<\\w+>)((?:[0-9a-f]{4})*?)0000[0-9a-f]{8}$");
    private static final Pattern GOT = Pattern.compile("^\\d+ hero gets (.*)$");
    private static final int DAGGER = 10;
    private static final int ADENA = 57;
    private static final Pattern LINK = Pattern.compile("Script (\\w+) ([^\"]+)\"");

    private final ApplicationContext context;
    private final Characters characters;
    private final String script;
    private final List<String> out = new ArrayList<>();
    private final Set<Integer> told = new HashSet<>();

    private RecordedFight fight;
    private Player hero;
    private Npc npc;
    private int npcHandle;
    private long seed = 7;
    private String scene;

    private EventRecorder(ApplicationContext context, Characters characters, String script) {
        this.context = context;
        this.characters = characters;
        this.script = script;
    }

    public static List<String> record(ApplicationContext context, Characters characters, String script) {
        final EventRecorder recorder = new EventRecorder(context, characters, script);
        final Object event = eventOf(context, script);
        final boolean dated = event instanceof LongTimeEvent;
        if (dated) {
            // All dates of the datapack are past.
            ReflectionTestUtils.setField(event, "eventPeriod", true);
        }
        try {
            recorder.play();
        } finally {
            if (dated) {
                ReflectionTestUtils.setField(event, "eventPeriod", false);
            }
        }
        return recorder.out;
    }

    /** A converted script keeps it in what it does at the start of the server. */
    private static Object eventOf(ApplicationContext context, String script) {
        final Object old = ScriptManager.getInstance().getScript(script);
        if (old instanceof LongTimeEvent) {
            return old;
        }
        final java.util.Map<?, ?> all = (java.util.Map<?, ?>) ReflectionTestUtils.getField(
                context.getBean(app.l2nx.highfive.script.Scripts.class), "registrations");
        final Object registration = all.get(script);
        if (registration != null) {
            for (Object start : (List<?>) ReflectionTestUtils.getField(registration, "starts")) {
                for (java.lang.reflect.Field field : start.getClass().getDeclaredFields()) {
                    field.setAccessible(true);
                    try {
                        if (field.get(start) instanceof LongTimeEvent event) {
                            return event;
                        }
                    } catch (IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                }
            }
        }
        System.out.println("REC|" + script + "|NO DATES " + old);
        return old;
    }

    private void play() {
        switch (script) {
            case "FreyaCelebration" -> {
                for (int adena : new int[] {0, 1, 2, 100}) {
                    visit(13296, "adena" + adena, 85, () -> give(ADENA, adena), "give_potion", "nothing");
                }
                waiting(13296, () -> give(ADENA, 100), "give_potion", Duration.ofHours(20));
                full(13296, () -> give(ADENA, 100), "give_potion");
                for (int i = 1; i <= 60; i++) {
                    seeded(i, 13296, "snowball", () -> {}, () -> castAtNpc(9150 + (int) (seed % 7)));
                }
            }
            case "GiftOfVitality" -> {
                for (int level : new int[] {74, 75, 76}) {
                    for (PlayerClass played : List.of(PlayerClass.DREADNOUGHT, PlayerClass.ARCHMAGE)) {
                        played(4306, "level" + level + played, played, level, () -> {}, events("4306.htm"));
                    }
                }
                waiting(4306, () -> {}, "vitality", Duration.ofHours(5));
            }
            case "HeavyMedal" -> {
                final int[] badges = {0, 6399, 6400, 6401, 6402};
                final int[] prices = {5, 10, 20, 40, 40};
                for (int id : new int[] {31228, 31229}) {
                    for (int i = 0; i < badges.length; i++) {
                        final int badge = badges[i];
                        final int price = prices[i];
                        for (int medals : new int[] {0, price - 1, price, price + 1, 1000}) {
                            for (String asked : List.of("talk", "game", "heads", "tails")) {
                                for (int s = 1; s <= (medals >= price ? 6 : 1); s++) {
                                    seeded(
                                            s,
                                            id,
                                            "badge" + badge + "medals" + medals,
                                            () -> {
                                                give(badge, 1);
                                                give(6393, medals);
                                            },
                                            () -> note(asked, () -> click(asked)));
                                }
                            }
                        }
                    }
                    visit(id, "links", 85, () -> {}, events(id + ".htm"));
                }
            }
            case "L2Day" -> {
                final int[][] words = {
                    {3882, 3881, 3883, 3877, 3875, 3879, 3877, 3888},
                    {3883, 3876, 3886, 3884, 3878, 3887},
                    {3876, 3880, 3885, 3884, 3883, 3881, 3876, 3882, 3877}
                };
                final String[] asked = {"collect_l2", "collect_nc", "collect_ch"};
                for (int w = 0; w < words.length; w++) {
                    final int[] word = words[w];
                    final String link = asked[w];
                    visit(31854, "none", 85, () -> {}, link);
                    for (int missing : Arrays.stream(word).distinct().toArray()) {
                        visit(
                                31854,
                                "without" + missing,
                                85,
                                () -> Arrays.stream(word)
                                        .filter(letter -> letter != missing)
                                        .forEach(l -> give(l, 1)),
                                link);
                    }
                    visit(
                            31854,
                            "eachOnce",
                            85,
                            () -> Arrays.stream(word).distinct().forEach(l -> give(l, 1)),
                            link);
                    visit(31854, "threeOfEach", 85, () -> Arrays.stream(word).forEach(l -> give(l, 3)), link, link);
                    full(31854, () -> Arrays.stream(word).forEach(l -> give(l, 1)), link);
                    for (int s = 1; s <= 120; s++) {
                        seeded(
                                s,
                                31854 + (s % 5),
                                "word",
                                () -> Arrays.stream(word).forEach(l -> give(l, 1)),
                                () -> note(link, () -> click(link)));
                    }
                }
                visit(31858, "links", 85, () -> {}, events("manager-1.htm"));
            }
            case "LoveYourGatekeeper" -> {
                for (int adena : new int[] {0, 9_999, 10_000, 50_000}) {
                    visit(32477, "adena" + adena, 85, () -> give(ADENA, adena), events("32477.htm"));
                }
                waiting(32477, () -> give(ADENA, 50_000), "transform_stick", Duration.ofHours(24));
                full(32477, () -> give(ADENA, 50_000), "transform_stick");
            }
            case "TheValentineEvent" -> {
                visit(4301, "comes", 85, () -> {}, events("4301.htm"));
                visit(4301, "again", 85, () -> {}, "4301-3.htm", "4301-3.htm");
                full(4301, () -> {}, "4301-3.htm");
            }
            case "CharacterBirthday" -> {
                visit(30006, "keeper", 85, () -> {}, events("32600-nohat.htm"));
                visit(32600, "noHat", 85, () -> {}, "change");
                visit(32600, "hat", 85, () -> give(10250, 1), "change");
                visit(32600, "hats", 85, () -> give(10250, 3), "change", "change");
            }
            case "WatermelonNinja" -> {
                visit(31860, "manager", 85, () -> {}, events("31860.htm"));
                for (int id : new int[] {13271, 13275}) {
                    for (int s = 1; s <= 60; s++) {
                        seeded(s, id, "nectar", () -> {}, () -> castAtNpc(2005));
                    }
                }
            }
            case "SavingSanta" -> {
                final List<String> links = new ArrayList<>(List.of(events("savingsanta.htm")));
                for (String more : List.of(
                        "buyTree", "buySpecialTree", "buyHat", "buySavingHat", "getWeapon", "HolidayFestival")) {
                    if (!links.contains(more)) {
                        links.add(more);
                    }
                }
                final String[] all = links.toArray(String[]::new);
                visit(31863, "nothing", 85, () -> {}, all);
                visit(31863, "ornaments", 85, this::ornaments, "Tree", "buyTree", "buyTree");
                for (int missing : new int[] {5556, 5557, 5558, 5559}) {
                    visit(31863, "without" + missing, 85, () -> ornamentsWithout(missing), "Tree", "buyTree");
                }
                for (int trees : new int[] {9, 10, 30}) {
                    visit(31863, "trees" + trees, 85, () -> give(5560, trees), all);
                }
                for (int adena : new int[] {49_999, 50_000, 100_000}) {
                    visit(31863, "adena" + adena, 85, () -> give(ADENA, adena), "SavingSantaHat", "buySavingHat");
                }
                for (int i = 1; i <= 14; i++) {
                    final String weapon = "weapon_" + i;
                    for (int ticket : new int[] {20107, 20108}) {
                        visit(31863, "ticket" + ticket, 85, () -> give(ticket, 1), "getWeapon", weapon, weapon);
                    }
                }
                visit(
                        31863,
                        "bothTickets",
                        85,
                        () -> {
                            give(20107, 1);
                            give(20108, 1);
                        },
                        "getWeapon",
                        "weapon_3",
                        "weapon_3");
                full(31863, this::ornaments, "buyTree");
            }
            default -> throw new IllegalArgumentException(script);
        }
    }

    private void ornamentsWithout(int missing) {
        give(5556, missing == 5556 ? 3 : 4);
        give(5557, missing == 5557 ? 3 : 4);
        give(5558, missing == 5558 ? 9 : 10);
        give(5559, missing == 5559 ? 0 : 1);
    }

    private void ornaments() {
        give(5556, 4);
        give(5557, 4);
        give(5558, 10);
        give(5559, 1);
    }

    /** The links of a page and of the pages behind it, as far as they are pages of the datapack. */
    private String[] events(String first) {
        final Path folder = Path.of("data/scripts/events", script);
        final Set<String> links = new LinkedHashSet<>();
        final Deque<String> pages = new ArrayDeque<>(List.of(first));
        while (!pages.isEmpty()) {
            final Path page = folder.resolve(pages.poll());
            if (!Files.exists(page)) {
                continue;
            }
            try {
                final Matcher link = LINK.matcher(Files.readString(page));
                while (link.find()) {
                    if (link.group(1).equals(script)
                            && links.add(link.group(2))
                            && link.group(2).contains(".htm")) {
                        pages.add(link.group(2));
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return links.toArray(String[]::new);
    }

    private void visit(int id, String who, int level, Runnable setUp, String... links) {
        played(id, who, PlayerClass.DREADNOUGHT, level, setUp, links);
    }

    private void played(int id, String who, PlayerClass played, int level, Runnable setUp, String... links) {
        scene = id + "/" + who + " ";
        scene(id, played, level, setUp, () -> {
            note("firstTalk", () -> npc.openTalk(hero, 0));
            note("talk", () -> follow("app.l2nx.highfive.quest.TalkToScriptHandler", new TalkToScript(script)));
            for (String link : links) {
                note(link, () -> click(link));
            }
        });
    }

    /** Asks, asks again at once, a minute before the time and after it. */
    private void waiting(int id, Runnable setUp, String link, Duration pause) {
        scene = id + "/waits ";
        scene(id, PlayerClass.DREADNOUGHT, 85, setUp, () -> {
            note(link, () -> click(link));
            note(link, () -> click(link));
            fight.skip(pause.minusMinutes(1));
            note(link, () -> click(link));
            fight.skip(Duration.ofMinutes(2));
            note(link, () -> click(link));
        });
    }

    private void full(int id, Runnable setUp, String link) {
        visit(
                id,
                "fullBag",
                85,
                () -> {
                    setUp.run();
                    while (hero.getInventory().getSize() < hero.getInventoryLimit()) {
                        fight.give(hero, DAGGER, 1);
                    }
                },
                link);
    }

    private void seeded(int number, int id, String who, Runnable setUp, Runnable playing) {
        seed = number;
        scene = id + "/" + who + "/seed" + number + " ";
        try {
            scene(id, PlayerClass.DREADNOUGHT, 85, setUp, playing);
        } finally {
            seed = 7;
        }
    }

    private void castAtNpc(int skill) {
        note("skill" + skill, () -> {
            hero.setTarget(npc);
            EventDispatcher.getInstance()
                    .notifyEvent(
                            new OnNpcSkillSee(
                                    npc,
                                    hero,
                                    SkillData.getInstance().getSkill(skill, 1),
                                    List.<WorldObject>of(npc),
                                    false),
                            npc);
        });
        fight.play(Duration.ofSeconds(1));
        fight.act(() -> out.add(scene + "near "
                + World.getVisibleObjects(hero, Npc.class).stream()
                        .filter(near -> (near.getId() >= 13_271) && (near.getId() <= 13_278))
                        .map(near -> near.getId() + "")
                        .sorted()
                        .toList()));
    }

    private void note(String what, Runnable work) {
        out.add(scene + what + " " + answer(work));
        fight.act(() -> out.add(scene + what + " " + state()));
    }

    private void give(int item, long count) {
        if ((item != 0) && (count > 0)) {
            fight.give(hero, item, count);
        }
    }

    private void click(String event) {
        follow("app.l2nx.highfive.script.FollowScriptLinkHandler", new FollowScriptLink(script, event));
    }

    private void scene(int id, PlayerClass played, int level, Runnable setUp, Runnable playing) {
        try {
            RecordedFight.stage(context, characters, seed, staged -> {
                fight = staged;
                try {
                    fight.act(() -> meet(id, played, level));
                    fight.act(setUp);
                    fight.play(Duration.ofMillis(100));
                    fight.record();
                    playing.run();
                } finally {
                    fight.act(() -> {
                        if (npc != null) {
                            npc.getSpawn().stopRespawn();
                            npc.deleteMe();
                        }
                    });
                }
            });
        } catch (RuntimeException | Error e) {
            Throwable cause = e;
            while (cause.getCause() != null) {
                cause = cause.getCause();
            }
            out.add(scene + "FAILED "
                    + cause.toString()
                            .lines()
                            .filter(line -> line.contains("Exception:"))
                            .findFirst()
                            .orElse(cause.getClass().getSimpleName()));
        }
    }

    private void meet(int id, PlayerClass played, int level) {
        npc = null;
        final Spawn known = SpawnTable.getInstance().getAnySpawn(id);
        final Location place =
                known == null ? new Location(0, 1, 0) : new Location(known.getX(), known.getY(), known.getZ());
        try {
            final Spawn spawn = new Spawn(id);
            spawn.setXYZ(place.getX(), place.getY(), place.getZ());
            spawn.setAmount(1);
            npc = spawn.doSpawn(false);
            spawn.stopRespawn();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        fight.name("npc", npc);
        npcHandle = npc.getObjectId();
        hero = fight.player("hero", played, level, 0);
        hero.setInvul(true);
        Lives.begin(hero);
        hero.teleToLocation(new Location(place.getX() + 40, place.getY(), place.getZ()), 0, 0);
        hero.onTeleported();
    }

    private String answer(Runnable work) {
        final int from = fight.recorded();
        try {
            fight.act(work);
        } catch (IllegalStateException e) {
            final Throwable cause = e.getCause() == null ? e : e.getCause();
            return "THREW " + cause.getClass().getSimpleName();
        }
        fight.play(Duration.ofMillis(100));
        final List<String> got = new ArrayList<>();
        for (String line : fight.since(from)) {
            final Matcher page = PAGE.matcher(line);
            final Matcher any = GOT.matcher(line);
            if (page.matches()) {
                got.add(page(page.group(1)));
            } else if (any.matches()) {
                got.add(brief(any.group(1)));
            }
        }
        return got.isEmpty() ? "NOTHING" : String.join(" ", got);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void follow(String handler, app.l2nx.highfive.html.DialogAction action) {
        final DialogActionHandler bean = context.getBeansOfType(DialogActionHandler.class).values().stream()
                .filter(one -> one.getClass().getName().equals(handler))
                .findFirst()
                .orElseThrow();
        bean.follow(hero, npc, action, null);
    }

    /** Messages, sounds and what is cast in full, of the rest only what it is. */
    private static String brief(String packet) {
        if (packet.startsWith("fe")) {
            return packet.substring(0, 6);
        }
        final String opcode = packet.substring(0, 2);
        return switch (opcode) {
            case "62", "9e", "48", "27", "30" -> packet;
            default -> opcode;
        };
    }

    private String page(String hex) {
        final String text = new String(ByteBufUtil.decodeHexDump(hex), StandardCharsets.UTF_16LE)
                .replaceAll("\\s+", " ")
                .replace(Integer.toString(npcHandle), "N");
        if (told.add(text.hashCode())) {
            out.add("page " + Integer.toHexString(text.hashCode()) + " " + text);
        }
        return "page:" + Integer.toHexString(text.hashCode());
    }

    private String state() {
        final Map<String, Long> items = new TreeMap<>();
        hero.getInventory().getItems().stream()
                .filter(item -> item.getId() != DAGGER)
                .forEach(item -> items.merge(
                        item.getId() + (item.getEnchantLevel() > 0 ? "+" + item.getEnchantLevel() : ""),
                        item.getCount(),
                        Long::sum));
        return "state items " + items + " shape " + Shapes.isTransformed(hero) + " buffs "
                + hero.getEffectList().getBuffs().stream()
                        .map(buff -> buff.getSkill().getId())
                        .sorted()
                        .toList()
                + " npc " + (npc.isDead() ? "dead" : npc.isSpawned() ? "there" : "gone");
    }
}
