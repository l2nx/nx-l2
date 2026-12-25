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
package app.l2nx.highfive.scripts.quests.Q00133_ThatsBloodyHot;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00131_BirdInACage.Q00131_BirdInACage;
import lombok.RequiredArgsConstructor;

/**
 * That's Bloody Hot! (133)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00133_ThatsBloodyHot implements Script {
    // NPCs
    private static final int KANIS = 32264;
    private static final int GALATE = 32292;

    // Item
    private static final int REFINED_CRYSTAL_SAMPLE = 9785;

    // Steps
    private static final int FIND_THE_WAY = 1;
    private static final int DELIVER_THE_SAMPLE = 2;

    private static final QuestCounter HEARD_OF_GALATE = QuestCounter.named("heardOfGalate");
    private static final QuestCounter SAMPLE_HANDED_OVER = QuestCounter.named("sampleHandedOver");

    // Misc
    private static final int MIN_LEVEL = 78;
    private static final int ADENA = 254_247;
    private static final int EXP = 331_457;
    /** For the player who opens the island for the whole server. */
    private static final int EXP_OF_THE_FIRST = 325_881;

    private static final int SP = 32_524;

    private final Quests quests;
    private final Items items;
    private final Hellbound hellbound;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 133).items(REFINED_CRYSTAL_SAMPLE);

        quest.start(KANIS)
                .requires(player -> quests.of(player, Q00131_BirdInACage.class).isCompleted(), "32264-03.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32264-02.html")
                .offer("32264-01.htm")
                .accept("32264-04.html");
        quest.talk(KANIS).atAnyStep().run(this::talkToKanis);
        quest.link(KANIS, "32264-06.html", "32264-07.html", "32264-10.html", "32264-11.html")
                .atStep(FIND_THE_WAY)
                .open();
        quest.link(KANIS, "32264-08.html").atStep(FIND_THE_WAY).run(click -> {
            click.progress().set(HEARD_OF_GALATE, 1);
            click.open("32264-08.html");
        });
        quest.link(KANIS, "32264-12.html").atStep(FIND_THE_WAY).run(click -> {
            click.progress().advanceTo(DELIVER_THE_SAMPLE);
            items.give(click.player(), REFINED_CRYSTAL_SAMPLE, 1);
            click.open("32264-12.html");
        });

        quest.talk(GALATE).atAnyStep().run(this::talkToGalate);
        quest.link(GALATE, "32292-03.html").atAnyStep().run(click -> {
            if (owesTheSample(click.progress())) {
                click.open("32292-03.html");
            } else {
                click.openNothingHere();
            }
        });
        quest.link(GALATE, "32292-05.html").atAnyStep().run(this::handOver);
        quest.link(GALATE, "32292-06.html").atAnyStep().run(this::openTheWay);
    }

    private static boolean owesTheSample(QuestProgress progress) {
        return !progress.isAtStep(FIND_THE_WAY) && (progress.get(SAMPLE_HANDED_OVER) == 0);
    }

    private void talkToKanis(QuestTalk talk) {
        final QuestProgress progress = talk.progress();
        if (progress.isAtStep(FIND_THE_WAY)) {
            talk.open(progress.get(HEARD_OF_GALATE) == 0 ? "32264-05.html" : "32264-09.html");
            return;
        }

        if (owesTheSample(progress) && !items.owns(talk.player(), REFINED_CRYSTAL_SAMPLE)) {
            items.give(talk.player(), REFINED_CRYSTAL_SAMPLE, 1);
        }
        talk.open("32264-13.html");
    }

    private void talkToGalate(QuestTalk talk) {
        if (talk.progress().isAtStep(FIND_THE_WAY)) {
            talk.open("32292-01.html");
        } else {
            talk.open(talk.progress().get(SAMPLE_HANDED_OVER) == 0 ? "32292-02.html" : "32292-04.html");
        }
    }

    private void handOver(QuestClick click) {
        if (owesTheSample(click.progress()) && items.take(click.player(), REFINED_CRYSTAL_SAMPLE, 1)) {
            click.progress().set(SAMPLE_HANDED_OVER, 1);
            quests.playMilestone(click.player());
            click.open("32292-05.html");
        } else {
            click.openNothingHere();
        }
    }

    private void openTheWay(QuestClick click) {
        if (click.progress().get(SAMPLE_HANDED_OVER) == 0) {
            click.openNothingHere();
            return;
        }

        final Player player = click.player();
        final boolean first = hellbound.isLocked();
        click.progress().finish();
        if (first) {
            hellbound.setLevel(1);
        }
        items.rewardAdena(player, ADENA);
        quests.rewardExperience(player, first ? EXP_OF_THE_FIRST : EXP, SP);
        click.open(first ? "32292-07.html" : "32292-06.html");
    }
}
