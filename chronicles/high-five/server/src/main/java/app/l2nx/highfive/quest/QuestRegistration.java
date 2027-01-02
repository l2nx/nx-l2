/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class QuestRegistration {
    private final ScriptRegistration on;
    private final Quest quest;
    private final Quests quests;
    private final Map<Integer, QuestTalks> talks = new HashMap<>();

    /** The items that leave the player with the end of the quest, all at once. */
    public QuestRegistration items(int... itemIds) {
        if (quest.getRegisteredItemIds() != null) {
            on.mistake("the items of the quest " + quest.getName() + " are named twice");
        }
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

    public QuestItemStart startDailyByItem(int itemId, String doneTodayPage) {
        on.requirePage(doneTodayPage);
        repeatDaily();
        return new QuestItemStart(this, on, itemId, doneTodayPage, on.begin("the start by the item " + itemId));
    }

    public StepChoice<QuestTalkAnswer> talk(int npcId) {
        final QuestTalks talksOfNpc = talksAt(npcId);
        final Runnable finished = on.begin("a talk with the NPC " + npcId);
        return new StepChoice<>(steps -> new QuestTalkAnswer(on, talksOfNpc, steps, _ -> true, finished));
    }

    /** A talk after completion; without one the NPC of the start says the quest is done and other NPCs have nothing. */
    public QuestTalkAnswer talkAfterwards(int npcId) {
        return talkAfterwards(npcId, _ -> true);
    }

    public QuestTalkAnswer talkAfterwards(int npcId, Predicate<Player> who) {
        return new QuestTalkAnswer(on, talksAt(npcId), Steps.COMPLETED, who, on.begin("a talk with the NPC " + npcId));
    }

    /**
     * To a player who is not on the quest but helps another one with theirs; comes before the offer and the thanks.
     *
     * @param who only whoever can help somebody now: to the others the NPC talks as without it
     */
    public void talkToHelper(int npcId, Predicate<Player> who, Consumer<Talk> handler) {
        talkToHelperFirst(npcId, player -> !progressOf(player).isStarted() && who.test(player), handler);
    }

    /** As {@link #talkToHelper}, only that a helper who is on the quest too is answered as a helper, not by their step. */
    public void talkToHelperFirst(int npcId, Predicate<Player> who, Consumer<Talk> handler) {
        talksAt(npcId).addHelpers(who, handler);
        quests.askForHelp(quest, npcId, who);
    }

    /**
     * The NPC gives the item again to whoever talks with them at these steps and has none.
     * Only for an item that nobody else can get from the player.
     */
    public void giveAgain(Items items, int npcId, int itemId, int step, int... more) {
        giveAgain(items, npcId, itemId, _ -> true, step, more);
    }

    /** @param owed whether the player has not handed the item in yet, where the step does not tell */
    public void giveAgain(Items items, int npcId, int itemId, Predicate<QuestProgress> owed, int step, int... more) {
        final ItemTemplate item = ItemData.getInstance().getTemplate(itemId);
        if ((item == null) || !item.isQuestItem()) {
            on.mistake("no quest item " + itemId + " to give again");
        }
        talksAt(npcId).giveAgain(items, itemId, Steps.of(step, more), owed);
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
