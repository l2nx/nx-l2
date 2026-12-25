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
package app.l2nx.highfive.scripts.quests.Q00169_OffspringOfNightmares;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import lombok.RequiredArgsConstructor;

/**
 * Offspring of Nightmares (169)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00169_OffspringOfNightmares implements Script {
    // NPC
    private static final int VLASTY = 30145;

    // Monsters
    private static final int LESSER_DARK_HORROR = 20025;
    private static final int DARK_HORROR = 20105;

    // Items
    private static final int BONE_GAITERS = 31;
    private static final int CRACKED_SKULL = 1030;
    private static final int PERFECT_SKULL = 1031;

    // Misc
    private static final int MIN_LEVEL = 15;
    private static final int NO_LIMIT = 0;
    private static final double PERFECT_CHANCE = 0.2;
    private static final double CRACKED_CHANCE = 0.5;
    private static final int GUIDE_ERRAND = 10_000_000;

    private static final int HUNT_THE_SKULL = 1;
    private static final int BRING_THE_SKULL = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 169).items(CRACKED_SKULL, PERFECT_SKULL);

        quest.start(VLASTY)
                .requires(player -> player.getRace() == Race.DARK_ELF, "30145-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30145-01.htm")
                .offer("30145-02.htm")
                .accept("30145-03.htm");
        quest.talk(VLASTY).atStep(HUNT_THE_SKULL, BRING_THE_SKULL).run(this::lookAtTheSkulls);
        quest.link(VLASTY, "30145-07.html").atStep(BRING_THE_SKULL).run(this::reward);

        quest.kill(LESSER_DARK_HORROR, DARK_HORROR)
                .atStep(HUNT_THE_SKULL, BRING_THE_SKULL)
                .byKiller()
                .run(this::findASkull);
    }

    private void findASkull(QuestKill kill) {
        final Player player = kill.player();
        if (!items.has(player, PERFECT_SKULL)
                && items.collect(player, kill.npc(), PERFECT_SKULL, 1, 1, PERFECT_CHANCE)) {
            kill.progress().advanceQuietlyTo(BRING_THE_SKULL);
        } else {
            items.collect(player, kill.npc(), CRACKED_SKULL, 1, NO_LIMIT, CRACKED_CHANCE);
        }
    }

    private void lookAtTheSkulls(QuestTalk talk) {
        final Player player = talk.player();
        if (talk.progress().isAtStep(BRING_THE_SKULL) && items.has(player, PERFECT_SKULL)) {
            talk.open("30145-06.html");
        } else if (items.has(player, CRACKED_SKULL)) {
            talk.open("30145-05.html");
        } else {
            talk.open("30145-04.html");
        }
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, PERFECT_SKULL)) {
            click.openNothingHere();
            return;
        }

        items.give(player, BONE_GAITERS, 1);
        quests.rewardExperience(player, 17475, 818);
        items.rewardAdena(player, 17030 + (10 * items.count(player, CRACKED_SKULL)));
        click.progress().finish();
        NewbieGuide.finishErrand(player, GUIDE_ERRAND, NpcStringId.LAST_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        click.open("30145-07.html");
    }
}
