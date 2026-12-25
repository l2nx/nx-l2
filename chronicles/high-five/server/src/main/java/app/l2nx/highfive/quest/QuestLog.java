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

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.npcservice.ImpossibleRequest;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.quest.model.QuestStates;
import app.l2nx.highfive.quest.repository.CharacterQuestVariable;
import app.l2nx.highfive.quest.repository.QuestTable;
import app.l2nx.highfive.quest.view.QuestLogShown;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** The quests a character has started or completed. */
@Slf4j
@Component
@RequiredArgsConstructor
public class QuestLog implements PlayerLifecycle {
    private static final int LAST_QUEST_NUMBER = 19_999;
    private static final int TUTORIAL = 255;

    private final QuestTable table;

    /** @return {@code null} for a quest the character never started */
    public static QuestState stateOf(Player player, String quest) {
        final QuestStates states = QuestStates.KEY.get(player);
        return states == null ? null : states.getByQuest().get(quest);
    }

    public static boolean has(Player player, String quest) {
        return stateOf(player, quest) != null;
    }

    /** What the quest window of the client lists: started quests, without the scripts that are none. */
    public static List<Quest> startedBy(Player player) {
        return QuestStates.KEY.require(player).getByQuest().values().stream()
                .filter(QuestState::isStarted)
                .map(QuestState::getQuest)
                .filter(Objects::nonNull)
                .filter(QuestLog::isQuest)
                .toList();
    }

    public static void show(Player player) {
        player.tell(new QuestLogShown(entriesOf(player)));
    }

    /** What the quest window of the client lists. */
    public static List<QuestLogShown.Entry> entriesOf(Player player) {
        final List<QuestLogShown.Entry> quests = new ArrayList<>();
        for (QuestState state : QuestStates.KEY.require(player).getByQuest().values()) {
            final Quest quest = state.isStarted() ? state.getQuest() : null;
            if (quest != null && isQuest(quest)) {
                quests.add(QuestLogShown.Entry.builder()
                        .questId(quest.getId())
                        .step(state.getCond())
                        .stepsDoneMask(state.getStepsDoneMask())
                        .build());
            }
        }
        return quests;
    }

    /** Only a started quest of the client's log is given up. The tutorial is in no log: it goes on by itself. */
    public static void abandon(Player player, int questId) {
        final Quest quest = ScriptManager.getInstance().getQuest(questId);
        final QuestState state =
                (quest == null) || !isQuest(quest) || (questId == TUTORIAL) ? null : stateOf(player, quest.getName());
        if ((state == null) || !state.isStarted()) {
            RefusalLog.write(player, ImpossibleRequest.ABANDON_QUEST, "the quest " + questId);
            return;
        }

        state.exitQuest(true);
        show(player);
    }

    /** Replaces the state the character had in this quest. */
    public static void add(Player player, QuestState state) {
        QuestStates.KEY.require(player).getByQuest().put(state.getQuestName(), state);
    }

    public static void remove(Player player, String quest) {
        QuestStates.KEY.require(player).getByQuest().remove(quest);
        forgetDeathOf(player, quest);
    }

    /** The quest learns when the character dies, until it is exited. */
    public static void askOfDeath(Player player, String quest) {
        QuestStates.KEY.require(player).getAskingOfDeath().add(quest);
    }

    public static void forgetDeathOf(Player player, String quest) {
        QuestStates.KEY.require(player).getAskingOfDeath().remove(quest);
    }

    /** @return a copy: a quest that is told may be exited by that */
    public static List<QuestState> askingOfDeath(Player player) {
        final QuestStates states = QuestStates.KEY.require(player);
        return states.getAskingOfDeath().stream().map(states.getByQuest()::get).toList();
    }

    /** By name. */
    public static List<String> namesOf(Player player) {
        return QuestTable.rowsOf(player).stream()
                .filter(QuestLog::isState)
                .map(row -> row.id().questName())
                .sorted()
                .toList();
    }

    /** By name. */
    public static List<String> namesOf(Player player, String state) {
        return QuestTable.rowsOf(player).stream()
                .filter(row -> isState(row) && state.equals(row.content()))
                .map(row -> row.id().questName())
                .sorted()
                .toList();
    }

    /** By name; a value may be {@code null}. */
    public static Map<String, String> variablesOf(Player player, String quest) {
        final Map<String, String> variables = new LinkedHashMap<>();
        QuestTable.rowsOf(player).stream()
                .filter(row -> !isState(row) && quest.equals(row.id().questName()))
                .forEach(row -> variables.put(row.id().name(), row.content()));
        return variables;
    }

    /** Makes the states from the rows that were read. The character enters the world, once. */
    public static void open(Player player) {
        final QuestStates states = QuestStates.KEY.require(player);
        final List<CharacterQuestVariable> stored = states.getRowsWithoutState();
        final List<CharacterQuestVariable> unknown = new ArrayList<>();
        final Set<String> dropped = new HashSet<>();
        stored.stream().filter(QuestLog::isState).forEach(row -> {
            final Quest quest = ScriptManager.getInstance().getScript(row.id().questName());
            if (quest != null) {
                new QuestState(quest, player, State.getStateId(row.content())).markSaved();
            } else if (GeneralConfig.AUTODELETE_INVALID_QUEST_DATA) {
                dropped.add(row.id().questName());
            } else {
                unknown.add(row);
            }
        });
        stored.stream().filter(row -> !isState(row)).forEach(row -> {
            final Quest quest = ScriptManager.getInstance().getScript(row.id().questName());
            if (quest != null) {
                quest.getQuestState(player, true).setInternal(row.id().name(), row.content());
            } else if (!dropped.contains(row.id().questName())) {
                unknown.add(row);
            }
        });
        if (!unknown.isEmpty() || !dropped.isEmpty()) {
            log.trace("{} has rows of unknown quests: {} kept, {} dropped", player, unknown, dropped);
        }
        states.setRowsWithoutState(List.copyOf(unknown));
        states.setOpen(true);
    }

    /** The other scripts have a number outside this range. */
    static boolean isQuest(Quest quest) {
        return (quest.getId() > 0) && (quest.getId() <= LAST_QUEST_NUMBER);
    }

    private static boolean isState(CharacterQuestVariable row) {
        return QuestTable.STATE.equals(row.id().name());
    }

    @Override
    public void loaded(Player player, SavedRows saved) {
        QuestStates.KEY.attach(player, new QuestStates(saved.of(table)));
    }
}
