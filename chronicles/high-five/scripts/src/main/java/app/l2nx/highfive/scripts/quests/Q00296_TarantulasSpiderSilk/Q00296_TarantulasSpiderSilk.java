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
package app.l2nx.highfive.scripts.quests.Q00296_TarantulasSpiderSilk;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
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
 * Tarantula's Spider Silk (296)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00296_TarantulasSpiderSilk implements Script {
    // NPCs
    private static final int TRADER_MION = 30519;
    private static final int DEFENDER_NATHAN = 30548;

    // Monsters
    private static final int[] MONSTERS = {
        20394, 20403, 20508,
    };

    // Items
    private static final int TARANTULA_SPIDER_SILK = 1493;
    private static final int TARANTULA_SPINNERETTE = 1494;

    // Misc
    private static final int MIN_LEVEL = 15;
    private static final int NO_LIMIT = 0;
    private static final int GUIDE_ERRAND = 10_000_000;

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 296).items(TARANTULA_SPIDER_SILK, TARANTULA_SPINNERETTE);

        quest.start(TRADER_MION)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30519-01.htm")
                .offer("30519-02.htm")
                .accept("30519-03.htm");
        quest.talk(TRADER_MION).atStep(HUNT).run(this::payForTheSilk);
        quest.link(TRADER_MION, "30519-06.html").atStep(HUNT).run(click -> {
            click.progress().finishRepeatable();
            click.open("30519-06.html");
        });
        quest.link(TRADER_MION, "30519-07.html").atStep(HUNT).open();
        quest.talk(DEFENDER_NATHAN).atStep(HUNT).open("30548-01.html");
        quest.link(DEFENDER_NATHAN, "30548-03.html").atStep(HUNT).run(this::spin);

        quest.kill(MONSTERS).atStep(HUNT).byKiller().run(this::search);
    }

    private void search(QuestKill kill) {
        final int roll = ClockBridge.random().nextInt(100);
        if (roll >= 95) {
            items.collect(kill.player(), kill.npc(), TARANTULA_SPINNERETTE, 1, NO_LIMIT);
        } else if (roll >= 45) {
            items.collect(kill.player(), kill.npc(), TARANTULA_SPIDER_SILK, 1, NO_LIMIT);
        }
    }

    private void spin(QuestClick click) {
        final Player player = click.player();
        final long spinnerettes = items.count(player, TARANTULA_SPINNERETTE);
        if (spinnerettes == 0) {
            click.open("30548-02.html");
            return;
        }

        items.takeAll(player, TARANTULA_SPINNERETTE);
        items.give(player, TARANTULA_SPIDER_SILK, (15 + ClockBridge.random().nextInt(9)) * spinnerettes);
        click.open("30548-03.html");
    }

    private void payForTheSilk(QuestTalk talk) {
        final Player player = talk.player();
        final long silk = items.count(player, TARANTULA_SPIDER_SILK);
        if (silk == 0) {
            talk.open("30519-04.html");
            return;
        }

        items.takeAll(player, TARANTULA_SPIDER_SILK);
        items.rewardAdena(player, (silk * 30) + (silk >= 10 ? 2000 : 0));
        NewbieGuide.finishErrand(player, GUIDE_ERRAND, NpcStringId.LAST_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        talk.open("30519-05.html");
    }
}
