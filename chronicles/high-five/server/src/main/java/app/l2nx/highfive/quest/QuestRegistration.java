/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class QuestRegistration {
    private final ScriptRegistration on;
    private final Quest quest;
    private final Quests quests;
    private final Map<Integer, QuestTalks> talks = new HashMap<>();

    /** The items that leave the player with the end of the quest. */
    public QuestRegistration items(int... itemIds) {
        for (int itemId : itemIds) {
            if (ItemData.getInstance().getTemplate(itemId) == null) {
                on.mistake("no item " + itemId);
            }
        }
        quest.registerQuestItems(itemIds);
        return this;
    }

    public QuestStart start(int npcId) {
        quest.addStartNpc(npcId);
        final QuestStart start = new QuestStart(this, on, npcId, on.begin("the start at the NPC " + npcId));
        talksAt(npcId).startWith(start);
        return start;
    }

    public StepChoice<QuestTalkAnswer> talk(int npcId) {
        final QuestTalks talksOfNpc = talksAt(npcId);
        final Runnable finished = on.begin("a talk with the NPC " + npcId);
        return new StepChoice<>(steps -> new QuestTalkAnswer(on, talksOfNpc, steps, _ -> true, finished));
    }

    /** To a player who has completed the quest: else the NPC of the start says so, and the others have nothing for them. */
    public QuestTalkAnswer talkAfterwards(int npcId) {
        return talkAfterwards(npcId, _ -> true);
    }

    /** As {@link #talkAfterwards(int)}, only for these players: to the others the NPC talks as without it. */
    public QuestTalkAnswer talkAfterwards(int npcId, Predicate<Player> who) {
        return new QuestTalkAnswer(on, talksAt(npcId), Steps.COMPLETED, who, on.begin("a talk with the NPC " + npcId));
    }

    /** @param events the fixed texts of the links after the name of the script */
    public StepChoice<QuestLinkAnswer> link(int npcId, String... events) {
        final Runnable finished = on.begin("the link " + Arrays.toString(events) + " of the NPC " + npcId);
        return new StepChoice<>(steps -> new QuestLinkAnswer(this, on, npcId, events, steps, finished));
    }

    public StepChoice<QuestKillReceiver> kill(int... npcIds) {
        final Runnable finished = on.begin("a kill of the NPC " + Arrays.toString(npcIds));
        return new StepChoice<>(steps -> new QuestKillReceiver(this, on, npcIds, steps, finished));
    }

    QuestProgress progressOf(Player player) {
        return quests.progressOf(player, quest);
    }

    void repeatDaily() {
        quests.repeatDaily(quest);
    }

    /** The talks with one NPC share one handler, which chooses by the progress of the player. */
    private QuestTalks talksAt(int npcId) {
        return talks.computeIfAbsent(npcId, _ -> {
            final QuestTalks talksOfNpc = new QuestTalks(this, on, npcId);
            // The quest list of the NPC finds the quest by this mark.
            quest.addTalkId(npcId);
            on.npc(npcId).talk(talksOfNpc::answer);
            return talksOfNpc;
        });
    }
}
