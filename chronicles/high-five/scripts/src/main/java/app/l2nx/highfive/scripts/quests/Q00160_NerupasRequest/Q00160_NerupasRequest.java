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
package app.l2nx.highfive.scripts.quests.Q00160_NerupasRequest;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Nerupa's Request (160)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00160_NerupasRequest implements Script {
    // NPCs
    private static final int NERUPA = 30370;
    private static final int UNOREN = 30147;
    private static final int CREAMEES = 30149;
    private static final int JULIA = 30152;

    // Items
    private static final int SILVERY_SPIDERSILK = 1026;
    private static final int UNOS_RECEIPT = 1027;
    private static final int CELS_TICKET = 1028;
    private static final int NIGHTSHADE_LEAF = 1029;

    // Reward
    private static final int LESSER_HEALING_POTION = 1060;

    // Misc
    private static final int MIN_LEVEL = 3;

    private static final int DELIVER_THE_SILK = 1;
    private static final int GET_THE_LEAF = 2;
    private static final int GO_TO_THE_WAREHOUSE = 3;
    private static final int BRING_THE_LEAF = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 160).items(SILVERY_SPIDERSILK, UNOS_RECEIPT, CELS_TICKET, NIGHTSHADE_LEAF);

        quest.start(NERUPA)
                .requires(player -> player.getRace() == Race.ELF, "30370-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30370-02.htm")
                .offer("30370-03.htm")
                .accept("30370-04.htm", click -> {
                    if (!items.has(click.player(), SILVERY_SPIDERSILK)) {
                        items.give(click.player(), SILVERY_SPIDERSILK, 1);
                    }
                    click.open("30370-04.htm");
                });
        quest.talk(NERUPA)
                .atStep(DELIVER_THE_SILK, GET_THE_LEAF, GO_TO_THE_WAREHOUSE)
                .open("30370-05.html");
        quest.talk(NERUPA).atStep(BRING_THE_LEAF).run(this::reward);

        quest.talk(UNOREN)
                .atStep(DELIVER_THE_SILK)
                .run(talk -> exchange(talk, SILVERY_SPIDERSILK, UNOS_RECEIPT, GET_THE_LEAF, "30147-01.html"));
        quest.talk(UNOREN).atStep(GET_THE_LEAF).open("30147-02.html");
        quest.talk(UNOREN).atStep(BRING_THE_LEAF).open("30147-03.html");

        quest.talk(CREAMEES)
                .atStep(GET_THE_LEAF)
                .run(talk -> exchange(talk, UNOS_RECEIPT, CELS_TICKET, GO_TO_THE_WAREHOUSE, "30149-01.html"));
        quest.talk(CREAMEES).atStep(GO_TO_THE_WAREHOUSE).open("30149-02.html");
        quest.talk(CREAMEES).atStep(BRING_THE_LEAF).open("30149-03.html");

        quest.talk(JULIA)
                .atStep(GO_TO_THE_WAREHOUSE)
                .run(talk -> exchange(talk, CELS_TICKET, NIGHTSHADE_LEAF, BRING_THE_LEAF, "30152-01.html"));
        quest.talk(JULIA).atStep(BRING_THE_LEAF).open("30152-02.html");
    }

    private void exchange(QuestTalk talk, int handedOver, int received, int nextStep, String page) {
        if (!items.has(talk.player(), handedOver)) {
            talk.openNothingHere();
            return;
        }

        items.takeAll(talk.player(), handedOver);
        if (!items.has(talk.player(), received)) {
            items.give(talk.player(), received, 1);
        }
        talk.progress().advanceTo(nextStep);
        talk.open(page);
    }

    private void reward(QuestTalk talk) {
        if (!items.has(talk.player(), NIGHTSHADE_LEAF)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), LESSER_HEALING_POTION, 5);
        quests.rewardExperience(talk.player(), 1000, 0);
        talk.progress().finish();
        talk.open("30370-06.html");
    }
}
