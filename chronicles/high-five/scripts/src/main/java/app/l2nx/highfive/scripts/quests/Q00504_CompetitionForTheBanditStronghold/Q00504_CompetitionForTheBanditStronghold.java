/*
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
package app.l2nx.highfive.scripts.quests.Q00504_CompetitionForTheBanditStronghold;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSieges;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * @author LordWinter
 */
@RequiredArgsConstructor
public final class Q00504_CompetitionForTheBanditStronghold implements Script {
    // NPC
    private static final int MESSENGER = 35437;

    // Monsters
    private static final int[] MOBS = {20570, 20571, 20572, 20573, 20574};

    // Items
    private static final int TARLK_AMULET = 4332;
    private static final int TROPHY_OF_ALLIANCE = 5009;

    // Misc
    private static final int MOST_CHALLENGERS = 5;
    private static final int AMULETS = 30;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;
    private final HallSieges sieges;

    @Override
    public void register(ScriptRegistration on) {
        // The amulets are not named as items of the quest: what is left of them stays with the player.
        final QuestRegistration quest = quests.define(on, 504);

        quest.start(MESSENGER).requires(this::hasRoomForAClan, "35437-00.htm").startAtOnce("35437-01.htm");
        quest.talk(MESSENGER).atAnyStep().run(this::reward);

        quest.kill(MOBS).atStep(COLLECT).byKiller().run(this::collect);
    }

    private boolean hasRoomForAClan(Player player) {
        return sieges.hall(ClanHallSiege.BANDIT_STRONGHOLD).getSiege().getAttackerCount() < MOST_CHALLENGERS;
    }

    private void collect(QuestKill kill) {
        // Every amulet sounds as a milestone, so the sound of a trophy is left out.
        if (items.collect(kill.player(), kill.npc(), TARLK_AMULET, 1, 1, AMULETS, 1, false)) {
            kill.progress().advanceTo(RETURN);
        } else {
            quests.playMilestone(kill.player());
        }
    }

    private void reward(QuestTalk talk) {
        if (!items.take(talk.player(), TARLK_AMULET, AMULETS)) {
            talk.open("35437-02.htm");
            return;
        }

        items.reward(talk.player(), TROPHY_OF_ALLIANCE, 1);
        talk.progress().drop();
        talk.open("35437-03.htm");
    }
}
