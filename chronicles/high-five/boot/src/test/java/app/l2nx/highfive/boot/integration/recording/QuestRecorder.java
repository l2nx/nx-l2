/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.highfive.boot.integration.recording.QuestMove.Kind;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Onlookers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.view.HtmlDialogShown;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.events.Containers;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcFirstTalk;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillSee;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAttack;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableKill;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogout;
import app.l2nx.highfive.mechanics.events.holders.item.OnItemTalk;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestOfTheLog;
import app.l2nx.highfive.mechanics.script.QuestTimer;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.script.timers.TimerHolder;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.system.ReplicationMetrics;
import app.l2nx.highfive.replication.system.ReplicationProperties;
import app.l2nx.highfive.replication.system.StateReplication;
import app.l2nx.highfive.script.OldScriptEvents;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.Scripts;
import app.l2nx.highfive.skill.Casts;
import app.l2nx.highfive.skill.LastSkill;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Plays a quest as players do, one line per answer. Cases begin at points a player reaches ("reached") and
 * at each {@link QuestStart}, reachable or not. World loop, one pass: no timer of a case fires.
 */
final class QuestRecorder {
    private static final int LAST_QUEST_ID = 19_999;
    // A Monday noon, so the day of the week and the daily reset are the same in every run.
    private static final Instant NOW = Instant.parse("2026-01-05T12:00:00Z");
    private static final String RANDOM_ALGORITHM = "L64X128MixRandom";
    // A rewritten script may draw in another order, so an answer by chance is the set of the answers of many seeds.
    private static final int SEEDS = 64;
    // Stops a page that leads back to itself with one item more each time.
    private static final int MAX_LINKS_OF_CASE = 300;
    // A quest that can be repeated without an end has points without an end.
    private static final int MAX_POINTS = 1_000;
    private static final int KILLS_IN_VAIN = 60;
    // Some quests take trophies without a limit.
    private static final int MAX_KILLS_OF_HUNT = 5_000;
    private static final Duration LIMIT_OF_QUEST = Duration.ofHours(1);
    private static final ReplicationProperties REPLICATION = new ReplicationProperties(
            Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofMillis(10));
    private static final int FULL_HEALTH = 100;
    // On both sides of each share of health the scripts ask for.
    private static final List<Integer> HEALTH_IN_A_FIGHT = List.of(FULL_HEALTH, 75, 35, 25, 5);
    private static final int LOW_HEALTH = 25;
    // One no script asks for: Wind Strike.
    private static final int OTHER_SKILL = 1177;
    private static final String NPC_CLASSES = "app.l2nx.highfive.entity.actor.instance.";
    private static final String RESTART_TIME = "restartTime";

    private final Path sources;
    private final Scripts scripts;
    private final MeterRegistry meters;
    private final ReplicationMetrics replicationMetrics = new ReplicationMetrics(new SimpleMeterRegistry());
    private final Map<String, Double> failures = new HashMap<>();
    private final Clock wallClock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final Map<PlayerClass, QuestCharacter> characters = new EnumMap<>(PlayerClass.class);
    private final Set<String> questNames = new HashSet<>();
    /** {@code null} until a quest is played in a party. */
    private QuestCharacter member;

    private GameClock clock;
    private DrawnRandom random = generator("start");
    private long deadline;
    private WorldTimers worldTimers;
    private ScriptFailures scriptFailures;

    /** @param sources the source root of the scripts */
    QuestRecorder(Path sources, Scripts scripts, MeterRegistry meters) {
        this.sources = sources;
        this.scripts = scripts;
        this.meters = meters;
    }

    /** To call once, before any quest is recorded. */
    List<Quest> start() {
        // Later than anything the start of the world stamped, and the same for every case.
        clock = new FrozenClock(ClockBridge.gameMillis(), wallClock);
        final ScriptManager scripts = ScriptManager.getInstance();
        final List<Quest> quests = IntStream.rangeClosed(1, LAST_QUEST_ID)
                .mapToObj(scripts::getQuest)
                .filter(Objects::nonNull)
                .toList();
        questNames.addAll(scripts.getScripts().keySet());
        quests.forEach(quest -> questNames.add(quest.getName()));
        return quests;
    }

    /** What the server knows of a quest before anybody has begun it. */
    static String describe(Quest quest, Quests quests) {
        final int[] items = quest.getRegisteredItemIds();
        final Collection<?> daily = (Collection<?>) ReflectionTestUtils.getField(quests, "daily");
        return String.join(
                " | ",
                quest.getId() + " " + quest.getName(),
                "title " + quest.getNpcStringId(),
                daily.contains(quest.getName()) ? "daily" : "not daily",
                quest instanceof QuestOfTheLog ? "not abandonable" : "abandonable",
                "items "
                        + (items == null
                                ? List.of()
                                : Arrays.stream(items).sorted().boxed().toList()),
                "begins at " + QuestPlan.npcIds(quest.getListeners(), EventType.ON_NPC_QUEST_START),
                "talks at " + QuestPlan.npcIds(quest.getListeners(), EventType.ON_NPC_TALK));
    }

    QuestPlan plan(Quest quest) {
        return QuestPlan.of(quest, QuestSources.read(quest, sources), scripts);
    }

    /** A record without a single item given or taken compares nothing of such a quest. */
    boolean shouldMoveItems(Quest quest, QuestPlan plan) {
        return !plan.items().isEmpty() || QuestSources.moveItems(quest, sources);
    }

    boolean hidesParty(Quest quest) {
        return QuestSources.hidesParty(quest, sources);
    }

    /** Fails for a quest that takes longer than an hour, with the move it was at. */
    QuestRecord record(Quest quest, QuestPlan plan) {
        deadline = System.nanoTime() + LIMIT_OF_QUEST.toNanos();
        return bound(() -> {
            worldTimers = new WorldTimers();
            try (ScriptFailures logged = new ScriptFailures()) {
                scriptFailures = logged;
                return play(quest, plan);
            } finally {
                worldTimers.cancelAll();
            }
        });
    }

    private QuestRecord play(Quest quest, QuestPlan plan) {
        final Recording recording = Recording.builder()
                .quest(quest)
                .pages(new QuestPages(pagesOf(quest), QuestCharacter.NAME))
                .world(handlesOfTheWorld())
                .lines(new TreeSet<>())
                .followed(new HashSet<>())
                .notes(new TreeSet<>())
                .endless(new HashSet<>())
                .unanswered(new TreeSet<>())
                .build();
        final List<QuestMove> firstMoves = new ArrayList<>();
        plan.talks().forEach(npcId -> firstMoves.add(QuestMove.of(Kind.TALK, npcId)));
        plan.uses().forEach(itemId -> firstMoves.add(QuestMove.use(plan.talks().getFirst(), itemId)));
        plan.firstTalks().forEach(npcId -> firstMoves.add(QuestMove.of(Kind.FIRST_TALK, npcId)));
        plan.kills().forEach(npcId -> firstMoves.add(QuestMove.of(Kind.KILL, npcId)));
        final List<List<QuestMove>> fights;
        if (plan.hits() == null) {
            recording.notes().add("the plan is older than hits and skills, none is played");
            fights = List.of();
        } else {
            fights = fightsOf(plan);
            recording.unanswered().addAll(plan.hits());
            recording.unanswered().addAll(plan.casts());
        }
        final Set<QuestStart> starts = QuestStart.allOf(plan);
        for (QuestStart start : starts) {
            firstMoves.forEach(move -> explore(recording, start.toString(), start.point(), move));
            fights.forEach(fight -> fight(recording, start.toString(), start.point(), fight));
        }
        final List<QuestMove> movesInParty = plan.party() == PartyMoves.ALL
                ? firstMoves
                : firstMoves.stream().filter(move -> move.kind() == Kind.KILL).toList();
        for (QuestStart start : QuestStart.inPartyOf(plan)) {
            movesInParty.forEach(move -> explore(recording, start.toString(), start.point(), move));
            fights.forEach(fight -> fight(recording, start.toString(), start.point(), fight));
        }
        follow(recording, starts, firstMoves, fights);
        if (!recording.unanswered().isEmpty()) {
            recording.notes().add("no hit and no skill is answered by " + recording.unanswered());
        }

        final SortedSet<String> notReached = new TreeSet<>(plan.events());
        notReached.removeAll(recording.followed());
        return QuestRecord.builder()
                .lines(List.copyOf(recording.lines()))
                .notes(recording.notes())
                .notReached(notReached)
                .build();
    }

    /** Bare-handed from full health down, and with each weapon and each skill the script may ask for. The kill comes last. */
    private static List<List<QuestMove>> fightsOf(QuestPlan plan) {
        final List<List<QuestMove>> fights = new ArrayList<>();
        final Set<Integer> skills = new LinkedHashSet<>(plan.skills());
        skills.add(OTHER_SKILL);
        for (int npcId : plan.hits()) {
            final QuestMove hit = QuestMove.hit(npcId, FULL_HEALTH);
            fights.add(endedByKill(plan, HEALTH_IN_A_FIGHT.stream().map(health -> QuestMove.hit(npcId, health))));
            for (int skillId : plan.skills().isEmpty() ? Set.<Integer>of() : skills) {
                final QuestMove hitWithSkill = hit.withSkill(skillId);
                fights.add(endedByKill(plan, Stream.of(hitWithSkill, hitWithSkill)));
                fights.add(endedByKill(plan, Stream.of(QuestMove.cast(npcId, skillId, FULL_HEALTH), hit)));
            }
            weaponsOf(plan)
                    .forEach(weaponId ->
                            fights.add(endedByKill(plan, Stream.of(QuestMove.wield(npcId, weaponId), hit, hit))));
        }
        for (int npcId : plan.kills()) {
            if (!plan.hits().contains(npcId)) {
                weaponsOf(plan)
                        .forEach(
                                weaponId -> fights.add(endedByKill(plan, Stream.of(QuestMove.wield(npcId, weaponId)))));
            }
        }
        for (int npcId : plan.casts()) {
            for (int skillId : skills) {
                fights.add(endedByKill(plan, Stream.of(QuestMove.cast(npcId, skillId, FULL_HEALTH))));
                fights.add(endedByKill(plan, Stream.of(QuestMove.cast(npcId, skillId, LOW_HEALTH))));
            }
        }
        return fights;
    }

    private static Stream<Integer> weaponsOf(QuestPlan plan) {
        return plan.items().stream().filter(itemId -> ItemData.getInstance().getTemplate(itemId) instanceof Weapon);
    }

    private static List<QuestMove> endedByKill(QuestPlan plan, Stream<QuestMove> moves) {
        final List<QuestMove> fight = new ArrayList<>(moves.toList());
        final int npcId = fight.getLast().npcId();
        if (plan.kills().contains(npcId)) {
            fight.add(QuestMove.of(Kind.KILL, npcId));
        }
        return fight;
    }

    private void follow(
            Recording recording, Set<QuestStart> starts, List<QuestMove> firstMoves, List<List<QuestMove>> fights) {
        final Set<QuestPoint> known = new HashSet<>();
        final Queue<QuestPoint> next = new ArrayDeque<>();
        for (QuestStart start : starts) {
            // One class that may start the quest is enough: the others differ at single answers, and those are played.
            if ((start.state() != State.CREATED) || known.stream().anyMatch(QuestRecorder::isStarted)) {
                continue;
            }
            next.add(start.point());
            while (!next.isEmpty() && (known.size() < MAX_POINTS)) {
                final QuestPoint point = next.remove();
                final String label = "reached " + textOf(point);
                final Set<QuestPoint> reached = new LinkedHashSet<>();
                firstMoves.forEach(move -> reached.addAll(explore(recording, label, point, move)));
                fights.forEach(fight -> reached.addAll(fight(recording, label, point, fight)));
                reached.stream().filter(known::add).forEach(next::add);
            }
        }
        if (!next.isEmpty()) {
            recording.notes().add("more than " + MAX_POINTS + " points");
        }
        if (known.stream().noneMatch(QuestRecorder::isStarted)) {
            recording.notes().add("cannot be started");
        }
    }

    private static boolean isStarted(QuestPoint point) {
        return (point.state() != null) && (point.state() == State.STARTED);
    }

    /** @return the points the answers lead to, that of the beginning too when an answer changes nothing */
    private Set<QuestPoint> explore(Recording recording, String start, QuestPoint point, QuestMove first) {
        final Set<QuestPoint> reached = new LinkedHashSet<>();
        if ((first.kind() == Kind.USE) && !point.items().containsKey(first.itemId())) {
            return reached;
        }
        final Queue<List<Play>> paths = new ArrayDeque<>();
        final Set<String> offered = new HashSet<>();
        paths.add(List.of(new Play(first, 0)));
        while (!paths.isEmpty()) {
            final List<Play> path = paths.remove();
            for (Answer answer : recordedAnswersTo(recording, start, point, path)) {
                if (answer.exception() != null) {
                    recording.notes().add(answer.exception());
                    continue;
                }
                reached.add(answer.end().toBuilder().member(point.member()).build());
                for (String event : answer.events()) {
                    recording.followed().add(event);
                    if (offered.add(answer.after() + " " + event)) {
                        final List<Play> longer = new ArrayList<>(answer.path());
                        longer.add(new Play(first.link(event), 0));
                        paths.add(longer);
                    }
                }
            }
            if (offered.size() > MAX_LINKS_OF_CASE) {
                recording.notes().add("no end of links after " + first);
                break;
            }
        }
        return reached;
    }

    /** Hit by hit against the same NPC. Where a script draws, the fight goes on after the first answer. */
    private Set<QuestPoint> fight(Recording recording, String start, QuestPoint point, List<QuestMove> moves) {
        final Set<QuestPoint> reached = new LinkedHashSet<>();
        final List<Play> path = new ArrayList<>();
        for (QuestMove move : moves) {
            path.add(new Play(move, 0));
            if (move.kind() == Kind.WIELD) {
                if (!point.items().containsKey(move.itemId())) {
                    return reached;
                }
                continue;
            }
            boolean goesOn = true;
            for (Answer answer : recordedAnswersTo(recording, start, point, List.copyOf(path))) {
                if (answer.exception() == null) {
                    reached.add(answer.end().toBuilder().member(point.member()).build());
                } else {
                    recording.notes().add(answer.exception());
                }
                final boolean first = answer.path().getLast().seed() == 0;
                goesOn &= !first || ((answer.exception() == null) && !answer.npcGone());
            }
            if (!goesOn) {
                return reached;
            }
        }
        return reached;
    }

    private Collection<Answer> recordedAnswersTo(Recording recording, String start, QuestPoint point, List<Play> path) {
        final Map<String, Answer> answers = answersTo(recording, start, point, path);
        recording
                .lines()
                .add(start + " | "
                        + path.stream().map(play -> play.move().toString()).collect(Collectors.joining(" > "))
                        + " | " + String.join(" || ", answers.keySet()));
        return answers.values();
    }

    /** The answers to the last move by their text; more than one when the script draws. */
    private Map<String, Answer> answersTo(Recording recording, String start, QuestPoint point, List<Play> path) {
        final SortedMap<String, Answer> answers = new TreeMap<>();
        final Answer first = answerTo(recording, start, point, path);
        answers.put(first.text(), first);
        if (first.drew()) {
            for (int seed = 1; seed < SEEDS; seed++) {
                final List<Play> again = new ArrayList<>(path);
                again.set(path.size() - 1, new Play(path.getLast().move(), seed));
                final Answer answer = answerTo(recording, start, point, again);
                answers.putIfAbsent(answer.text(), answer);
            }
        }
        return answers;
    }

    /**
     * With a queue of its own for what the clients would be sent: a quest is one pass of the loop, so the queue of the world is not emptied
     * meanwhile and would hold every NPC of every case.
     */
    private Answer answerTo(Recording recording, String start, QuestPoint point, List<Play> path) {
        final StateReplication ofTheWorld = Replication.swap(
                new StateReplication(REPLICATION, replicationMetrics, System::nanoTime, (creature, changes) -> {}));
        final MassWork workOfTheWorld = MassWork.swap(new MassWork(() -> 0));
        try {
            return playedAnswerTo(recording, start, point, path);
        } finally {
            Replication.swap(ofTheWorld);
            MassWork.swap(workOfTheWorld);
        }
    }

    private Answer playedAnswerTo(Recording recording, String start, QuestPoint point, List<Play> path) {
        final Quest quest = recording.quest();
        final QuestCharacter character = characters.computeIfAbsent(
                point.playerClass(), playerClass -> new QuestCharacter(playerClass, questNames, NOW));
        final Player player = character.getPlayer();
        character.reset(quest, point);
        final Party party = point.member() == null ? null : partyWithMember(quest, point.member(), player);
        final Npc npc = npcOf(path.getFirst().move().npcId());
        npc.setXYZInvisible(player.getX(), player.getY(), player.getZ());
        Onlookers.add(npc, player);
        final Set<Object> timers = timersOf(quest);
        final List<Player> clanmates = party == null ? List.of(player) : List.of(player, member.getPlayer());
        try (Circumstances.Undo _ = point.around().bringAbout(npc, clanmates)) {
            for (Play play : path.subList(0, path.size() - 1)) {
                random = generator(quest.getName() + start + play);
                run(quest, play.move(), player, npc);
            }
            return lastAnswer(recording, start, path, character, npc);
        } finally {
            if (party != null) {
                end(party, player);
            }
            // Before the NPCs go, whose removal ends their timers.
            endTimers(quest, timers);
            leave(quest, player);
            arrived(recording.world()).forEach(QuestRecorder::remove);
            InstanceManager.getInstance().destroyInstance(player.getInstanceId());
            npc.deleteMe();
            IdManager.getInstance().releaseId(npc.getObjectId());
            worldTimers.cancelWhenMany();
        }
    }

    /** A script may keep what the player has called for as long as the player is in the game. */
    private static void leave(Quest quest, Player player) {
        final OnPlayerLogout logout = new OnPlayerLogout(player);
        Containers.Players().getListeners(logout.getType()).stream()
                .filter(listener -> listener.getOwner() == quest)
                .forEach(listener -> listener.executeEvent(logout, null));
    }

    /** The member stands where the player does. */
    private Party partyWithMember(Quest quest, QuestPoint point, Player player) {
        if (member == null) {
            member = QuestCharacter.member(QuestStart.USUAL_CLASS, questNames, NOW);
        }
        member.reset(quest, point);
        final Party party = new Party(player, PartyDistributionType.FINDERS_KEEPERS);
        player.setParty(party);
        member.getPlayer().joinParty(party);
        return party;
    }

    /** The timer of a party holds both players, and nobody would end it. */
    private void end(Party party, Player player) {
        party.disbandParty();
        if (player.isInParty() || member.getPlayer().isInParty()) {
            throw new IllegalStateException("The party has outlived its case");
        }
    }

    private Answer lastAnswer(Recording recording, String start, List<Play> path, QuestCharacter character, Npc npc) {
        final Quest quest = recording.quest();
        final Player player = character.getPlayer();
        character.getClient().takePages();
        character.getClient().takeMessages();
        character.getClient().takeQuestLog();
        final SortedMap<Integer, Long> items = character.items();
        final long exp = player.getExp();
        final long sp = player.getSp();
        final Location place = player.getLocation();
        final Gains gainsOfMember = player.isInParty() ? new Gains(quest, member) : null;
        final Set<Object> timers = timersOf(quest);
        final SortedMap<Integer, Integer> npcs = npcsOf(arrived(recording.world()));
        final Play last = path.getLast();
        random = generator(quest.getName() + start + last);
        final int value = npc.getScriptValue();
        final String progressBefore = progressOf(character.point(quest));
        Casts.forgetTheLastSkill(npc);
        final List<HtmlDialogShown> shown = new ArrayList<>();
        final List<String> questLog = new ArrayList<>();
        String exception = null;
        try {
            run(quest, last.move(), player, npc);
            shown.addAll(character.getClient().takePages());
            questLog.addAll(character.getClient().takeQuestLog());
            if ((last.move().kind() == Kind.KILL) && start.startsWith("reached")) {
                hunt(recording, last.move(), character, npc);
            }
        } catch (NoEnd e) {
            throw e;
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            exception = textOf(e);
        }
        final boolean drew = random.drew;

        shown.addAll(character.getClient().takePages());
        questLog.addAll(character.getClient().takeQuestLog());
        final List<String> parts = new ArrayList<>();
        shown.forEach(page -> parts.add("page " + recording.pages().nameOf(page)));
        character.getClient().takeMessages().forEach((message, times) -> parts.add("told " + message + " x" + times));
        parts.addAll(questLog);
        addItems(parts, items, character.items());
        addChange(parts, "exp", player.getExp() - exp);
        addChange(parts, "sp", player.getSp() - sp);
        parts.addAll(character.changes());
        if (!place.equals(player.getLocation())) {
            parts.add("goes to " + player.getX() + " " + player.getY() + " " + player.getZ()
                    + (player.getInstanceId() == 0 ? "" : " in an instance"));
        }
        final QuestPoint end = character.point(quest);
        final String progress = progressOf(end);
        parts.add(progress);
        final String afterMember = gainsOfMember == null ? "" : gainsOfMember.addTo(parts, recording.pages());
        startedTimers(quest, timers).forEach(timer -> parts.add("timer " + timer));
        npcsOf(arrived(recording.world())).forEach((npcId, count) -> {
            final int more = count - npcs.getOrDefault(npcId, 0);
            if (more > 0) {
                parts.add("spawn " + npcId + " x" + more);
            }
        });
        if ((last.move().kind() == Kind.HIT) || (last.move().kind() == Kind.CAST)) {
            addNpc(parts, npc);
            // A new value of the NPC is no answer to compare, a rewritten script keeps it elsewhere. It shows at the
            // kill.
            if ((npc.getScriptValue() != value) || (gainsOfMember == null && !parts.equals(List.of(progressBefore)))) {
                recording.unanswered().remove(last.move().npcId());
            }
        }
        if (exception != null) {
            parts.add("exception " + exception);
        }

        final Set<String> events = new LinkedHashSet<>();
        shown.forEach(page -> events.addAll(QuestPages.eventsOn(page, quest.getName())));
        return Answer.builder()
                .path(path)
                .text(String.join("; ", parts))
                .after(progress + " " + end.items() + afterMember)
                .events(events)
                .end(end)
                .drew(drew)
                .npcGone(npc.isDead() || npc.isDecayed())
                .exception(exception)
                .build();
    }

    /**
     * Kills on until the next step or until nothing more is given: the many points between the first and the last of
     * thirty trophies tell nothing new. Of a hunt without an end only the first kill counts.
     */
    private void hunt(Recording recording, QuestMove kill, QuestCharacter character, Npc npc) {
        final Quest quest = recording.quest();
        final QuestPoint afterTheFirst = character.point(quest);
        final String progress = progressOf(afterTheFirst);
        final String hunt = kill + " at " + progress;
        if (recording.endless().contains(hunt)) {
            return;
        }

        SortedMap<Integer, Long> items = character.items();
        int kills = 0;
        int inVain = 0;
        while ((inVain < KILLS_IN_VAIN) && progress.equals(progressOf(character.point(quest)))) {
            if (++kills > MAX_KILLS_OF_HUNT) {
                recording.endless().add(hunt);
                recording.notes().add("no end of the hunt: " + hunt);
                character.reset(quest, afterTheFirst);
                return;
            }
            run(quest, kill, character.getPlayer(), npc);
            final SortedMap<Integer, Long> now = character.items();
            inVain = now.equals(items) ? inVain + 1 : 0;
            items = now;
        }
    }

    /** As the server does, except that an exception reaches the recorder: the server logs it and answers nothing. */
    private void run(Quest quest, QuestMove move, Player player, Npc npc) {
        if (System.nanoTime() > deadline) {
            throw new NoEnd(
                    quest.getName() + " is not recorded after " + LIMIT_OF_QUEST.toMinutes() + " min, at " + move);
        }
        final boolean isNew = QuestSources.isRewritten(quest);
        switch (move.kind()) {
            case TALK -> {
                if (isNew) {
                    scripts.talk(quest.getName(), player, npc);
                } else {
                    talkOld(quest, player, npc);
                }
            }
            case LINK -> {
                if (isNew) {
                    scripts.click(quest.getName(), move.event(), player, npc);
                } else {
                    quest.showResult(player, quest.onEvent(move.event(), npc, player), npc);
                }
            }
            case USE -> {
                final Item item = player.getInventory().getItemByItemId(move.itemId());
                if (isNew) {
                    fire(quest, item.getTemplate(), new OnItemTalk(item, player));
                } else {
                    quest.showResult(player, quest.onItemTalk(item, player));
                }
            }
            case FIRST_TALK -> {
                if (isNew) {
                    fire(quest, npc.getTemplate(), new OnNpcFirstTalk(npc, player));
                } else {
                    quest.showResult(player, quest.onFirstTalk(npc, player), npc);
                }
            }
            case KILL -> {
                // Of an NPC that is no monster no kill is ever announced.
                if (npc instanceof Attackable target) {
                    final Weapon weapon = player.getActiveWeaponItem();
                    npc.setKillingBlowWeapon(weapon == null ? 0 : weapon.getId());
                    fire(
                            quest,
                            npc.getTemplate(),
                            OnAttackableKill.builder()
                                    .attacker(player)
                                    .target(target)
                                    .build());
                }
            }
            case WIELD -> player.getInventory().equipItem(player.getInventory().getItemByItemId(move.itemId()));
            case HIT -> {
                final Skill skill = move.skillId() == null ? null : skillOf(move);
                Health.setHp(npc, npc.getMaxHp() * move.health() / 100.0);
                // A skill without damage brings no hit of its own: a script learns of it with the next hit.
                if (skill != null) {
                    LastSkill.set(player, skill);
                }
                // It fights back, and a script may let it cast at its target.
                npc.setTarget(player);
                if (npc instanceof Attackable target) {
                    fire(
                            quest,
                            npc.getTemplate(),
                            OnAttackableAttack.builder()
                                    .attacker(player)
                                    .target(target)
                                    .damage(1)
                                    .skill(skill)
                                    .build());
                }
            }
            case CAST -> {
                Health.setHp(npc, npc.getMaxHp() * move.health() / 100.0);
                LastSkill.set(player, skillOf(move));
                fire(quest, npc.getTemplate(), new OnNpcSkillSee(npc, player, skillOf(move), List.of(npc), false));
            }
        }
        if (isNew) {
            failOnANewFailure(quest.getName());
        }
    }

    private static Skill skillOf(QuestMove move) {
        return SkillData.getInstance().getSkill(move.skillId(), 1);
    }

    private static void addNpc(List<String> parts, Npc npc) {
        final Skill cast = Casts.lastSkillOf(npc);
        if (cast != null) {
            parts.add("npc casts " + cast.getId());
        }
        if (npc.isDead()) {
            parts.add("npc dies");
        }
        if (npc.isDecayed()) {
            parts.add("npc is gone");
        }
    }

    private static void talkOld(Quest quest, Player player, Npc npc) {
        final String answer = quest.onTalk(npc, player);
        OldScriptEvents.turnTo(player, npc);
        quest.showResult(player, answer, npc);
    }

    /** Only to the listeners of this quest: the NPC may belong to other quests too. */
    private static void fire(Quest quest, ListenersContainer template, IBaseEvent event) {
        template.getListeners(event.getType()).stream()
                .filter(listener -> (listener.getOwner() == quest)
                        || ((listener.getOwner() instanceof Script script)
                                && script.name().equals(quest.getName())))
                .forEach(listener -> listener.executeEvent(event, null));
    }

    private void failOnANewFailure(String script) {
        // Asked after every move, and a search goes through all meters of the server.
        final double count =
                meters.counter("l2nx.script.failures", "script", script).count();
        if (count > failures.getOrDefault(script, 0.0)) {
            failures.put(script, count);
            throw new IllegalStateException("a handler of the script failed", scriptFailures.lastOf(script));
        }
    }

    /** Without the number of the line: it moves with every change of the file, and the answer is the same. */
    private static String textOf(Throwable thrown) {
        final StackTraceElement place = thrown.getStackTrace()[0];
        final String text = thrown.getClass().getName() + " at " + place.getClassName() + "." + place.getMethodName();
        final Throwable cause = thrown.getCause();
        return cause == null ? text : text + ", caused by " + cause.getMessage() + ": " + textOf(cause);
    }

    // As Spawn makes one, but without a spawn: it is not in the world and does not come back.
    private Npc npcOf(int npcId) {
        // Its constructor may draw.
        random = generator("NPC " + npcId);
        final NpcTemplate template = NpcData.getInstance().getTemplate(npcId);
        try {
            final Npc npc = Class.forName(NPC_CLASSES + template.getType())
                    .asSubclass(Npc.class)
                    .getConstructor(NpcTemplate.class)
                    .newInstance(template);
            Health.fillHpMp(npc);
            return npc;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("NPC " + npcId, e);
        }
    }

    /** The same lookup as {@link Quest#getHtm}. */
    private static Path pagesOf(Quest quest) {
        final Path scripts = Path.of("data", "scripts");
        final Path folder = scripts.resolve(quest.getPath());
        return QuestPages.pagesIn(folder).isEmpty() ? scripts.resolve("quests").resolve(quest.getName()) : folder;
    }

    /** What cases put into the world. Most put nothing, which the count tells without a walk through the world. */
    private List<WorldObject> arrived(IntSet world) {
        if (World.getVisibleObjectsCount() == world.size()) {
            return List.of();
        }
        return World.getVisibleObjects().stream()
                .filter(object -> !world.contains(object.getObjectId()))
                .toList();
    }

    // Without boxes: most of the time of a quest that spawns goes into asking it.
    private static IntSet handlesOfTheWorld() {
        return World.getVisibleObjects().stream()
                .mapToInt(WorldObject::getObjectId)
                .collect(IntOpenHashSet::new, IntSet::add, IntSet::addAll);
    }

    private static SortedMap<Integer, Integer> npcsOf(List<WorldObject> objects) {
        final SortedMap<Integer, Integer> npcs = new TreeMap<>();
        objects.stream().filter(WorldObject::isNpc).forEach(npc -> npcs.merge(npc.getId(), 1, Integer::sum));
        return npcs;
    }

    private static void remove(WorldObject object) {
        if (object instanceof Npc npc) {
            npc.deleteMe();
        } else {
            object.decayMe();
        }
    }

    private static void addItems(List<String> parts, SortedMap<Integer, Long> before, SortedMap<Integer, Long> after) {
        final SortedSet<Integer> itemIds = new TreeSet<>(before.keySet());
        itemIds.addAll(after.keySet());
        for (int itemId : itemIds) {
            addChange(
                    parts,
                    itemId == Inventory.ADENA_ID ? "adena" : "item " + itemId,
                    after.getOrDefault(itemId, 0L) - before.getOrDefault(itemId, 0L));
        }
    }

    private static void addChange(List<String> parts, String what, long change) {
        if (change != 0) {
            parts.add(what + (change > 0 ? " +" : " ") + change);
        }
    }

    private static String progressOf(QuestPoint point) {
        if (point.state() == null) {
            return "no state";
        }

        final SortedMap<String, String> shown = new TreeMap<>();
        point.variables()
                .forEach((name, value) ->
                        shown.put(name, RESTART_TIME.equals(name) ? "set" : QuestPages.masked(String.valueOf(value))));
        return QuestStart.nameOf(point.state()) + (shown.isEmpty() ? "" : " " + shown);
    }

    private static String textOf(QuestPoint point) {
        return progressOf(point) + " " + point.items() + " " + point.playerClass() + " " + point.level()
                + (point.ranks().isEmpty() ? "" : " " + point.ranks())
                + (point.around().equals(Circumstances.USUAL) ? "" : " " + point.around())
                + (point.member() == null ? "" : ", in a party");
    }

    /** Neither kind of timer tells its delay, and the executor does not list its timers: read from their fields. */
    private static Set<Object> timersOf(Quest quest) {
        final Set<Object> timers = Collections.newSetFromMap(new IdentityHashMap<>());
        timers.addAll(quest.getQuestTimers());
        final Map<?, ?> named = (Map<?, ?>) ReflectionTestUtils.getField(quest.getTimers(), "timers");
        named.values().forEach(holders -> timers.addAll((Collection<?>) holders));
        return timers;
    }

    private static List<String> startedTimers(Quest quest, Set<Object> before) {
        final List<String> started = new ArrayList<>();
        for (Object timer : timersOf(quest)) {
            if (!before.contains(timer)) {
                final long delay = (long) ReflectionTestUtils.getField(timer, "time");
                final String name =
                        timer instanceof TimerHolder<?> holder ? String.valueOf(holder.getEvent()) : timer.toString();
                started.add(QuestPages.masked(name) + " " + delay + " ms");
            }
        }
        Collections.sort(started);
        return started;
    }

    private static void endTimers(Quest quest, Set<Object> before) {
        for (Object timer : timersOf(quest)) {
            if (before.contains(timer)) {
                continue;
            }
            if (timer instanceof QuestTimer questTimer) {
                questTimer.cancel();
            } else if (timer instanceof TimerHolder<?> holder) {
                holder.cancelTimer();
            }
        }
    }

    private <T> T bound(Supplier<T> work) {
        try (FixedClockBinding _ = FixedClockBinding.bind(clock, () -> random)) {
            return work.get();
        }
    }

    private static DrawnRandom generator(String seed) {
        return new DrawnRandom(RandomGeneratorFactory.of(RANDOM_ALGORITHM).create(seed.hashCode()));
    }

    /** Knows whether anything was drawn from it. */
    @RequiredArgsConstructor
    private static final class DrawnRandom implements RandomGenerator {
        private final RandomGenerator generator;
        private boolean drew;

        @Override
        public long nextLong() {
            drew = true;
            return generator.nextLong();
        }
    }

    /** What a move brings the second one of a party. */
    private static final class Gains {
        private static final String PREFIX = "member ";

        private final Quest quest;
        private final QuestCharacter member;
        private final SortedMap<Integer, Long> items;
        private final long exp;
        private final long sp;
        private final String progress;

        private Gains(Quest quest, QuestCharacter member) {
            this.quest = quest;
            this.member = member;
            member.getClient().takePages();
            member.getClient().takeMessages();
            member.getClient().takeQuestLog();
            items = member.items();
            exp = member.getPlayer().getExp();
            sp = member.getPlayer().getSp();
            progress = progressOf(member.point(quest));
        }

        /** @return what decides the next answer besides the player */
        private String addTo(List<String> parts, QuestPages pages) {
            final List<String> gained = new ArrayList<>();
            member.getClient().takePages().forEach(page -> gained.add("page " + pages.nameOf(page)));
            member.getClient().takeMessages().forEach((message, times) -> gained.add("told " + message + " x" + times));
            gained.addAll(member.getClient().takeQuestLog());
            addItems(gained, items, member.items());
            addChange(gained, "exp", member.getPlayer().getExp() - exp);
            addChange(gained, "sp", member.getPlayer().getSp() - sp);
            gained.addAll(member.changes());
            final String now = progressOf(member.point(quest));
            if (!now.equals(progress)) {
                gained.add(now);
            }
            gained.forEach(gain -> parts.add(PREFIX + gain));
            return " " + PREFIX + now + " " + member.items();
        }
    }

    private record Play(QuestMove move, int seed) {
        @Override
        public String toString() {
            return move + (seed == 0 ? "" : " #" + seed);
        }
    }

    private static final class NoEnd extends IllegalStateException {
        private NoEnd(String message) {
            super(message);
        }
    }

    /**
     * @param endless the kills, each with the progress it was made at, whose hunt has no end
     * @param unanswered the NPCs that tell the script of hits or skills, and to none of them it has done anything yet
     */
    @Builder(toBuilder = true)
    private record Recording(
            Quest quest,
            QuestPages pages,
            IntSet world,
            SortedSet<String> lines,
            Set<String> followed,
            SortedSet<String> notes,
            Set<String> endless,
            SortedSet<Integer> unanswered) {}

    /**
     * @param end where the character is then
     * @param after what decides the next answer
     * @param events the links the page offers
     * @param exception {@code null} when the script threw none
     */
    @Builder(toBuilder = true)
    private record Answer(
            List<Play> path,
            String text,
            QuestPoint end,
            String after,
            Set<String> events,
            boolean drew,
            boolean npcGone,
            String exception) {}

    /**
     * @param notes exceptions and cases cut short
     * @param notReached the links and timers of the source that no case came to
     */
    @Builder(toBuilder = true)
    record QuestRecord(List<String> lines, SortedSet<String> notes, SortedSet<String> notReached) {}

    @Builder(toBuilder = true)
    private record FrozenClock(long gameMillis, Clock wallClock) implements GameClock {}
}
