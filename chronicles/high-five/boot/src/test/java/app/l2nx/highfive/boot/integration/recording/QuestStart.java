/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.mechanics.script.State;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * What the character is and has when a case begins.
 *
 * @param variables the number that each variable of the script is, {@code null} when it set none yet
 * @param memoState {@code null} when the script set none yet
 * @param around what is so around it, {@link Circumstances#USUAL} for most cases
 * @param completed the other quests it is done with: all the quest asks about, or none
 * @param items the quest items it holds many of
 * @param holds the name of that choice of items
 * @param member the other one of a party of two, {@code null} for a player alone
 */
@Builder(toBuilder = true)
record QuestStart(
        PlayerClass playerClass,
        int level,
        byte state,
        int step,
        Integer memoState,
        Integer variables,
        SortedSet<String> namesOfVariables,
        Set<Rank> ranks,
        Circumstances around,
        Set<String> completed,
        SortedSet<Integer> items,
        String holds,
        QuestStart member) {
    static final PlayerClass USUAL_CLASS = PlayerClass.DUELIST;
    static final int HIGHEST_LEVEL = 85;

    private static final String NOTHING = "nothing";
    private static final String ALL = "all";
    private static final String ONE_OF_EACH = "one of each";
    /** A script that keeps a flag or one of a few choices. */
    private static final int HIGHEST_NUMBER = 4;

    private static final long MANY_ITEMS = 100_000;
    private static final long ADENA = 100_000_000;
    // The names QuestState stores the two under.
    private static final String STEP = "cond";
    private static final String MEMO_STATE = "memoState";
    // A script that keeps both moves them together, so few of the pairs left out can be reached.
    private static final int MAX_PAIRS = 64;
    private static final int MAX_MISSING_ITEMS = 12;

    static Set<QuestStart> allOf(QuestPlan plan) {
        final QuestStart created = builder()
                .playerClass(USUAL_CLASS)
                .level(HIGHEST_LEVEL)
                .state(State.CREATED)
                .ranks(Set.of())
                .around(Circumstances.USUAL)
                .completed(Set.of())
                .items(new TreeSet<>())
                .holds(NOTHING)
                .build();
        final Set<QuestStart> starts = new LinkedHashSet<>();
        addCreated(starts, plan, created);
        if (!plan.others().isEmpty()) {
            addCreated(
                    starts, plan, created.toBuilder().completed(plan.others()).build());
        }
        addStarted(starts, plan, created.toBuilder().state(State.STARTED).build());
        starts.add(created.toBuilder().state(State.COMPLETED).build());
        addWithVariables(starts, plan, created.toBuilder().state(State.STARTED).build());
        addRanked(starts, plan);
        addWithResidence(starts, plan, created);
        addBegunElsewhere(starts, plan, created);
        return starts;
    }

    private static void addWithVariables(Set<QuestStart> starts, QuestPlan plan, QuestStart started) {
        if (plan.variables().isEmpty()) {
            return;
        }
        for (int number = 1; number <= HIGHEST_NUMBER; number++) {
            final QuestStart with = started.toBuilder()
                    .variables(number)
                    .namesOfVariables(plan.variables())
                    .build();
            for (int step : plan.steps()) {
                addWithAndWithoutItems(starts, plan, with.toBuilder().step(step).build());
            }
            for (int memoState : plan.memoStates()) {
                addWithAndWithoutItems(
                        starts,
                        plan,
                        with.toBuilder()
                                .step(plan.steps().getFirst())
                                .memoState(memoState)
                                .build());
            }
        }
    }

    /** Everything once more by a player the quest is for. */
    private static void addRanked(Set<QuestStart> starts, QuestPlan plan) {
        if (plan.ranks().isEmpty()) {
            return;
        }
        for (QuestStart start : List.copyOf(starts)) {
            final QuestStart ranked = start.toBuilder().ranks(plan.ranks()).build();
            starts.add(ranked);
            if (ALL.equals(start.holds())) {
                starts.add(ranked.toBuilder().holds(ONE_OF_EACH).build());
            }
        }
    }

    /** Everything once more by a player whose clan holds what the quest asks for, also with one more of the clan. */
    private static void addWithResidence(Set<QuestStart> starts, QuestPlan plan, QuestStart created) {
        final List<QuestStart> anywhere = List.copyOf(starts);
        for (Circumstances.Residence residence : plan.residences()) {
            final Circumstances around =
                    Circumstances.builder().residence(residence).build();
            final QuestStart ofTheClan = created.toBuilder().around(around).build();
            for (QuestStart start : anywhere) {
                final QuestStart holder = start.toBuilder().around(around).build();
                starts.add(holder);
                if (plan.party() == PartyMoves.ALL) {
                    starts.add(holder.toBuilder().member(ofTheClan).build());
                }
            }
        }
    }

    /** Only the beginning: what a clan and the world have to be like is asked there. */
    private static void addBegunElsewhere(Set<QuestStart> starts, QuestPlan plan, QuestStart created) {
        final QuestStart withAll = created.withAll(plan);
        final List<QuestStart> begun =
                List.of(created, withAll, withAll.toBuilder().holds(ONE_OF_EACH).build());
        Stream.concat(
                        plan.clanLevels().stream()
                                .map(level ->
                                        Circumstances.builder().clanLevel(level).build()),
                        plan.seedStages().stream()
                                .map(stage ->
                                        Circumstances.builder().seedStage(stage).build()))
                .forEach(around -> begun.forEach(start -> starts.add(
                        start.toBuilder().ranks(plan.ranks()).around(around).build())));
    }

    /** One of the two has no quest or both are at the same step. The script chooses among them. */
    static Set<QuestStart> inPartyOf(QuestPlan plan) {
        final Set<QuestStart> starts = new LinkedHashSet<>();
        if (plan.party() == null) {
            return starts;
        }
        final QuestStart without = builder()
                .playerClass(USUAL_CLASS)
                .level(HIGHEST_LEVEL)
                .state(State.CREATED)
                .ranks(Set.of())
                .around(Circumstances.USUAL)
                .completed(Set.of())
                .items(new TreeSet<>())
                .holds(NOTHING)
                .build();
        final QuestStart started = without.toBuilder().state(State.STARTED).build();
        for (int step : plan.steps()) {
            final QuestStart atStep = started.toBuilder().step(step).build();
            addInParty(starts, plan, without, atStep);
            if (isPaired(plan) || (step == plan.steps().getFirst())) {
                plan.memoStates()
                        .forEach(memoState -> addInParty(
                                starts,
                                plan,
                                without,
                                atStep.toBuilder().memoState(memoState).build()));
            }
        }
        return starts;
    }

    private static void addInParty(Set<QuestStart> starts, QuestPlan plan, QuestStart without, QuestStart atStep) {
        for (QuestStart start : List.of(atStep, atStep.withAll(plan))) {
            starts.add(without.toBuilder().member(start).build());
            starts.add(start.toBuilder().member(start).build());
        }
        starts.add(atStep.withAll(plan).toBuilder().member(without).build());
    }

    private static boolean isPaired(QuestPlan plan) {
        return (plan.steps().size() * plan.memoStates().size()) <= MAX_PAIRS;
    }

    private static void addCreated(Set<QuestStart> starts, QuestPlan plan, QuestStart created) {
        final SortedSet<Integer> levels = new TreeSet<>(plan.levels());
        levels.add(HIGHEST_LEVEL);
        for (PlayerClass playerClass : classesOf(plan)) {
            for (int level : levels) {
                starts.add(created.toBuilder()
                        .playerClass(playerClass)
                        .level(level)
                        .build());
            }
        }
        starts.add(created.withAll(plan));
    }

    private static void addStarted(Set<QuestStart> starts, QuestPlan plan, QuestStart started) {
        final boolean paired = isPaired(plan);
        for (int step : plan.steps()) {
            final QuestStart atStep = started.toBuilder().step(step).build();
            for (PlayerClass playerClass : classesOf(plan)) {
                addWithAndWithoutItems(
                        starts,
                        plan,
                        atStep.toBuilder().playerClass(playerClass).build());
            }
            if (plan.items().size() <= MAX_MISSING_ITEMS) {
                plan.items().forEach(item -> starts.add(atStep.withAllBut(plan, item)));
            }
            if (paired || (step == plan.steps().getFirst())) {
                plan.memoStates()
                        .forEach(memoState -> addWithAndWithoutItems(
                                starts,
                                plan,
                                atStep.toBuilder().memoState(memoState).build()));
            }
        }
    }

    private static void addWithAndWithoutItems(Set<QuestStart> starts, QuestPlan plan, QuestStart start) {
        starts.add(start);
        starts.add(start.withAll(plan));
    }

    private static SortedSet<PlayerClass> classesOf(QuestPlan plan) {
        final SortedSet<PlayerClass> classes = new TreeSet<>(plan.classes());
        classes.add(USUAL_CLASS);
        return classes;
    }

    private QuestStart withAll(QuestPlan plan) {
        return toBuilder().items(plan.items()).holds(ALL).build();
    }

    private QuestStart withAllBut(QuestPlan plan, int item) {
        final SortedSet<Integer> rest = new TreeSet<>(plan.items());
        rest.remove(item);
        return toBuilder().items(rest).holds("all but " + item).build();
    }

    QuestPoint point() {
        final Map<String, String> variablesOfTheQuest = new TreeMap<>();
        if (state == State.STARTED) {
            variablesOfTheQuest.put(STEP, Integer.toString(step));
        }
        if (memoState != null) {
            variablesOfTheQuest.put(MEMO_STATE, memoState.toString());
        }
        if (variables != null) {
            namesOfVariables.forEach(name -> variablesOfTheQuest.put(name, variables.toString()));
        }
        return QuestPoint.builder()
                .playerClass(playerClass)
                .level(level)
                .ranks(ranks)
                .around(around)
                .state(state == State.CREATED ? null : state)
                .completed(completed)
                .variables(variablesOfTheQuest)
                .items(
                        NOTHING.equals(holds)
                                ? new TreeMap<>()
                                : countsOf(items, ONE_OF_EACH.equals(holds) ? 1 : MANY_ITEMS))
                .member(member == null ? null : member.point())
                .build();
    }

    private static SortedMap<Integer, Long> countsOf(Set<Integer> itemIds, long many) {
        final SortedMap<Integer, Long> counts = new TreeMap<>();
        counts.put(Inventory.ADENA_ID, ADENA);
        for (int itemId : itemIds) {
            final ItemTemplate template = ItemData.getInstance().getTemplate(itemId);
            if (template != null) {
                counts.put(itemId, template.isStackable() ? many : 1);
            }
        }
        return counts;
    }

    @Override
    public String toString() {
        final List<String> parts = new ArrayList<>();
        parts.add(nameOf(state));
        if (state == State.STARTED) {
            parts.add("step " + step);
        }
        if (memoState != null) {
            parts.add("memo " + memoState);
        }
        if (variables != null) {
            parts.add("variables " + variables);
        }
        ranks.forEach(rank -> parts.add(rank.name()));
        if (!completed.isEmpty()) {
            parts.add("others done");
        }
        parts.add("holds " + holds);
        if (playerClass != USUAL_CLASS) {
            parts.add(playerClass.name());
        }
        if (level != HIGHEST_LEVEL) {
            parts.add("level " + level);
        }
        if (!around.equals(Circumstances.USUAL)) {
            parts.add(around.toString());
        }
        if (member != null) {
            parts.add("member " + member.asMember());
        }
        return String.join(", ", parts);
    }

    private String asMember() {
        if (state == State.CREATED) {
            return "without the quest";
        }
        return "at step " + step + (memoState == null ? "" : ", memo " + memoState) + ", holds " + holds;
    }

    static String nameOf(byte state) {
        return switch (state) {
            case State.CREATED -> "CREATED";
            case State.STARTED -> "STARTED";
            case State.COMPLETED -> "COMPLETED";
            default -> throw new IllegalArgumentException("Quest state " + state);
        };
    }
}
