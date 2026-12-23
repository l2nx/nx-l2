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
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.html.view.HtmlDialogShown;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcFirstTalk;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillSee;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAttack;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableKill;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.system.ReplicationMetrics;
import app.l2nx.highfive.replication.system.ReplicationProperties;
import app.l2nx.highfive.replication.system.StateReplication;
import app.l2nx.highfive.script.OldScriptEvents;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Scripts;
import app.l2nx.highfive.skill.Casts;
import app.l2nx.highfive.skill.LastSkill;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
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
 * at each {@link QuestStart}, reachable or not. World loop, one pass: a timer of a case fires only as a move of it.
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
    // Timers that start one another, and an NPC that counts the hits.
    private static final int MAX_SEQUELS = 3_000;
    // A quest that can be repeated without an end has points without an end.
    // Moves, not time: every run is cut at the same one. A game of chance asks for each of its answers 64 times.
    private static final int MAX_MOVES_OF_SEQUELS = 300_000;
    private static final int MAX_POINTS = 1_000;
    private static final int MAX_POINTS_OF_SEQUELS = 200;
    private static final int KILLS_IN_VAIN = 60;
    // Some NPCs go after so many hits: sixteen in the sagas.
    private static final int HITS_TO_THE_END = 60;
    // Some quests take trophies without a limit.
    private static final int MAX_KILLS_OF_HUNT = 5_000;
    private static final Duration LIMIT_OF_QUEST = Duration.ofHours(1);
    private static final ReplicationProperties REPLICATION =
            new ReplicationProperties(Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofMillis(10));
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
    private int movesOfSequels;
    private WorldTimers worldTimers;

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

    /** Only of an old script: a rewritten one names no steps and no events that could be read. */
    QuestPlan plan(Quest quest) {
        if (scripts.owns(quest.getName())) {
            throw new IllegalStateException("is rewritten: record it with the plan of its old version, -Pquest.plans");
        }
        return QuestPlan.of(quest, QuestSources.read(quest, sources));
    }

    /** A record without a single item given or taken compares nothing of such a quest. */
    boolean shouldMoveItems(Quest quest, QuestPlan plan) {
        return !plan.items().isEmpty() || QuestSources.moveItems(quest, sources);
    }

    /** Fails for a quest that takes longer than an hour, with the move it was at. */
    QuestRecord record(Quest quest, QuestPlan plan) {
        deadline = System.nanoTime() + LIMIT_OF_QUEST.toNanos();
        movesOfSequels = 0;
        return bound(() -> {
            worldTimers = new WorldTimers();
            try {
                return play(quest, plan);
            } finally {
                worldTimers.cancelAll();
            }
        });
    }

    private QuestRecord play(Quest quest, QuestPlan plan) {
        final Recording recording = Recording.builder()
                .quest(quest)
                .plan(plan)
                .pages(new QuestPages(pagesOf(quest), QuestCharacter.NAME))
                .world(handlesOfTheWorld())
                .memory(new ScriptMemory(scriptOf(quest)))
                .lines(new TreeSet<>())
                .followed(new HashSet<>())
                .notes(new TreeSet<>())
                .endless(new HashSet<>())
                .sequels(new HashSet<>())
                .unanswered(new TreeSet<>())
                .build();
        final List<QuestMove> firstMoves = new ArrayList<>();
        plan.talks().forEach(npcId -> firstMoves.add(QuestMove.of(Kind.TALK, npcId)));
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
        recording.memory().restore();
        return QuestRecord.builder()
                .lines(List.copyOf(recording.lines()))
                .notes(recording.notes())
                .notReached(notReached)
                .build();
    }

    /** The registry of the rewritten ones does not hand them out. */
    private Object scriptOf(Quest quest) {
        if (!scripts.owns(quest.getName())) {
            return quest;
        }
        final Map<?, ?> registrations = (Map<?, ?>) ReflectionTestUtils.getField(scripts, "registrations");
        return ((ScriptRegistration) registrations.get(quest.getName())).script();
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
        final Set<QuestPoint> bySequels = new LinkedHashSet<>();
        for (QuestStart start : starts) {
            // One class that may start the quest is enough: the others differ at single answers, and those are played.
            if ((start.state() != State.CREATED) || known.stream().anyMatch(QuestRecorder::isStarted)) {
                continue;
            }
            next.add(start.point());
            while (!next.isEmpty() && (known.size() < MAX_POINTS)) {
                final Reached reached = playAt(recording, next.remove(), firstMoves, fights);
                reached.points().stream().filter(known::add).forEach(next::add);
                bySequels.addAll(reached.bySequels());
            }
        }
        if (!next.isEmpty()) {
            recording.notes().add("more than " + MAX_POINTS + " points");
        }
        followSequels(recording, known, bySequels, firstMoves, fights);
        if (known.stream().noneMatch(QuestRecorder::isStarted)) {
            recording.notes().add("cannot be started");
        }
    }

    /** Apart from the others, so that a quest cut short at its many points is cut at the same ones as without sequels. */
    private void followSequels(
            Recording recording,
            Set<QuestPoint> known,
            Set<QuestPoint> bySequels,
            List<QuestMove> firstMoves,
            List<List<QuestMove>> fights) {
        final Queue<QuestPoint> next = new ArrayDeque<>();
        bySequels.stream().filter(known::add).forEach(next::add);
        int played = 0;
        while (!next.isEmpty()) {
            if (++played > MAX_POINTS_OF_SEQUELS) {
                recording.notes().add("more than " + MAX_POINTS_OF_SEQUELS + " points by sequels");
                return;
            }
            final Reached reached = playAt(recording, next.remove(), firstMoves, fights);
            Stream.concat(reached.points().stream(), reached.bySequels().stream())
                    .filter(known::add)
                    .forEach(next::add);
        }
    }

    private Reached playAt(
            Recording recording, QuestPoint point, List<QuestMove> firstMoves, List<List<QuestMove>> fights) {
        final String label = "reached " + textOf(point);
        final Reached all = Reached.none();
        firstMoves.forEach(move -> all.add(explore(recording, label, point, move)));
        fights.forEach(fight -> all.add(fight(recording, label, point, fight)));
        return all;
    }

    private static boolean isStarted(QuestPoint point) {
        return (point.state() != null) && (point.state() == State.STARTED);
    }

    /** @return the points the answers lead to, that of the beginning too when an answer changes nothing */
    private Reached explore(Recording recording, String start, QuestPoint point, QuestMove first) {
        final Set<QuestPoint> reached = new LinkedHashSet<>();
        final List<Answer> withSequel = new ArrayList<>();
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
                reached.add(answer.end());
                if (!answer.sequels().isEmpty()) {
                    withSequel.add(answer);
                }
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
        return new Reached(reached, exploreSequels(recording, start, point, withSequel));
    }

    /**
     * What becomes of the NPCs and the timers the answers have left behind. Only once from each state of the quest: many
     * beginnings lead to the same.
     */
    private Set<QuestPoint> exploreSequels(
            Recording recording, String start, QuestPoint point, List<Answer> beginnings) {
        final Set<QuestPoint> reached = new LinkedHashSet<>();
        final Queue<List<Play>> paths = new ArrayDeque<>();
        final Set<String> offered = recording.sequels();
        beginnings.forEach(answer -> addSequels(paths, offered, answer));
        while (!paths.isEmpty()) {
            if (offered.size() > MAX_SEQUELS) {
                recording.notes().add("more than " + MAX_SEQUELS + " sequels");
                break;
            }
            if (movesOfSequels > MAX_MOVES_OF_SEQUELS) {
                recording.notes().add("more than " + MAX_MOVES_OF_SEQUELS + " moves of sequels");
                break;
            }
            final Collection<Answer> answers;
            try {
                final List<Play> path = paths.remove();
                answers = recordedAnswersTo(recording, start, point, path);
                movesOfSequels += path.size() * (answers.stream().anyMatch(Answer::drew) ? SEEDS : 1);
            } catch (NotThereException e) {
                recording.notes().add(e.getMessage());
                continue;
            }
            for (Answer answer : answers) {
                if (answer.exception() != null) {
                    recording.notes().add(answer.exception());
                    continue;
                }
                reached.add(answer.end());
                // Nobody answers a click at an NPC that is gone.
                for (String event : answer.npcGone() ? Set.<String>of() : answer.events()) {
                    recording.followed().add(event);
                    addLonger(
                            paths,
                            offered,
                            answer,
                            answer.path().getLast().move().link(event));
                }
                addSequels(paths, offered, answer);
            }
        }
        return reached;
    }

    private static void addSequels(Queue<List<Play>> paths, Set<String> offered, Answer answer) {
        answer.sequels().forEach(move -> addLonger(paths, offered, answer, move));
    }

    private static void addLonger(Queue<List<Play>> paths, Set<String> offered, Answer answer, QuestMove move) {
        final QuestPoint end = answer.end();
        if (offered.add(
                answer.after() + " " + end.playerClass() + " " + end.level() + " " + answer.around() + " " + move)) {
            final List<Play> longer = new ArrayList<>(answer.path());
            longer.add(new Play(move, 0));
            paths.add(longer);
        }
    }

    /** Hit by hit against the same NPC. Where a script draws, the fight goes on after the first answer. */
    private Reached fight(Recording recording, String start, QuestPoint point, List<QuestMove> moves) {
        final Set<QuestPoint> reached = new LinkedHashSet<>();
        final List<Answer> withSequel = new ArrayList<>();
        playFight(recording, start, point, moves, reached, withSequel);
        return new Reached(reached, exploreSequels(recording, start, point, withSequel));
    }

    private void playFight(
            Recording recording,
            String start,
            QuestPoint point,
            List<QuestMove> moves,
            Set<QuestPoint> reached,
            List<Answer> withSequel) {
        final List<Play> path = new ArrayList<>();
        for (QuestMove move : moves) {
            path.add(new Play(move, 0));
            if (move.kind() == Kind.WIELD) {
                if (!point.items().containsKey(move.weaponId())) {
                    return;
                }
                continue;
            }
            boolean goesOn = true;
            for (Answer answer : recordedAnswersTo(recording, start, point, List.copyOf(path))) {
                if (answer.exception() == null) {
                    reached.add(answer.end());
                    if (!answer.sequels().isEmpty()) {
                        withSequel.add(answer);
                    }
                } else {
                    recording.notes().add(answer.exception());
                }
                final boolean first = answer.path().getLast().seed() == 0;
                goesOn &= !first || ((answer.exception() == null) && !answer.npcGone());
            }
            if (!goesOn) {
                return;
            }
        }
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
        recording.memory().restore();
        final Party party = point.member() == null ? null : partyWithMember(quest, point.member(), player);
        final Npc npc = npcOf(path.getFirst().move().npcId());
        npc.setXYZInvisible(player.getX(), player.getY(), player.getZ());
        Onlookers.add(npc, player);
        final CaseTimers timers = new CaseTimers(quest, scripts.owns(quest.getName()));
        // The scripts ask the world for the player of an NPC they have brought.
        World.addObject(player);
        try {
            for (Play play : path.subList(0, path.size() - 1)) {
                random = generator(quest.getName() + start + play);
                try {
                    run(recording, play.move(), player, npc, timers);
                } catch (NoEnd | NotThereException e) {
                    throw e;
                } catch (RuntimeException | StackOverflowError | LinkageError e) {
                    return failedBeforeTheEnd(path, play, e);
                }
            }
            return lastAnswer(recording, start, path, character, npc, timers);
        } finally {
            // One on the way to another place would stay in the world.
            player.setTeleporting(false);
            World.removeObject(player);
            if (party != null) {
                end(party, player);
            }
            // Before the NPCs go, whose removal ends their timers.
            timers.end();
            arrived(recording.world()).forEach(QuestRecorder::remove);
            InstanceManager.getInstance().destroyInstance(player.getInstanceId());
            npc.deleteMe();
            IdManager.getInstance().releaseId(npc.getObjectId());
            worldTimers.cancelWhenMany();
        }
    }

    /** A move that was answered before fails when it is played again: something is remembered of another case. */
    private static Answer failedBeforeTheEnd(List<Play> path, Play failed, Throwable failure) {
        final String exception = placeOf(failure) + ", played again at " + failed.move();
        return Answer.builder()
                .path(path)
                .text("exception " + exception)
                .events(Set.of())
                .sequels(List.of())
                .exception(exception)
                .build();
    }

    private static String placeOf(Throwable failure) {
        return failure.getClass().getName() + " at " + failure.getStackTrace()[0];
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

    private Answer lastAnswer(
            Recording recording,
            String start,
            List<Play> path,
            QuestCharacter character,
            Npc first,
            CaseTimers timers) {
        final Quest quest = recording.quest();
        final Npc npc = targetOf(recording, path.getLast().move(), first);
        final Player player = character.getPlayer();
        character.getClient().takePages();
        character.getClient().takeMessages();
        final SortedMap<Integer, Long> items = character.items();
        final long exp = player.getExp();
        final long sp = player.getSp();
        final Location place = player.getLocation();
        final Gains gainsOfMember = player.isInParty() ? new Gains(quest, member) : null;
        final Set<Object> timersBefore = Set.copyOf(timers.running());
        final SortedMap<Integer, Integer> npcs = npcsOf(arrived(recording.world()));
        final Play last = path.getLast();
        random = generator(quest.getName() + start + last);
        final int value = npc.getScriptValue();
        final String progressBefore = progressOf(character.point(quest));
        Casts.forgetTheLastSkill(npc);
        final List<HtmlDialogShown> shown = new ArrayList<>();
        String exception = null;
        List<QuestMove> sequels = List.of();
        String around = "";
        // A walk through the world costs more than the rest of an answer.
        SortedMap<Integer, Integer> npcsAfter = null;
        try {
            run(recording, last.move(), player, first, timers);
            shown.addAll(character.getClient().takePages());
            // Before the hunt, which is no part of the case when it is played again.
            npcsAfter = npcsOf(arrived(recording.world()));
            sequels = sequelsOf(recording.plan(), path, npcsAfter.keySet(), timers.next());
            around = timers.running().size() + " timers, " + npcsAfter.keySet();
            if ((last.move().kind() == Kind.KILL) && !last.move().brought() && start.startsWith("reached")) {
                hunt(recording, last.move(), character, first, timers);
                npcsAfter = null;
            }
        } catch (NoEnd | NotThereException e) {
            throw e;
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            exception = placeOf(e);
        }
        final boolean drew = random.drew;

        shown.addAll(character.getClient().takePages());
        final List<String> parts = new ArrayList<>();
        shown.forEach(page -> parts.add("page " + recording.pages().nameOf(page)));
        character.getClient().takeMessages().forEach((message, times) -> parts.add("told " + message + " x" + times));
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
        timers.startedSince(timersBefore).forEach(timer -> parts.add("timer " + timer));
        final SortedMap<Integer, Integer> npcsNow = npcsAfter == null ? npcsOf(arrived(recording.world())) : npcsAfter;
        npcsNow.forEach((npcId, count) -> {
            final int more = count - npcs.getOrDefault(npcId, 0);
            if (more > 0) {
                parts.add("spawn " + npcId + " x" + more);
            }
        });
        npcs.forEach((npcId, count) -> {
            final int fewer = count - npcsNow.getOrDefault(npcId, 0);
            if (fewer > 0) {
                parts.add("despawn " + npcId + " x" + fewer);
            }
        });
        if (Set.of(Kind.HIT, Kind.HIT_ON, Kind.CAST, Kind.WAIT)
                .contains(last.move().kind())) {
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
                .sequels(sequels)
                .around(around)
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
    private void hunt(Recording recording, QuestMove kill, QuestCharacter character, Npc npc, CaseTimers timers) {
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
            run(recording, kill, character.getPlayer(), npc, timers);
            final SortedMap<Integer, Long> now = character.items();
            inVain = now.equals(items) ? inVain + 1 : 0;
            items = now;
        }
    }

    /** @param wait for the next timer, {@code null} when none runs */
    private static List<QuestMove> sequelsOf(
            QuestPlan plan, List<Play> path, Collection<Integer> brought, QuestMove wait) {
        final List<QuestMove> moves = new ArrayList<>();
        final Set<QuestMove> played = path.stream().map(Play::move).collect(Collectors.toSet());
        if (wait != null) {
            moves.add(wait);
        }
        for (int npcId : brought) {
            final QuestMove talk = QuestMove.of(Kind.TALK, npcId).atBrought();
            final QuestMove kill = talk.toBuilder().kind(Kind.KILL).build();
            // Nobody has a dead one before them, though the kill here is only the word of it.
            if (played.contains(kill)) {
                continue;
            }
            if (plan.firstTalks().contains(npcId)) {
                moves.add(talk.toBuilder().kind(Kind.FIRST_TALK).build());
            }
            if (plan.talks().contains(npcId)) {
                moves.add(talk);
            }
            if ((plan.hits() != null) && plan.hits().contains(npcId)) {
                final QuestMove hit = QuestMove.hit(npcId, FULL_HEALTH).atBrought();
                moves.add(
                        played.contains(hit)
                                ? talk.toBuilder().kind(Kind.HIT_ON).build()
                                : hit);
            }
            if ((plan.casts() != null) && plan.casts().contains(npcId)) {
                moves.add(QuestMove.cast(npcId, OTHER_SKILL, FULL_HEALTH).atBrought());
            }
            if (plan.kills().contains(npcId)) {
                moves.add(kill);
            }
        }
        return moves;
    }

    /** Of several the script has brought the first one: they are alike. */
    private Npc targetOf(Recording recording, QuestMove move, Npc first) {
        if (!move.brought()) {
            return first;
        }
        return arrived(recording.world()).stream()
                .filter(object -> object.isNpc() && (object.getId() == move.npcId()))
                .map(WorldObject::asNpc)
                .min(Comparator.comparingInt(Npc::getObjectId))
                .orElseThrow(() -> new NotThereException(move));
    }

    private void run(Recording recording, QuestMove move, Player player, Npc first, CaseTimers timers) {
        final Npc npc = targetOf(recording, move, first);
        if (move.brought()) {
            Onlookers.add(npc, player);
        }
        try {
            if (move.kind() == Kind.WAIT) {
                recording.followed().addAll(timers.pass(move));
                failOnANewFailure(recording.quest().getName());
            } else if (move.kind() == Kind.HIT_ON) {
                final QuestMove hit =
                        move.toBuilder().kind(Kind.HIT).health(FULL_HEALTH).build();
                for (int hits = 0; (hits < HITS_TO_THE_END) && !npc.isDecayed(); hits++) {
                    run(recording.quest(), hit, player, npc);
                }
            } else {
                run(recording.quest(), move, player, npc);
            }
        } finally {
            timers.notice();
        }
    }

    /** As the server does, except that an exception reaches the recorder: the server logs it and answers nothing. */
    private void run(Quest quest, QuestMove move, Player player, Npc npc) {
        if (System.nanoTime() > deadline) {
            throw new NoEnd(
                    quest.getName() + " is not recorded after " + LIMIT_OF_QUEST.toMinutes() + " min, at " + move);
        }
        final boolean isNew = scripts.owns(quest.getName());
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
            case FIRST_TALK -> {
                if (isNew) {
                    fire(quest, npc, new OnNpcFirstTalk(npc, player));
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
                            npc,
                            OnAttackableKill.builder()
                                    .attacker(player)
                                    .target(target)
                                    .build());
                }
            }
            case WIELD -> player.getInventory().equipItem(player.getInventory().getItemByItemId(move.weaponId()));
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
                            npc,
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
                fire(quest, npc, new OnNpcSkillSee(npc, player, skillOf(move), List.of(npc), false));
            }
            case WAIT, HIT_ON -> throw new IllegalArgumentException("No single move at an NPC: " + move);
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
    private static void fire(Quest quest, Npc npc, IBaseEvent event) {
        npc.getTemplate().getListeners(event.getType()).stream()
                .filter(listener -> (listener.getOwner() == quest)
                        || ((listener.getOwner() instanceof Script script)
                                && script.name().equals(quest.getName())))
                .forEach(listener -> listener.executeEvent(event, null));
    }

    private void failOnANewFailure(String script) {
        final Counter counter =
                meters.find("l2nx.script.failures").tag("script", script).counter();
        final double count = counter == null ? 0 : counter.count();
        if (count > failures.getOrDefault(script, 0.0)) {
            failures.put(script, count);
            throw new IllegalStateException("the script failed, see the log");
        }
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

    /**
     * What cases put into the world, besides the player of the case. Most put nothing, which the count tells without a walk
     * through the world.
     */
    private List<WorldObject> arrived(IntSet world) {
        if ((World.getVisibleObjectsCount() - World.getPlayersCount()) == world.size()) {
            return List.of();
        }
        final List<WorldObject> arrived = new ArrayList<>();
        for (Int2ObjectMap.Entry<WorldObject> object : Int2ObjectMaps.fastIterable(objectsOfTheWorld())) {
            if (!world.contains(object.getIntKey()) && !object.getValue().isPlayer()) {
                arrived.add(object.getValue());
            }
        }
        return arrived;
    }

    private static IntSet handlesOfTheWorld() {
        return new IntOpenHashSet(objectsOfTheWorld().keySet());
    }

    /** Itself, since what the world hands out is a copy of all of it, too dear for every move against an NPC brought. */
    @SuppressWarnings("unchecked")
    private static Int2ObjectMap<WorldObject> objectsOfTheWorld() {
        return (Int2ObjectMap<WorldObject>) ReflectionTestUtils.getField(World.class, "allObjects");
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
        return progressOf(point) + " " + point.items() + " " + point.playerClass() + " " + point.level();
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

    /** @param bySequels the points only a sequel leads to */
    private record Reached(Set<QuestPoint> points, Set<QuestPoint> bySequels) {
        private static Reached none() {
            return new Reached(new LinkedHashSet<>(), new LinkedHashSet<>());
        }

        private void add(Reached other) {
            points.addAll(other.points());
            bySequels.addAll(other.bySequels());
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
     * @param sequels the moves offered by what a case has brought, each with the state it was offered in
     * @param endless the kills, each with the progress it was made at, whose hunt has no end
     * @param unanswered the NPCs that tell the script of hits or skills, and to none of them it has done anything yet
     */
    @Builder(toBuilder = true)
    private record Recording(
            Quest quest,
            QuestPlan plan,
            QuestPages pages,
            IntSet world,
            ScriptMemory memory,
            SortedSet<String> lines,
            Set<String> followed,
            SortedSet<String> notes,
            Set<String> endless,
            Set<String> sequels,
            SortedSet<Integer> unanswered) {}

    /**
     * @param end where the character is then
     * @param after what decides the next answer
     * @param events the links the page offers
     * @param sequels the moves its NPCs and timers offer
     * @param around what decides the answer to a sequel besides {@code after}
     * @param exception {@code null} when the script threw none
     */
    @Builder(toBuilder = true)
    private record Answer(
            List<Play> path,
            String text,
            QuestPoint end,
            String after,
            Set<String> events,
            List<QuestMove> sequels,
            String around,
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
