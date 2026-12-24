/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00159_ProtectTheWaterSource;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Protect the Water Source (159)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00159_ProtectTheWaterSource implements Script {
    // NPC
    private static final int ASTERIOS = 30154;

    // Monster
    private static final int PLAGUE_ZOMBIE = 27017;

    // Items
    private static final int PLAGUE_DUST = 1035;
    private static final int HYACINTH_CHARM = 1071;
    private static final int HYACINTH_CHARM2 = 1072;

    // Misc
    private static final int MIN_LEVEL = 12;
    private static final int SECOND_DUSTS = 5;
    private static final double CHANCE = 0.4;

    private static final int FIND_DUST = 1;
    private static final int BRING_DUST = 2;
    private static final int COLLECT_DUSTS = 3;
    private static final int RETURN = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 159).items(PLAGUE_DUST, HYACINTH_CHARM, HYACINTH_CHARM2);

        quest.start(ASTERIOS)
                .requires(player -> player.getRace() == Race.ELF, "30154-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30154-02.htm")
                .offer("30154-03.htm")
                .accept("30154-04.htm", this::begin);
        quest.talk(ASTERIOS).atStep(FIND_DUST).run(this::askForDust);
        quest.talk(ASTERIOS).atStep(BRING_DUST).run(this::changeCharm);
        quest.talk(ASTERIOS).atStep(COLLECT_DUSTS).run(this::askForDusts);
        quest.talk(ASTERIOS).atStep(RETURN).run(this::reward);

        quest.kill(PLAGUE_ZOMBIE).atStep(FIND_DUST).byKiller().run(this::findDust);
        quest.kill(PLAGUE_ZOMBIE).atStep(COLLECT_DUSTS).byKiller().run(this::collectDusts);
    }

    private void begin(QuestClick click) {
        items.give(click.player(), HYACINTH_CHARM, 1);
        click.open("30154-04.htm");
    }

    private void askForDust(QuestTalk talk) {
        if (items.has(talk.player(), HYACINTH_CHARM) && !items.has(talk.player(), PLAGUE_DUST)) {
            talk.open("30154-05.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void changeCharm(QuestTalk talk) {
        if (!items.hasAll(talk.player(), HYACINTH_CHARM, PLAGUE_DUST)) {
            talk.openNothingHere();
            return;
        }

        items.takeAll(talk.player(), HYACINTH_CHARM, PLAGUE_DUST);
        items.give(talk.player(), HYACINTH_CHARM2, 1);
        talk.progress().advanceTo(COLLECT_DUSTS);
        talk.open("30154-06.html");
    }

    private void askForDusts(QuestTalk talk) {
        if (items.has(talk.player(), HYACINTH_CHARM2)) {
            talk.open("30154-07.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void findDust(QuestKill kill) {
        if (items.has(kill.player(), HYACINTH_CHARM)
                && !items.has(kill.player(), PLAGUE_DUST)
                && items.collect(kill.player(), kill.npc(), PLAGUE_DUST, 1, 1, CHANCE)) {
            kill.progress().advanceQuietlyTo(BRING_DUST);
        }
    }

    private void collectDusts(QuestKill kill) {
        if (items.has(kill.player(), HYACINTH_CHARM2)
                && items.collect(kill.player(), kill.npc(), PLAGUE_DUST, 1, SECOND_DUSTS, CHANCE)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (!items.has(talk.player(), HYACINTH_CHARM2) || (items.count(talk.player(), PLAGUE_DUST) < SECOND_DUSTS)) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(talk.player(), 18250);
        talk.progress().finish();
        talk.open("30154-08.html");
    }
}
