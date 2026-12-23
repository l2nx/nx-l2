/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.script.Quest;
import java.util.Arrays;
import java.util.Objects;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * What to play of a quest, stored beside the record: a rewritten script no longer names the old cases.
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
 * @param events the links and timers the old source names, to tell which of them no case reached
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
    QuestPlan {
        others = others == null ? new TreeSet<>() : others;
        variables = variables == null ? new TreeSet<>() : variables;
        ranks = ranks == null ? new TreeSet<>() : ranks;
        clanLevels = clanLevels == null ? new TreeSet<>() : clanLevels;
        residences = residences == null ? new TreeSet<>() : residences;
        seedStages = seedStages == null ? new TreeSet<>() : seedStages;
        uses = uses == null ? new TreeSet<>() : uses;
    }

    static QuestPlan of(Quest quest, QuestSources sources) {
        final SortedSet<Integer> talks = npcIds(quest, EventType.ON_NPC_TALK);
        talks.addAll(npcIds(quest, EventType.ON_NPC_QUEST_START));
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
                .talks(talks)
                .firstTalks(npcIds(quest, EventType.ON_NPC_FIRST_TALK))
                .kills(npcIds(quest, EventType.ON_ATTACKABLE_KILL))
                .hits(npcIds(quest, EventType.ON_ATTACKABLE_ATTACK))
                .casts(npcIds(quest, EventType.ON_NPC_SKILL_SEE))
                .skills(sources.skills())
                .party(sources.party())
                .variables(sources.variables())
                .ranks(sources.ranks())
                .clanLevels(sources.clanLevels())
                .residences(sources.residences())
                .seedStages(sources.seedStages())
                .uses(quest.getListeners().stream()
                        .filter(listener -> listener.getType() == EventType.ON_ITEM_TALK)
                        .map(listener -> ((ItemTemplate) listener.getContainer()).getId())
                        .collect(Collectors.toCollection(TreeSet::new)))
                .events(sources.events())
                .build();
    }

    private static SortedSet<Integer> npcIds(Quest quest, EventType type) {
        return quest.getListeners().stream()
                .filter(listener -> listener.getType() == type)
                .map(listener -> listener.getContainer() instanceof NpcTemplate template ? template.getId() : null)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
    }
}
