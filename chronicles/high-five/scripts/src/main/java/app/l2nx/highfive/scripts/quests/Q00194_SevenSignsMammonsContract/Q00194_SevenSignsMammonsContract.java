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
package app.l2nx.highfive.scripts.quests.Q00194_SevenSignsMammonsContract;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00193_SevenSignsDyingMessage.Q00193_SevenSignsDyingMessage;
import app.l2nx.highfive.world.casting.Casting;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Seven Signs, Mammon's Contract (194)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00194_SevenSignsMammonsContract implements Script {
    // NPCs
    private static final int SIR_GUSTAV_ATHEBALDT = 30760;
    private static final int CLAUDIA_ATHEBALDT = 31001;
    private static final int COLIN = 32571;
    private static final int FROG = 32572;
    private static final int TESS = 32573;
    private static final int KUTA = 32574;

    // Items
    private static final int ATHEBALDTS_INTRODUCTION = 13818;
    private static final int NATIVES_GLOVE = 13819;
    private static final int FROG_KINGS_BEAD = 13820;
    private static final int GRANDA_TESS_CANDY_POUCH = 13821;

    // Misc
    private static final int MIN_LEVEL = 79;

    private static final int LISTEN_TO_ATHEBALDT = 1;
    private static final int HEAR_THE_REST = 2;
    private static final int MEET_COLIN = 3;
    private static final int BE_A_FROG = 4;
    private static final int BRING_THE_BEAD = 5;
    private static final int PREPARE_TO_BE_A_CHILD = 6;
    private static final int BE_A_CHILD = 7;
    private static final int BRING_THE_CANDY = 8;
    private static final int PREPARE_TO_BE_A_NATIVE = 9;
    private static final int BE_A_NATIVE = 10;
    private static final int BRING_THE_GLOVES = 11;
    private static final int MEET_CLAUDIA = 12;

    private static final Training AS_A_FROG = Training.builder()
            .transformation(new SkillHolder(6201, 1))
            .shape(111)
            .step(BE_A_FROG)
            .shapeLostPage("32571-06.html")
            .shapeRenewedPage("32571-07.html")
            .stillInShapePage("32571-08.html")
            .shapeRemovedPage("32571-09.html")
            .mark(FROG)
            .strangerPage("32572-06.html")
            .trophyPage("32572-05.html")
            .hurryPage("32572-07.html")
            .trophy(FROG_KINGS_BEAD)
            .stepWithTrophy(BRING_THE_BEAD)
            .backPage("32571-10.html")
            .passedPage("32571-11.html")
            .stepAfterwards(PREPARE_TO_BE_A_CHILD)
            .build();
    private static final Training AS_A_CHILD = Training.builder()
            .transformation(new SkillHolder(6202, 1))
            .shape(112)
            .step(BE_A_CHILD)
            .shapeLostPage("32571-14.html")
            .shapeRenewedPage("32571-15.html")
            .stillInShapePage("32571-16.html")
            .shapeRemovedPage("32571-17.html")
            .mark(TESS)
            .strangerPage("32573-05.html")
            .trophyPage("32573-04.html")
            .hurryPage("32573-06.html")
            .trophy(GRANDA_TESS_CANDY_POUCH)
            .stepWithTrophy(BRING_THE_CANDY)
            .backPage("32571-18.html")
            .passedPage("32571-19.html")
            .stepAfterwards(PREPARE_TO_BE_A_NATIVE)
            .build();
    private static final Training AS_A_NATIVE = Training.builder()
            .transformation(new SkillHolder(6203, 1))
            .shape(124)
            .step(BE_A_NATIVE)
            .shapeLostPage("32571-22.html")
            .shapeRenewedPage("32571-23.html")
            .stillInShapePage("32571-24.html")
            .shapeRemovedPage("32571-25.html")
            .mark(KUTA)
            .strangerPage("32574-06.html")
            .trophyPage("32574-05.html")
            .hurryPage("32574-07.html")
            .trophy(NATIVES_GLOVE)
            .stepWithTrophy(BRING_THE_GLOVES)
            .backPage("32571-26.html")
            .passedPage("32571-27.html")
            .stepAfterwards(MEET_CLAUDIA)
            .build();

    private final Quests quests;
    private final Items items;
    private final Casting casting;
    private final Scenes scenes;

    /**
     * Colin transforms the player, who has to talk a trophy out of the mark while the shape lasts, and to bring it back in any shape.
     *
     * @param strangerPage of the mark for who is not in the shape
     */
    @Builder(toBuilder = true)
    private record Training(
            SkillHolder transformation,
            int shape,
            int step,
            String shapeLostPage,
            String shapeRenewedPage,
            String stillInShapePage,
            String shapeRemovedPage,
            int mark,
            String strangerPage,
            String trophyPage,
            String hurryPage,
            int trophy,
            int stepWithTrophy,
            String backPage,
            String passedPage,
            int stepAfterwards) {
        boolean isInShape(Player player) {
            return player.getTransformationId() == shape;
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 194)
                .items(ATHEBALDTS_INTRODUCTION, NATIVES_GLOVE, FROG_KINGS_BEAD, GRANDA_TESS_CANDY_POUCH);

        registerAthebaldt(quest);
        registerColin(quest);

        quest.talk(FROG).atStep(LISTEN_TO_ATHEBALDT, HEAR_THE_REST, MEET_COLIN).open("32572-01.html");
        registerMark(quest, AS_A_FROG, "32572-02.html", "32572-03.html", "32572-04.html");

        quest.talk(TESS)
                .atStep(
                        LISTEN_TO_ATHEBALDT,
                        HEAR_THE_REST,
                        MEET_COLIN,
                        BE_A_FROG,
                        BRING_THE_BEAD,
                        PREPARE_TO_BE_A_CHILD)
                .open("32573-01.html");
        registerMark(quest, AS_A_CHILD, "32573-02.html", "32573-03.html");

        quest.talk(KUTA)
                .atStep(
                        LISTEN_TO_ATHEBALDT,
                        HEAR_THE_REST,
                        MEET_COLIN,
                        BE_A_FROG,
                        BRING_THE_BEAD,
                        PREPARE_TO_BE_A_CHILD,
                        BE_A_CHILD,
                        BRING_THE_CANDY,
                        PREPARE_TO_BE_A_NATIVE)
                .open("32574-01.html");
        registerMark(quest, AS_A_NATIVE, "32574-02.html", "32574-03.html", "32574-04.html");

        quest.talk(CLAUDIA_ATHEBALDT).atStep(MEET_CLAUDIA).open("31001-01.html");
        quest.link(CLAUDIA_ATHEBALDT, "31001-02.html").atStep(MEET_CLAUDIA).open();
        quest.link(CLAUDIA_ATHEBALDT, "31001-03.html").atStep(MEET_CLAUDIA).run(this::reward);
    }

    private void registerAthebaldt(QuestRegistration quest) {
        quest.start(SIR_GUSTAV_ATHEBALDT)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL)
                                && quests.of(player, Q00193_SevenSignsDyingMessage.class)
                                        .isCompleted(),
                        "30760-05.html")
                .offer("30760-01.htm")
                .accept("30760-02.html");
        quest.talk(SIR_GUSTAV_ATHEBALDT).atStep(LISTEN_TO_ATHEBALDT).open("30760-02.html");
        quest.link(SIR_GUSTAV_ATHEBALDT, "30760-03.html")
                .atStep(LISTEN_TO_ATHEBALDT)
                .open();
        quest.link(SIR_GUSTAV_ATHEBALDT, "30760-04.html")
                .atStep(LISTEN_TO_ATHEBALDT)
                .run(click -> {
                    quests.playMilestone(click.player());
                    click.open("30760-04.html");
                });
        quest.link(SIR_GUSTAV_ATHEBALDT, "showmovie")
                .atStep(LISTEN_TO_ATHEBALDT)
                .run(click -> {
                    click.progress().advanceTo(HEAR_THE_REST);
                    scenes.forPlayers(List.of(click.player())).movie(Movie.SSQ_CONTRACT_OF_MAMMON);
                });
        quest.talk(SIR_GUSTAV_ATHEBALDT).atStep(HEAR_THE_REST).open("30760-06.html");
        quest.link(SIR_GUSTAV_ATHEBALDT, "30760-07.html").atStep(HEAR_THE_REST).run(click -> {
            items.give(click.player(), ATHEBALDTS_INTRODUCTION, 1);
            click.progress().advanceTo(MEET_COLIN);
            click.open("30760-07.html");
        });
        quest.talk(SIR_GUSTAV_ATHEBALDT).atStep(MEET_COLIN).open("30760-08.html");
    }

    private void registerColin(QuestRegistration quest) {
        quest.talk(COLIN).atStep(LISTEN_TO_ATHEBALDT, HEAR_THE_REST).open("32571-01.html");
        quest.talk(COLIN).atStep(MEET_COLIN).open("32571-02.html");
        quest.link(COLIN, "32571-03.html", "32571-04.html").atStep(MEET_COLIN).open();
        quest.link(COLIN, "32571-05.html").atStep(MEET_COLIN).run(click -> {
            items.takeAll(click.player(), ATHEBALDTS_INTRODUCTION);
            begin(click, AS_A_FROG);
            click.open("32571-05.html");
        });
        registerTraining(quest, AS_A_FROG);

        quest.talk(COLIN).atStep(PREPARE_TO_BE_A_CHILD).open("32571-12.html");
        quest.link(COLIN, "32571-13.html").atStep(PREPARE_TO_BE_A_CHILD).run(click -> {
            begin(click, AS_A_CHILD);
            click.open("32571-13.html");
        });
        registerTraining(quest, AS_A_CHILD);

        quest.talk(COLIN).atStep(PREPARE_TO_BE_A_NATIVE).open("32571-20.html");
        quest.link(COLIN, "32571-21.html").atStep(PREPARE_TO_BE_A_NATIVE).run(click -> {
            begin(click, AS_A_NATIVE);
            click.open("32571-21.html");
        });
        registerTraining(quest, AS_A_NATIVE);
        quest.talk(COLIN).atStep(MEET_CLAUDIA).open("32571-28.html");
    }

    /** Nobody is at the step with the trophy without having got it: who has destroyed it since is not held up for it. */
    private void registerTraining(QuestRegistration quest, Training training) {
        quest.talk(COLIN)
                .atStep(training.step())
                .run(talk -> talk.open(
                        training.isInShape(talk.player()) ? training.stillInShapePage() : training.shapeLostPage()));
        quest.link(COLIN, training.shapeRenewedPage()).atStep(training.step()).run(click -> {
            if (!training.isInShape(click.player())) {
                casting.cast(click.npc(), click.player(), training.transformation());
                click.open(training.shapeRenewedPage());
            }
        });
        quest.link(COLIN, training.shapeRemovedPage()).atStep(training.step()).run(click -> {
            if (training.isInShape(click.player())) {
                casting.endTransformation(click.player());
                click.open(training.shapeRemovedPage());
            }
        });

        quest.talk(COLIN).atStep(training.stepWithTrophy()).open(training.backPage());
        quest.link(COLIN, training.passedPage())
                .atStep(training.stepWithTrophy())
                .run(click -> pass(click, training));
    }

    private void registerMark(QuestRegistration quest, Training training, String firstPage, String... nextPages) {
        quest.talk(training.mark())
                .atStep(training.step())
                .run(talk -> talk.open(training.isInShape(talk.player()) ? firstPage : training.strangerPage()));
        for (String page : nextPages) {
            quest.link(training.mark(), page)
                    .atStep(training.step())
                    .run(click -> click.open(training.isInShape(click.player()) ? page : training.strangerPage()));
        }
        quest.link(training.mark(), training.trophyPage())
                .atStep(training.step())
                .run(click -> receiveTheTrophy(click, training));
        quest.talk(training.mark()).atStep(training.stepWithTrophy()).run(talk -> hurryBack(talk, training));
    }

    private void begin(QuestClick click, Training training) {
        casting.cast(click.npc(), click.player(), training.transformation());
        click.progress().advanceTo(training.step());
    }

    private void receiveTheTrophy(QuestClick click, Training training) {
        if (!training.isInShape(click.player())) {
            click.open(training.strangerPage());
            return;
        }

        items.give(click.player(), training.trophy(), 1);
        click.progress().advanceTo(training.stepWithTrophy());
        click.open(training.trophyPage());
    }

    private void hurryBack(QuestTalk talk, Training training) {
        if (training.isInShape(talk.player())) {
            talk.open(training.hurryPage());
        } else {
            talk.openNothingHere();
        }
    }

    private void pass(QuestClick click, Training training) {
        items.takeAll(click.player(), training.trophy());
        click.progress().advanceTo(training.stepAfterwards());
        if (training.isInShape(click.player())) {
            casting.endTransformation(click.player());
        }
        click.open(training.passedPage());
    }

    private void reward(QuestClick click) {
        if (click.player().getLevel() < MIN_LEVEL) {
            click.open("level_check.html");
            return;
        }

        quests.rewardExperience(click.player(), 52_518_015, 5_817_677);
        click.progress().finish();
        click.open("31001-03.html");
    }
}
