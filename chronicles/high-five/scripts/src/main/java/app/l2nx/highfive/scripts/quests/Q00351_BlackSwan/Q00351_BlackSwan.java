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
package app.l2nx.highfive.scripts.quests.Q00351_BlackSwan;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00711_PathToBecomingALordInnadril.Q00711_PathToBecomingALordInnadril;
import lombok.RequiredArgsConstructor;

/**
 * Black Swan (351)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00351_BlackSwan implements Script {
    // NPCs
    private static final int ROMAN = 30897;
    private static final int GOSTA = 30916;
    private static final int IASON_HEINE = 30969;

    // Items
    private static final int ORDER_OF_GOSTA = 4296;
    private static final int LIZARD_FANG = 4297;
    private static final int BARREL_OF_LEAGUE = 4298;
    private static final int BILL_OF_IASON_HEINE = 4407;

    // Monsters
    private static final int[] TASABA_LIZARDMEN = {20784, 21639};
    private static final int[] TASABA_LIZARDMAN_SHAMANS = {20785, 21640};

    // Misc
    private static final int MIN_LEVEL = 32;
    private static final int NO_LIMIT = 0;
    private static final int FANG_PRICE = 20;
    private static final int BIG_LOT = 10;
    private static final int BONUS = 3880;
    private static final double CHANCE_OF_A_BARREL_WITH_FANGS = 0.05;

    private static final int BILLS_RECEIVED = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 351).items(ORDER_OF_GOSTA, LIZARD_FANG, BARREL_OF_LEAGUE);

        quest.start(GOSTA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30916-04.html")
                .offer("30916-01.htm")
                .pages("30916-02.htm")
                .accept("30916-03.htm", click -> {
                    items.give(click.player(), ORDER_OF_GOSTA, 1);
                    click.open("30916-03.htm");
                });
        quest.talk(GOSTA).atAnyStep().open("30916-05.html");

        quest.talk(IASON_HEINE).atAnyStep().open("30969-01.html");
        quest.link(IASON_HEINE, "30969-02.html").atAnyStep().run(this::sellFangs);
        quest.link(IASON_HEINE, "30969-03.html").atAnyStep().open();
        quest.link(IASON_HEINE, "30969-05.html").atAnyStep().run(this::returnBarrels);
        quest.link(IASON_HEINE, "30969-07.html")
                .atAnyStep()
                .run(click -> click.open(hasTrophies(click.player()) ? "30969-08.html" : "30969-07.html"));
        quest.link(IASON_HEINE, "30969-09.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("30969-09.html");
        });

        quest.talk(ROMAN)
                .atAnyStep()
                .run(talk ->
                        talk.open(items.has(talk.player(), BILL_OF_IASON_HEINE) ? "30897-01.html" : "30897-02.html"));

        quest.kill(TASABA_LIZARDMEN).atAnyStep().byRandomMember().run(kill -> collect(kill, 0.04));
        quest.kill(TASABA_LIZARDMAN_SHAMANS).atAnyStep().byRandomMember().run(kill -> collect(kill, 0.03));
    }

    private void collect(QuestKill kill, double chanceOfABarrelAlone) {
        final int roll = ClockBridge.random().nextInt(20);
        if (roll < 15) {
            items.collect(kill.player(), kill.npc(), LIZARD_FANG, roll < 10 ? 1 : 2, NO_LIMIT);
            // The fangs have made the sound already.
            items.collect(
                    kill.player(), kill.npc(), BARREL_OF_LEAGUE, 1, 1, NO_LIMIT, CHANCE_OF_A_BARREL_WITH_FANGS, false);
        } else {
            items.collect(kill.player(), kill.npc(), BARREL_OF_LEAGUE, 1, NO_LIMIT, chanceOfABarrelAlone);
        }
    }

    private void sellFangs(QuestClick click) {
        final long fangs = items.count(click.player(), LIZARD_FANG);
        if (fangs == 0) {
            click.open("30969-02.html");
            return;
        }

        items.rewardAdena(click.player(), (fangs * FANG_PRICE) + (fangs >= BIG_LOT ? BONUS : 0));
        items.takeAll(click.player(), LIZARD_FANG);
        click.open("30969-04.html");
    }

    private void returnBarrels(QuestClick click) {
        final long barrels = items.count(click.player(), BARREL_OF_LEAGUE);
        if (barrels == 0) {
            click.open("30969-05.html");
            return;
        }

        items.give(click.player(), BILL_OF_IASON_HEINE, barrels);
        items.rewardAdena(click.player(), BONUS);
        items.takeAll(click.player(), BARREL_OF_LEAGUE);
        click.progress().advanceQuietlyTo(BILLS_RECEIVED);
        Q00711_PathToBecomingALordInnadril.countFollower(quests, click.player());
        click.open("30969-06.html");
    }

    private boolean hasTrophies(Player player) {
        return items.has(player, LIZARD_FANG) || items.has(player, BARREL_OF_LEAGUE);
    }
}
