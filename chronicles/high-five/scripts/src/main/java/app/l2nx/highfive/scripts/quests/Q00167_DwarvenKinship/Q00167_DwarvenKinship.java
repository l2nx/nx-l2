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
package app.l2nx.highfive.scripts.quests.Q00167_DwarvenKinship;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Dwarven Kinship (167)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00167_DwarvenKinship implements Script {
    // NPCs
    private static final int NORMAN = 30210;
    private static final int HAPROCK = 30255;
    private static final int CARLON = 30350;

    // Items
    private static final int CARLONS_LETTER = 1076;
    private static final int NORMANS_LETTER = 1106;

    // Misc
    private static final int MIN_LEVEL = 15;

    private static final int DELIVER_TO_HAPROCK = 1;
    private static final int DELIVER_TO_NORMAN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 167).items(CARLONS_LETTER, NORMANS_LETTER);

        quest.start(CARLON)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30350-01.htm")
                .offer("30350-02.htm")
                .accept("30350-03.htm", click -> {
                    items.give(click.player(), CARLONS_LETTER, 1);
                    click.open("30350-03.htm");
                });
        quest.talk(CARLON).atStep(DELIVER_TO_HAPROCK).open("30350-04.html");

        quest.talk(HAPROCK)
                .atStep(DELIVER_TO_HAPROCK)
                .run(talk -> openWithLetter(talk, CARLONS_LETTER, "30255-01.html"));
        quest.link(HAPROCK, "30255-02.html").atStep(DELIVER_TO_HAPROCK).open();
        quest.link(HAPROCK, "30255-03.html").atStep(DELIVER_TO_HAPROCK).run(this::takeNormansLetter);
        quest.link(HAPROCK, "30255-04.html").atStep(DELIVER_TO_HAPROCK).run(this::decline);
        quest.talk(HAPROCK).atStep(DELIVER_TO_NORMAN).open("30255-05.html");

        quest.talk(NORMAN).atStep(DELIVER_TO_NORMAN).run(talk -> openWithLetter(talk, NORMANS_LETTER, "30210-01.html"));
        quest.link(NORMAN, "30210-02.html").atStep(DELIVER_TO_NORMAN).run(this::reward);
    }

    private void openWithLetter(QuestTalk talk, int letter, String page) {
        if (items.has(talk.player(), letter)) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private void takeNormansLetter(QuestClick click) {
        if (items.has(click.player(), CARLONS_LETTER)) {
            items.takeAll(click.player(), CARLONS_LETTER);
            items.give(click.player(), NORMANS_LETTER, 1);
            items.rewardAdena(click.player(), 2000);
            click.progress().advanceQuietlyTo(DELIVER_TO_NORMAN);
            click.open("30255-03.html");
        }
    }

    private void decline(QuestClick click) {
        if (items.has(click.player(), CARLONS_LETTER)) {
            items.rewardAdena(click.player(), 15000);
            click.progress().finish();
            click.open("30255-04.html");
        }
    }

    private void reward(QuestClick click) {
        if (items.has(click.player(), NORMANS_LETTER)) {
            items.rewardAdena(click.player(), 20000);
            click.progress().finish();
            click.open("30210-02.html");
        }
    }
}
