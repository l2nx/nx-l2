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
package app.l2nx.highfive.quest;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.PcCafePointsManager;
import app.l2nx.highfive.managers.Premiums;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.QuestType;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.skill.QuestsDone;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.Builder;
import org.springframework.stereotype.Component;

/** Where a script defines its quest and asks how far a player is in another; and what a quest gives that is no item. */
@Component
@SingleWriter
public class Quests implements QuestsDone {
    private static final int VICTORY = 3;
    private static final String FOUND = "ItemSound.quest_itemget";
    private static final String MILESTONE = "ItemSound.quest_middle";

    // TODO: static bridge for QuestLog, and for //show_quests, //quest_info and //setcharquest, whose handlers are no
    // beans; delete when they are (#384).
    private static Quests current;

    private final Map<String, Quest> byName = new LinkedHashMap<>();
    private final Map<Integer, List<Quest>> beginning = new HashMap<>();
    /** A quest that begins at an NPC talks there too. */
    private final Map<Integer, List<Quest>> talking = new HashMap<>();

    private final List<HelpWanted> helpWanted = new ArrayList<>();

    /** @param who may help somebody with the quest at this NPC now */
    @Builder(toBuilder = true)
    private record HelpWanted(Quest quest, int npcId, Predicate<Player> who) {}

    public Quests() {
        current = this;
    }

    public static Quests current() {
        WorldPartition.assertOwner();
        return current;
    }

    /** @param questId the number the client knows the quest by */
    public QuestRegistration define(ScriptRegistration on, int questId) {
        WorldPartition.assertOwner();
        return define(on, questId, questId);
    }

    /** @param titledAs the quest whose title the client shows in the list of an NPC, for one of which it has no title */
    public QuestRegistration define(ScriptRegistration on, int questId, int titledAs) {
        WorldPartition.assertOwner();
        on.useQuestWindow(questId);
        return new QuestRegistration(on, add(new Quest(questId, on.script().name(), titledAs, true)), this);
    }

    /**
     * A quest that no NPC gives: the log of the client shows it. Only the script begins and ends it, the player cannot give it up. One script
     * may have many of them.
     *
     * @param name what its progress is stored by
     * @param questId the number the client knows the quest by
     */
    public void defineForTheLog(String name, int questId) {
        WorldPartition.assertOwner();
        add(new Quest(questId, name, questId, false));
    }

    /**
     * As {@link #defineForTheLog}, but the player may give it up, and its progress goes with it: what has to stay the script keeps in a
     * {@code CharacterValue}.
     */
    public void defineAbandonable(String name, int questId) {
        WorldPartition.assertOwner();
        add(new Quest(questId, name, questId, true));
    }

    /** A second quest of the same name takes the place of the first. */
    private Quest add(Quest quest) {
        byName.put(quest.getName(), quest);
        return quest;
    }

    /** @return {@code null} when there is no quest of this name */
    public Quest find(String name) {
        WorldPartition.assertOwner();
        return byName.get(name);
    }

    /** @return {@code null} when no quest has the number */
    Quest find(int questId) {
        return byName.values().stream()
                .filter(quest -> quest.getId() == questId)
                .findFirst()
                .orElse(null);
    }

    Quest require(String name) {
        return Objects.requireNonNull(find(name), () -> "no script has defined the quest " + name);
    }

    /** @param quest the script of the quest */
    public QuestProgress of(Player player, Class<?> quest) {
        WorldPartition.assertOwner();
        return byName(player, quest.getSimpleName());
    }

    @Override
    public boolean isCompleted(Player player, String quest) {
        WorldPartition.assertOwner();
        return QuestLog.isCompleted(player, quest);
    }

    /** As {@link #of}, for a quest that has no script of its own, see {@link #defineForTheLog}. */
    public QuestProgress byName(Player player, String quest) {
        WorldPartition.assertOwner();
        return new QuestProgress(require(quest), player);
    }

    /**
     * The quest counts as done, whether the player has begun it or not: its quest items go, nothing is paid and no sound plays. Nothing
     * happens to one that is done.
     *
     * @param quest the script of the quest
     */
    public void complete(Player player, Class<?> quest) {
        WorldPartition.assertOwner();
        final QuestState state = QuestLog.stateOrNew(player, require(quest.getSimpleName()));
        if (!state.isCompleted()) {
            // Only a started quest can end.
            state.setState(State.STARTED);
            state.exitQuest(QuestType.ONE_TIME);
        }
    }

    /**
     * The quest of another player this one helps. Whether they stand near is not asked: ask {@link #isNear} where the
     * page of the client wants both to be there.
     *
     * @param other {@code null} for one who is not in the game
     * @return {@code null} when the other is not in the game, not of the same party or clan, or not on the quest
     */
    public CompanionProgress ofCompanion(Player player, Player other, Class<?> quest) {
        WorldPartition.assertOwner();
        if ((other == null) || (other == player) || !other.isOnline() || !areTogether(player, other)) {
            return null;
        }

        final QuestProgress progress = of(other, quest);
        return progress.isStarted() ? new CompanionProgress(progress) : null;
    }

    private static boolean areTogether(Player player, Player other) {
        return ((player.getParty() != null) && (player.getParty() == other.getParty()))
                || ((player.getClan() != null) && (player.getClan() == other.getClan()));
    }

    /**
     * Whether the player is alive and no farther from the NPC, in the same instance, than a member of a party who still
     * has a share.
     *
     * @param player {@code null} for one who is not in the game
     */
    public boolean isNear(Player player, Npc npc) {
        WorldPartition.assertOwner();
        return (player != null)
                && !player.isDead()
                && LocationUtil.checkIfInRange(GameSettings.PARTY.get().range(), npc, player, true);
    }

    /** Each quest that begins or talks at the NPC once, those that begin there first. */
    public Collection<Quest> at(int npcId) {
        WorldPartition.assertOwner();
        final Set<Quest> quests = new LinkedHashSet<>(beginningAt(npcId));
        quests.addAll(talkingAt(npcId));
        return quests;
    }

    /** The numbers of the NPCs at which the quest begins or talks. */
    public SortedSet<Integer> npcsOf(Quest quest) {
        WorldPartition.assertOwner();
        return npcsOf(quest, talking);
    }

    /** The numbers of the NPCs at which the quest begins. */
    public SortedSet<Integer> startNpcsOf(Quest quest) {
        WorldPartition.assertOwner();
        return npcsOf(quest, beginning);
    }

    private static SortedSet<Integer> npcsOf(Quest quest, Map<Integer, List<Quest>> byNpc) {
        return byNpc.entrySet().stream()
                .filter(npc -> npc.getValue().contains(quest))
                .map(Map.Entry::getKey)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    void beginAt(int npcId, Quest quest) {
        beginning.computeIfAbsent(npcId, _ -> new ArrayList<>()).add(quest);
    }

    void talkAt(int npcId, Quest quest) {
        talking.computeIfAbsent(npcId, _ -> new ArrayList<>()).add(quest);
    }

    List<Quest> beginningAt(int npcId) {
        return beginning.getOrDefault(npcId, List.of());
    }

    List<Quest> talkingAt(int npcId) {
        return talking.getOrDefault(npcId, List.of());
    }

    void askForHelp(Quest quest, int npcId, Predicate<Player> who) {
        helpWanted.add(HelpWanted.builder().quest(quest).npcId(npcId).who(who).build());
    }

    /** The quests of others this player can help with at the NPC, though they have none of them themselves. */
    List<Quest> helpWantedOf(Player player, Npc npc) {
        return helpWanted.stream()
                .filter(help -> (help.npcId() == npc.getId()) && help.who().test(player))
                .map(HelpWanted::quest)
                .toList();
    }

    /** The sound of a trophy found, where {@code Items} gives it without one. */
    public void playFound(Player player) {
        WorldPartition.assertOwner();
        player.getPort().emit(new SoundPlayed(FOUND));
    }

    /** The sound of a new step, where the quest stays at its step. */
    public void playMilestone(Player player) {
        WorldPartition.assertOwner();
        player.getPort().emit(new SoundPlayed(MILESTONE));
    }

    /** The gesture of a player who passed the test of a class; only they see it. */
    public void celebrate(Player player) {
        WorldPartition.assertOwner();
        player.getPort()
                .emit(GestureShown.builder()
                        .handle(player.getObjectId())
                        .gesture(VICTORY)
                        .build());
    }

    /** With the rates of quest rewards and of a premium account. */
    public void rewardExperience(Player player, long exp, int sp) {
        WorldPartition.assertOwner();
        final boolean premium = Premiums.isOn(player);
        final long ratedExp =
                premium ? (long) (exp * GameSettings.PREMIUM_RATES.get().quest().xp()) : exp;
        final int ratedSp =
                premium ? (int) (sp * GameSettings.PREMIUM_RATES.get().quest().sp()) : sp;
        final RatesSettings.Quest quest = GameSettings.RATES.get().quest();
        player.addExpAndSp((long) player.calcStat(Stat.EXPSP_RATE, ratedExp * quest.xp(), null, null), (int)
                player.calcStat(Stat.EXPSP_RATE, ratedSp * quest.sp(), null, null));
        PcCafePointsManager.givePcCafePoint(player, (long) (ratedExp * quest.xp()));
    }
}
