/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.quests.Q00197_SevenSignsTheSacredBookOfSeal;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00196_SevenSignsSealOfTheEmperor.Q00196_SevenSignsSealOfTheEmperor;
import app.l2nx.highfive.scripts.quests.evilthoughts.EvilThoughts;
import app.l2nx.highfive.scripts.quests.evilthoughts.EvilThoughtsFight;
import lombok.RequiredArgsConstructor;

/**
 * Seven Signs, The Sacred Book of Seal (197)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00197_SevenSignsTheSacredBookOfSeal implements Script {
    // NPCs
    private static final int ORVEN = 30857;
    private static final int WOOD = 32593;
    private static final int LEOPARD = 32594;
    private static final int LAWRENCE = 32595;
    private static final int SOPHIA = 32596;

    // Items
    private static final int MYSTERIOUS_HAND_WRITTEN_TEXT = 13829;
    private static final int SCULPTURE_OF_DOUBT = 14354;

    // Misc
    private static final int MIN_LEVEL = 79;

    private static final int ASK_ORVEN = 1;
    private static final int ASK_LEOPARD = 2;
    private static final int ASK_LAWRENCE = 3;
    private static final int HEAR_THE_ANSWER = 4;
    private static final int GET_THE_TEXT = 5;
    private static final int BRING_THE_TEXT = 6;

    private static final EvilThoughts EVIL_THOUGHTS = EvilThoughts.builder()
            .npcId(27396)
            .place(new Location(152520, -57502, -3408))
            .step(ASK_LAWRENCE)
            .sculpture(SCULPTURE_OF_DOUBT)
            .build();

    private final Quests quests;
    private final Items items;
    private final EvilThoughtsFight fight;

    /** Nobody comes past Lawrence without having got the sculpture: who has destroyed it since is not held up for it. */
    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 197).items(MYSTERIOUS_HAND_WRITTEN_TEXT, SCULPTURE_OF_DOUBT);

        quest.start(WOOD)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL)
                                && quests.of(player, Q00196_SevenSignsSealOfTheEmperor.class)
                                        .isCompleted(),
                        "32593-05.html")
                .offer("32593-01.htm")
                .pages("32593-02.htm", "32593-03.htm")
                .accept("32593-04.html");
        quest.talk(WOOD)
                .atStep(ASK_ORVEN, ASK_LEOPARD, ASK_LAWRENCE, HEAR_THE_ANSWER, GET_THE_TEXT)
                .open("32593-06.html");
        quest.talk(WOOD).atStep(BRING_THE_TEXT).run(this::askForTheText);
        quest.link(WOOD, "32593-08.html").atStep(BRING_THE_TEXT).open();
        quest.link(WOOD, "32593-09.html").atStep(BRING_THE_TEXT).run(this::reward);

        quest.talk(ORVEN).atStep(ASK_ORVEN).open("30857-01.html");
        quest.link(ORVEN, "30857-02.html", "30857-03.html").atStep(ASK_ORVEN).open();
        quest.link(ORVEN, "30857-04.html").atStep(ASK_ORVEN).run(click -> {
            click.progress().advanceTo(ASK_LEOPARD);
            click.open("30857-04.html");
        });
        quest.talk(ORVEN)
                .atStep(ASK_LEOPARD, ASK_LAWRENCE, HEAR_THE_ANSWER, GET_THE_TEXT, BRING_THE_TEXT)
                .open("30857-05.html");

        quest.talk(LEOPARD).atStep(ASK_LEOPARD).open("32594-01.html");
        quest.link(LEOPARD, "32594-02.html").atStep(ASK_LEOPARD).open();
        quest.link(LEOPARD, "32594-03.html").atStep(ASK_LEOPARD).run(click -> {
            click.progress().advanceTo(ASK_LAWRENCE);
            click.open("32594-03.html");
        });
        quest.talk(LEOPARD)
                .atStep(ASK_LAWRENCE, HEAR_THE_ANSWER, GET_THE_TEXT, BRING_THE_TEXT)
                .open("32594-04.html");

        registerLawrence(quest);

        quest.talk(SOPHIA).atStep(GET_THE_TEXT).open("32596-01.html");
        quest.link(SOPHIA, "32596-02.html", "32596-03.html")
                .atStep(GET_THE_TEXT)
                .open();
        quest.link(SOPHIA, "32596-04.html").atStep(GET_THE_TEXT).run(click -> {
            items.give(click.player(), MYSTERIOUS_HAND_WRITTEN_TEXT, 1);
            click.progress().advanceTo(BRING_THE_TEXT);
            click.open("32596-04.html");
        });
        quest.talk(SOPHIA).atStep(BRING_THE_TEXT).open("32596-05.html");
        quest.giveAgain(items, SOPHIA, MYSTERIOUS_HAND_WRITTEN_TEXT, BRING_THE_TEXT);
    }

    private void registerLawrence(QuestRegistration quest) {
        quest.talk(LAWRENCE)
                .atStep(ASK_LAWRENCE)
                .run(talk -> talk.open(fight.isOnAt(talk.npc()) ? "32595-05.html" : "32595-01.html"));
        quest.link(LAWRENCE, "32595-02.html", "32595-03.html")
                .atStep(ASK_LAWRENCE)
                .open();
        quest.link(LAWRENCE, "32595-04.html").atStep(ASK_LAWRENCE).run(this::nameTheBook);
        fight.whenWon(quest, EVIL_THOUGHTS, this::leaveTheSculpture);

        quest.talk(LAWRENCE).atStep(HEAR_THE_ANSWER).open("32595-06.html");
        quest.link(LAWRENCE, "32595-07.html", "32595-08.html")
                .atStep(HEAR_THE_ANSWER)
                .open();
        quest.link(LAWRENCE, "32595-09.html").atStep(HEAR_THE_ANSWER).run(click -> {
            click.progress().advanceTo(GET_THE_TEXT);
            click.open("32595-09.html");
        });
        quest.talk(LAWRENCE).atStep(GET_THE_TEXT, BRING_THE_TEXT).open("32595-10.html");
    }

    private void nameTheBook(QuestClick click) {
        if (fight.isOnAt(click.npc())) {
            click.open("32595-05.html");
        } else {
            fight.begin(click, EVIL_THOUGHTS);
            click.open("32595-04.html");
        }
    }

    private void leaveTheSculpture(QuestKill kill) {
        kill.player().tell(QuestSound.ITEMSOUND_QUEST_FINISH.getEvent());
        kill.progress().advanceQuietlyTo(HEAR_THE_ANSWER);
        fight.sayGoodbye(kill);
    }

    private void askForTheText(QuestTalk talk) {
        if (items.has(talk.player(), MYSTERIOUS_HAND_WRITTEN_TEXT)) {
            talk.open("32593-07.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void reward(QuestClick click) {
        if (!items.has(click.player(), MYSTERIOUS_HAND_WRITTEN_TEXT)) {
            return;
        }
        if (click.player().getLevel() < MIN_LEVEL) {
            click.open("level_check.html");
            return;
        }

        quests.rewardExperience(click.player(), 52_518_015, 5_817_677);
        click.progress().finish();
        click.open("32593-09.html");
    }
}
