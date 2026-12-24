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
package app.l2nx.highfive.scripts.quests.Q00193_SevenSignsDyingMessage;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.holders.player.Movie;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00192_SevenSignsSeriesOfDoubt.Q00192_SevenSignsSeriesOfDoubt;
import app.l2nx.highfive.scripts.quests.evilthoughts.EvilThoughts;
import app.l2nx.highfive.scripts.quests.evilthoughts.EvilThoughtsFight;
import lombok.RequiredArgsConstructor;

/**
 * Seven Signs, Dying Message (193)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00193_SevenSignsDyingMessage implements Script {
    // NPCs
    private static final int HOLLINT = 30191;
    private static final int SIR_GUSTAV_ATHEBALDT = 30760;
    private static final int CAIN = 32569;
    private static final int ERIC = 32570;

    // Items
    private static final int JACOBS_NECKLACE = 13814;
    private static final int DEADMANS_HERB = 13816;
    private static final int SCULPTURE_OF_DOUBT = 14353;

    // Misc
    private static final int MIN_LEVEL = 79;

    private static final int MEET_CAIN = 1;
    private static final int GET_THE_HERB = 2;
    private static final int BRING_THE_HERB = 3;
    private static final int DEFEND_THE_SERVICE = 4;
    private static final int TALK_ABOUT_THE_ATTACK = 5;
    private static final int MEET_ATHEBALDT = 6;

    private static final EvilThoughts EVIL_THOUGHTS = EvilThoughts.builder()
            .npcId(27343)
            .place(new Location(82425, 47232, -3216))
            .step(DEFEND_THE_SERVICE)
            .sculpture(SCULPTURE_OF_DOUBT)
            .helperHeals(true)
            .build();

    private final Quests quests;
    private final Items items;
    private final Scenes scenes;
    private final EvilThoughtsFight fight;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 193).items(JACOBS_NECKLACE, DEADMANS_HERB, SCULPTURE_OF_DOUBT);

        quest.start(HOLLINT)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL)
                                && quests.of(player, Q00192_SevenSignsSeriesOfDoubt.class)
                                        .isCompleted(),
                        "30191-03.html")
                .offer("30191-01.htm")
                .accept("30191-02.html", click -> {
                    items.give(click.player(), JACOBS_NECKLACE, 1);
                    click.open("30191-02.html");
                });
        quest.talk(HOLLINT).atStep(MEET_CAIN).run(talk -> openFor(talk, JACOBS_NECKLACE, "30191-04.html"));
        quest.giveAgain(items, HOLLINT, JACOBS_NECKLACE, MEET_CAIN);

        registerCain(quest);

        quest.talk(ERIC).atStep(GET_THE_HERB).open("32570-01.html");
        quest.link(ERIC, "32570-02.html").atStep(GET_THE_HERB).run(click -> {
            items.give(click.player(), DEADMANS_HERB, 1);
            click.progress().advanceTo(BRING_THE_HERB);
            click.open("32570-02.html");
        });
        quest.talk(ERIC).atStep(BRING_THE_HERB).open("32570-03.html");
        quest.giveAgain(items, ERIC, DEADMANS_HERB, BRING_THE_HERB);

        quest.talk(SIR_GUSTAV_ATHEBALDT).atStep(MEET_ATHEBALDT).open("30760-01.html");
        quest.link(SIR_GUSTAV_ATHEBALDT, "reward").atStep(MEET_ATHEBALDT).run(this::reward);
    }

    private void registerCain(QuestRegistration quest) {
        quest.talk(CAIN).atStep(MEET_CAIN).run(talk -> openFor(talk, JACOBS_NECKLACE, "32569-01.html"));
        quest.link(CAIN, "32569-02.html", "32569-03.html", "32569-04.html")
                .atStep(MEET_CAIN)
                .open();
        quest.link(CAIN, "32569-05.html").atStep(MEET_CAIN).run(this::handOverTheNecklace);
        quest.talk(CAIN).atStep(GET_THE_HERB).open("32569-06.html");
        quest.talk(CAIN).atStep(BRING_THE_HERB).run(talk -> openFor(talk, DEADMANS_HERB, "32569-07.html"));
        quest.link(CAIN, "showmovie").atStep(BRING_THE_HERB).run(this::beginTheService);

        quest.talk(CAIN)
                .atStep(DEFEND_THE_SERVICE)
                .run(talk -> talk.open(fight.isOnAt(talk.npc()) ? "32569-13.html" : "32569-08.html"));
        quest.link(CAIN, "fight").atStep(DEFEND_THE_SERVICE).run(this::lookAround);
        fight.whenWon(quest, EVIL_THOUGHTS, this::leaveTheSculpture);

        // Nobody comes here without having got the sculpture: who has destroyed it since is not held up for it.
        quest.talk(CAIN).atStep(TALK_ABOUT_THE_ATTACK).open("32569-09.html");
        quest.link(CAIN, "32569-10.html", "32569-11.html")
                .atStep(TALK_ABOUT_THE_ATTACK)
                .open();
        quest.link(CAIN, "32569-12.html").atStep(TALK_ABOUT_THE_ATTACK).run(click -> {
            items.takeAll(click.player(), SCULPTURE_OF_DOUBT);
            click.progress().advanceTo(MEET_ATHEBALDT);
            click.open("32569-12.html");
        });
    }

    private void openFor(QuestTalk talk, int item, String page) {
        if (items.has(talk.player(), item)) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private void handOverTheNecklace(QuestClick click) {
        if (items.has(click.player(), JACOBS_NECKLACE)) {
            items.takeAll(click.player(), JACOBS_NECKLACE);
            click.progress().advanceTo(GET_THE_HERB);
            click.open("32569-05.html");
        }
    }

    private void beginTheService(QuestClick click) {
        if (items.has(click.player(), DEADMANS_HERB)) {
            items.takeAll(click.player(), DEADMANS_HERB);
            click.progress().advanceTo(DEFEND_THE_SERVICE);
            scenes.movie(click.player(), Movie.SSQ_DYING_MASSAGE);
        }
    }

    private void lookAround(QuestClick click) {
        if (fight.isOnAt(click.npc())) {
            click.open("32569-13.html");
        } else {
            fight.begin(click, EVIL_THOUGHTS);
            click.open("32569-14.html");
        }
    }

    private void leaveTheSculpture(QuestKill kill) {
        kill.player().tell(QuestSound.ITEMSOUND_QUEST_FINISH.getEvent());
        kill.progress().advanceQuietlyTo(TALK_ABOUT_THE_ATTACK);
        fight.sayGoodbye(kill);
    }

    private void reward(QuestClick click) {
        if (click.player().getLevel() < MIN_LEVEL) {
            click.open("level_check.html");
            return;
        }

        quests.rewardExperience(click.player(), 52_518_015, 5_817_677);
        click.progress().finish();
        click.open("30760-02.html");
    }
}
