/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.quests.Q00138_TempleChampionPart2;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00137_TempleChampionPart1.Q00137_TempleChampionPart1;
import lombok.RequiredArgsConstructor;

/**
 * Temple Champion - 2 (138)
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00138_TempleChampionPart2 implements Script {
    // NPCs
    private static final int SYLVAIN = 30070;
    private static final int PUPINA = 30118;
    private static final int ANGUS = 30474;
    private static final int SLA = 30666;
    private static final int[] MOBS = {
        20176, // Wyrm
        20550, // Guardian Basilisk
        20551, // Road Scavenger
        20552, // Fettered Soul
    };

    // Items
    private static final int TEMPLE_MANIFESTO = 10341;
    private static final int RELICS_OF_THE_DARK_ELF_TRAINEE = 10342;
    private static final int ANGUS_RECOMMENDATION = 10343;
    private static final int PUPINAS_RECOMMENDATION = 10344;
    private static final int RELICS_NEEDED = 10;

    // Misc
    private static final int MIN_LEVEL = 36;
    private static final int MAX_REWARD_LEVEL = 41;

    private static final int POSITION_OF_THE_TEMPLE = 1;
    private static final int FIND_A_MIDDLEMAN = 2;
    private static final int PROVE_FLEXIBILITY = 3;
    private static final int DARK_HEIRLOOMS = 4;
    private static final int FLEXIBLE_EVIDENCE = 5;
    private static final int PREACHER_OF_THE_WILDERNESS = 6;
    private static final int PREACHERS_POSITION = 7;

    /** 1 once Sla has seen the recommendation, 2 once he has the manifesto. */
    private static final QuestCounter SHOWN_TO_SLA = QuestCounter.named("shownToSla");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 138)
                .items(TEMPLE_MANIFESTO, RELICS_OF_THE_DARK_ELF_TRAINEE, ANGUS_RECOMMENDATION, PUPINAS_RECOMMENDATION);

        registerSylvain(quest);
        registerPupina(quest);
        registerAngus(quest);
        registerSla(quest);
    }

    private void registerSylvain(QuestRegistration quest) {
        quest.start(SYLVAIN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30070-00.htm")
                .requires(
                        player -> quests.of(player, Q00137_TempleChampionPart1.class)
                                .isCompleted(),
                        "30070-00a.htm")
                .offer("30070-01.htm")
                .accept("30070-02.htm", click -> {
                    items.give(click.player(), TEMPLE_MANIFESTO, 1);
                    click.open("30070-02.htm");
                });
        quest.giveAgain(
                items,
                SYLVAIN,
                TEMPLE_MANIFESTO,
                progress -> progress.get(SHOWN_TO_SLA) < 2,
                POSITION_OF_THE_TEMPLE,
                FIND_A_MIDDLEMAN,
                PROVE_FLEXIBILITY,
                DARK_HEIRLOOMS,
                FLEXIBLE_EVIDENCE,
                PREACHER_OF_THE_WILDERNESS);

        quest.talk(SYLVAIN).atStep(POSITION_OF_THE_TEMPLE).open("30070-02.htm");
        quest.link(SYLVAIN, "30070-03.html").atStep(POSITION_OF_THE_TEMPLE).run(click -> {
            click.progress().advanceTo(FIND_A_MIDDLEMAN);
            click.open("30070-03.html");
        });
        quest.talk(SYLVAIN)
                .atStep(
                        FIND_A_MIDDLEMAN,
                        PROVE_FLEXIBILITY,
                        DARK_HEIRLOOMS,
                        FLEXIBLE_EVIDENCE,
                        PREACHER_OF_THE_WILDERNESS)
                .open("30070-03.html");
        quest.talk(SYLVAIN).atStep(PREACHERS_POSITION).open("30070-04.html");
        quest.link(SYLVAIN, "30070-05.html").atStep(PREACHERS_POSITION).run(this::reward);
    }

    private void registerPupina(QuestRegistration quest) {
        quest.talk(PUPINA).atStep(FIND_A_MIDDLEMAN).open("30118-01.html");
        quest.link(PUPINA, "30118-02.html", "30118-03.html", "30118-04.html", "30118-05.html")
                .atStep(FIND_A_MIDDLEMAN)
                .open();
        quest.link(PUPINA, "30118-06.html").atStep(FIND_A_MIDDLEMAN).run(click -> {
            click.progress().advanceTo(PROVE_FLEXIBILITY);
            click.open("30118-06.html");
        });
        quest.talk(PUPINA).atStep(PROVE_FLEXIBILITY, DARK_HEIRLOOMS).open("30118-07.html");
        quest.talk(PUPINA).atStep(FLEXIBLE_EVIDENCE).run(talk -> {
            items.takeAll(talk.player(), ANGUS_RECOMMENDATION);
            talk.open("30118-08.html");
        });
        quest.link(PUPINA, "30118-09.html").atStep(FLEXIBLE_EVIDENCE).run(click -> {
            click.progress().advanceTo(PREACHER_OF_THE_WILDERNESS);
            items.give(click.player(), PUPINAS_RECOMMENDATION, 1);
            click.open("30118-09.html");
        });
        quest.talk(PUPINA).atStep(PREACHER_OF_THE_WILDERNESS).open("30118-10.html");
        quest.giveAgain(
                items,
                PUPINA,
                PUPINAS_RECOMMENDATION,
                progress -> progress.get(SHOWN_TO_SLA) == 0,
                PREACHER_OF_THE_WILDERNESS);
    }

    private void registerAngus(QuestRegistration quest) {
        quest.talk(ANGUS).atStep(PROVE_FLEXIBILITY).open("30474-01.html");
        quest.link(ANGUS, "30474-02.html").atStep(PROVE_FLEXIBILITY).run(click -> {
            click.progress().advanceTo(DARK_HEIRLOOMS);
            click.open("30474-02.html");
        });
        quest.kill(MOBS)
                .atStep(DARK_HEIRLOOMS)
                .byKiller()
                .run(kill ->
                        items.collect(kill.player(), kill.npc(), RELICS_OF_THE_DARK_ELF_TRAINEE, 1, RELICS_NEEDED));
        quest.talk(ANGUS).atStep(DARK_HEIRLOOMS).run(this::handInTheRelics);
        quest.talk(ANGUS).atStep(FLEXIBLE_EVIDENCE).open("30474-05.html");
    }

    private void registerSla(QuestRegistration quest) {
        quest.talk(SLA)
                .atStep(PREACHER_OF_THE_WILDERNESS)
                .run(talk -> talk.open(
                        switch (talk.progress().get(SHOWN_TO_SLA)) {
                            case 1 -> "30666-02.html";
                            case 2 -> "30666-03.html";
                            default -> "30666-01.html";
                        }));
        quest.link(SLA, "30666-02.html").atStep(PREACHER_OF_THE_WILDERNESS).run(this::showTheRecommendation);
        quest.link(SLA, "30666-03.html").atStep(PREACHER_OF_THE_WILDERNESS).run(this::giveTheManifesto);
        quest.link(SLA, "30666-04.html", "30666-05.html", "30666-06.html", "30666-07.html")
                .atStep(PREACHER_OF_THE_WILDERNESS)
                .open();
        quest.link(SLA, "30666-08.html").atStep(PREACHER_OF_THE_WILDERNESS).run(click -> {
            if (click.progress().get(SHOWN_TO_SLA) == 2) {
                click.progress().advanceTo(PREACHERS_POSITION);
                click.open("30666-08.html");
            }
        });
        quest.talk(SLA).atStep(PREACHERS_POSITION).open("30666-09.html");
    }

    private void handInTheRelics(QuestTalk talk) {
        final Player player = talk.player();
        if (items.count(player, RELICS_OF_THE_DARK_ELF_TRAINEE) < RELICS_NEEDED) {
            talk.open("30474-03.html");
            return;
        }

        items.takeAll(player, RELICS_OF_THE_DARK_ELF_TRAINEE);
        items.give(player, ANGUS_RECOMMENDATION, 1);
        talk.progress().advanceTo(FLEXIBLE_EVIDENCE);
        talk.open("30474-04.html");
    }

    private void showTheRecommendation(QuestClick click) {
        if (click.progress().get(SHOWN_TO_SLA) == 0) {
            if (!items.take(click.player(), PUPINAS_RECOMMENDATION, 1)) {
                click.openNothingHere();
                return;
            }
            click.progress().set(SHOWN_TO_SLA, 1);
        }
        click.open("30666-02.html");
    }

    private void giveTheManifesto(QuestClick click) {
        final int shown = click.progress().get(SHOWN_TO_SLA);
        if (shown == 0) {
            return;
        }
        if (shown == 1) {
            if (!items.take(click.player(), TEMPLE_MANIFESTO, 1)) {
                click.openNothingHere();
                return;
            }
            click.progress().set(SHOWN_TO_SLA, 2);
        }
        click.open("30666-03.html");
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        items.rewardAdena(player, 84_593);
        if (player.getLevel() <= MAX_REWARD_LEVEL) {
            quests.rewardExperience(player, 187_062, 11_307);
        }
        click.progress().finish();
        click.open("30070-05.html");
    }
}
