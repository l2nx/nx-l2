/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.script.ScriptRegistration;
import org.springframework.stereotype.Component;

/** The scope of a quest: its handlers run only for a player at the step they name. */
@Component
public class Quests {
    private static final int VICTORY = 3;

    /** @param questId the number the client knows the quest by */
    public QuestRegistration define(ScriptRegistration on, int questId) {
        on.useQuestWindow(questId);
        // What the old code sees of the quest: its number, its name and its items. It answers nothing.
        final Quest quest = new Quest(questId, on.script().name());
        quest.register();
        ScriptManager.getInstance().addNewQuest(quest);
        return new QuestRegistration(on, quest);
    }

    /** @param quest the script of the quest, old or new */
    public QuestProgress of(Player player, Class<?> quest) {
        return new QuestProgress(ScriptManager.getInstance().getScript(quest.getSimpleName()), player);
    }

    /** The sound of a new step, where the quest stays at its step. */
    public void playMilestone(Player player) {
        Quest.playSound(player, QuestSound.ITEMSOUND_QUEST_MIDDLE);
    }

    /** The gesture of a player who passed the test of a class; only they see it. */
    public void celebrate(Player player) {
        player.getPort()
                .emit(GestureShown.builder()
                        .handle(player.getObjectId())
                        .gesture(VICTORY)
                        .build());
    }

    /** With the rates of quest rewards. */
    public void rewardAdena(Player player, long count) {
        Quest.giveAdena(player, count, true);
    }

    /** With the rates of quest rewards. */
    public void rewardExperience(Player player, long exp, int sp) {
        Quest.addExpAndSp(player, exp, sp);
    }
}
