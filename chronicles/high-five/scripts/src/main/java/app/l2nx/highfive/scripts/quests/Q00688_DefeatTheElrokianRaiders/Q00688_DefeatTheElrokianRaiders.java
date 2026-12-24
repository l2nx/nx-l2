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
package app.l2nx.highfive.scripts.quests.Q00688_DefeatTheElrokianRaiders;

import app.l2nx.highfive.clock.ClockBridge;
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
 * Defeat the Elrokian Raiders! (688)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00688_DefeatTheElrokianRaiders implements Script {
    // NPCs
    private static final int ELROKI = 22214;
    private static final int DINN = 32105;

    // Item
    private static final int DINOSAUR_FANG_NECKLACE = 8785;

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final double DROP_CHANCE = 0.448;
    private static final int NO_LIMIT = 0;
    private static final int ADENA_PER_NECKLACE = 3000;
    private static final int DONATED_NECKLACES = 100;
    private static final int BIG_PRIZE = 450_000;
    private static final int SMALL_PRIZE = 150_000;

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 688).items(DINOSAUR_FANG_NECKLACE);

        quest.start(DINN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32105-04.html")
                .offer("32105-01.htm")
                .pages("32105-02.htm")
                .accept("32105-03.html");
        quest.talk(DINN).atStep(HUNT).run(this::greet);
        quest.link(DINN, "32105-10.html").atStep(HUNT).open();
        quest.link(DINN, "32105-06.html").atStep(HUNT).run(this::sell);
        quest.link(DINN, "donation").atStep(HUNT).run(this::gamble);
        quest.link(DINN, "32105-11.html").atStep(HUNT).run(this::quit);

        quest.kill(ELROKI).atStep(HUNT).byRandomMember().run(this::collect);
    }

    private void greet(QuestTalk talk) {
        talk.open(items.has(talk.player(), DINOSAUR_FANG_NECKLACE) ? "32105-05.html" : "32105-12.html");
    }

    private void collect(QuestKill kill) {
        items.collect(kill.player(), kill.npc(), DINOSAUR_FANG_NECKLACE, 1, NO_LIMIT, DROP_CHANCE);
    }

    private void sell(QuestClick click) {
        final long necklaces = items.count(click.player(), DINOSAUR_FANG_NECKLACE);
        if (necklaces > 0) {
            items.rewardAdena(click.player(), ADENA_PER_NECKLACE * necklaces);
            items.takeAll(click.player(), DINOSAUR_FANG_NECKLACE);
            click.open("32105-06.html");
        }
    }

    private void gamble(QuestClick click) {
        if (items.count(click.player(), DINOSAUR_FANG_NECKLACE) < DONATED_NECKLACES) {
            click.open("32105-07.html");
            return;
        }

        final boolean big = ClockBridge.random().nextInt(1000) < 500;
        items.rewardAdena(click.player(), big ? BIG_PRIZE : SMALL_PRIZE);
        items.take(click.player(), DINOSAUR_FANG_NECKLACE, DONATED_NECKLACES);
        click.open(big ? "32105-08.html" : "32105-09.html");
    }

    private void quit(QuestClick click) {
        final long necklaces = items.count(click.player(), DINOSAUR_FANG_NECKLACE);
        if (necklaces > 0) {
            items.rewardAdena(click.player(), ADENA_PER_NECKLACE * necklaces);
        }
        click.progress().finishRepeatable();
        click.open("32105-11.html");
    }
}
