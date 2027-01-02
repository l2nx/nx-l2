/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.Scripts;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * What to play of a quest, stored beside the record, so that its next version plays the same cases.
 *
 * @param levels to begin the quest at, besides the highest
 * @param classes to play besides the usual one
 * @param others the quests it asks about, {@code null} in a plan written before they were played
 * @param hits the NPCs that tell the script of a hit, {@code null} in a plan written before hits were played, as the next two
 * @param casts the NPCs that tell it of a skill cast near them
 * @param skills the skills it asks for
 * @param party {@code null} for a script that never looks at a party, and in a plan written before one was played
 * @param variables the numbers of its own the script reads, {@code null} in a plan written before they were set
 * @param ranks what a player has to be for it, {@code null} in a plan written before one was
 * @param clanLevels of a clan to begin the quest with, {@code null} in a plan written before they were played, as the next three
 * @param residences what the clan of the player has to hold
 * @param seedStages of the Seed of Infinity to begin the quest at
 * @param uses the items the script answers with a page when they are used
 * @param events the links, and of an old script the timers too, to tell which of them no case reached
 */
@Builder(toBuilder = true)
record QuestPlan(
        SortedSet<Integer> steps,
        SortedSet<Integer> memoStates,
        SortedSet<Integer> levels,
        SortedSet<PlayerClass> classes,
        SortedSet<String> others,
        SortedSet<Integer> items,
        SortedSet<Integer> talks,
        SortedSet<Integer> firstTalks,
        SortedSet<Integer> kills,
        SortedSet<Integer> hits,
        SortedSet<Integer> casts,
        SortedSet<Integer> skills,
        PartyMoves party,
        SortedSet<String> variables,
        SortedSet<Rank> ranks,
        SortedSet<Integer> clanLevels,
        SortedSet<Circumstances.Residence> residences,
        SortedSet<Integer> seedStages,
        SortedSet<Integer> uses,
        SortedSet<String> events) {
    private static final List<EventType> PLAYED = List.of(
            EventType.ON_NPC_FIRST_TALK,
            EventType.ON_ATTACKABLE_KILL,
            EventType.ON_ATTACKABLE_ATTACK,
            EventType.ON_NPC_SKILL_SEE);

    QuestPlan {
        others = others == null ? new TreeSet<>() : others;
        variables = variables == null ? new TreeSet<>() : variables;
        ranks = ranks == null ? new TreeSet<>() : ranks;
        clanLevels = clanLevels == null ? new TreeSet<>() : clanLevels;
        residences = residences == null ? new TreeSet<>() : residences;
        seedStages = seedStages == null ? new TreeSet<>() : seedStages;
        uses = uses == null ? new TreeSet<>() : uses;
    }

    static QuestPlan of(Quest quest, QuestSources sources, Scripts scripts) {
        final boolean rewritten = QuestSources.isRewritten(quest);
        final List<AbstractEventListener> listeners = new ArrayList<>(quest.getListeners());
        if (rewritten) {
            listeners.addAll(listenersOf(quest.getName()));
        }
        return builder()
                .steps(sources.steps())
                .memoStates(sources.memoStates())
                .levels(sources.levels())
                .classes(sources.classes())
                .others(sources.others())
                .items(Stream.concat(
                                sources.items().stream(),
                                Stream.ofNullable(quest.getRegisteredItemIds())
                                        .flatMapToInt(Arrays::stream)
                                        .boxed())
                        .collect(Collectors.toCollection(TreeSet::new)))
                .talks(Quests.current().npcsOf(quest))
                .firstTalks(npcIds(listeners, EventType.ON_NPC_FIRST_TALK))
                .kills(npcIds(listeners, EventType.ON_ATTACKABLE_KILL))
                .hits(npcIds(listeners, EventType.ON_ATTACKABLE_ATTACK))
                .casts(npcIds(listeners, EventType.ON_NPC_SKILL_SEE))
                .skills(sources.skills())
                .party(sources.party())
                .variables(sources.variables())
                .ranks(sources.ranks())
                .clanLevels(sources.clanLevels())
                .residences(sources.residences())
                .seedStages(sources.seedStages())
                .uses(listeners.stream()
                        .filter(listener -> listener.getType() == EventType.ON_ITEM_TALK)
                        .map(listener -> ((ItemTemplate) listener.getContainer()).getId())
                        .collect(Collectors.toCollection(TreeSet::new)))
                .events(rewritten ? new TreeSet<>(scripts.eventsOf(quest.getName())) : sources.events())
                .build();
    }

    /** What a rewritten script reacts to at the NPCs, besides the talks, and the items it answers. */
    private static List<AbstractEventListener> listenersOf(String script) {
        final ItemData items = ItemData.getInstance();
        return Stream.concat(
                        NpcData.getInstance().getTemplates(_ -> true).stream()
                                .flatMap(template ->
                                        PLAYED.stream().flatMap(type -> template.getListeners(type).stream())),
                        IntStream.range(0, items.getArraySize())
                                .mapToObj(items::getTemplate)
                                .filter(Objects::nonNull)
                                .flatMap(item -> item.getListeners(EventType.ON_ITEM_TALK).stream()))
                .filter(listener -> (listener.getOwner() instanceof Script owner)
                        && owner.name().equals(script))
                .toList();
    }

    static SortedSet<Integer> npcIds(List<AbstractEventListener> listeners, EventType type) {
        return listeners.stream()
                .filter(listener -> listener.getType() == type)
                .map(listener -> listener.getContainer() instanceof NpcTemplate template ? template.getId() : null)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
