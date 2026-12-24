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
package app.l2nx.highfive.scripts.quests.Q10270_BirthOfTheSeed;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10272_LightFragment.Q10272_LightFragment;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * Birth of the Seed (10270)
 * @author Adry_85
 * @since 2.6.0.0
 */
@RequiredArgsConstructor
public final class Q10270_BirthOfTheSeed implements Script {
    // NPCs
    private static final int ARTIUS = 32559;
    private static final int PLENOS = 32563;
    private static final int GINBY = 32566;
    private static final int LELRIKIA = 32567;

    // Monsters
    private static final int COHEMENES = 25634;
    private static final int YEHAN_KLODEKUS = 25665;
    private static final int YEHAN_KLANIKUS = 25666;

    // Items
    private static final int YEHAN_KLODEKUS_BADGE = 13868;
    private static final int YEHAN_KLANIKUS_BADGE = 13869;
    private static final int LICH_CRYSTAL = 13870;

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final int BRIBE = 10_000;

    // Location
    private static final Location INSTANCE_EXIT = new Location(-185057, 242821, 1576);
    private static final int OPEN_WORLD = 0;

    private static final int MEET_ARTIUS = 1;
    private static final int COLLECT_THE_EVIDENCE = 2;
    private static final int HEAR_ARTIUS = 3;
    private static final int MEET_LELRIKIA = 4;
    private static final int REPORT_TO_ARTIUS = 5;

    /** How far the player is on the way to Lelrikia: 0 before Ginby is paid. */
    private static final QuestCounter WAY = QuestCounter.named("way");

    private static final int GINBY_IS_PAID = 1;
    private static final int LELRIKIA_IS_FOUND = 2;

    private final Quests quests;
    private final Items items;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 10270).items(YEHAN_KLODEKUS_BADGE, YEHAN_KLANIKUS_BADGE, LICH_CRYSTAL);

        quest.start(PLENOS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32563-04.htm")
                .offer("32563-01.htm")
                .pages("32563-02.htm")
                .accept("32563-03.htm", click -> {
                    quests.playMilestone(click.player());
                    click.open("32563-03.htm");
                });
        quest.talk(PLENOS).atStep(MEET_ARTIUS).open("32563-06.html");
        quest.talkAfterwards(PLENOS).open("32563-05.html");

        registerArtius(quest);
        registerGinby(quest);
        registerLelrikia(quest);

        quest.kill(YEHAN_KLODEKUS)
                .atStep(COLLECT_THE_EVIDENCE)
                .byEveryMember()
                .run(kill -> find(kill, YEHAN_KLODEKUS_BADGE));
        quest.kill(YEHAN_KLANIKUS)
                .atStep(COLLECT_THE_EVIDENCE)
                .byEveryMember()
                .run(kill -> find(kill, YEHAN_KLANIKUS_BADGE));
        quest.kill(COHEMENES).atStep(COLLECT_THE_EVIDENCE).byEveryMember().run(kill -> find(kill, LICH_CRYSTAL));
    }

    private void registerArtius(QuestRegistration quest) {
        quest.talk(ARTIUS).atStep(MEET_ARTIUS).open("32559-01.html");
        quest.link(ARTIUS, "32559-02.html").atStep(MEET_ARTIUS).run(click -> {
            click.progress().advanceTo(COLLECT_THE_EVIDENCE);
            click.open("32559-02.html");
        });
        quest.talk(ARTIUS).atStep(COLLECT_THE_EVIDENCE).run(this::showTheEvidence);
        quest.talk(ARTIUS)
                .atStep(HEAR_ARTIUS)
                .run(talk -> talk.open(isKnownToLelrikia(talk.player()) ? "32559-09.html" : "32559-07.html"));
        for (String page : new String[] {"32559-08.html", "32559-10.html"}) {
            quest.link(ARTIUS, page).atStep(HEAR_ARTIUS).run(click -> {
                click.progress().advanceTo(MEET_LELRIKIA);
                click.open(page);
            });
        }
        quest.talk(ARTIUS).atStep(REPORT_TO_ARTIUS).run(this::reward);
        quest.talkAfterwards(ARTIUS).open("32559-03.html");
    }

    private void registerGinby(QuestRegistration quest) {
        quest.talk(GINBY).atStep(MEET_ARTIUS, COLLECT_THE_EVIDENCE, HEAR_ARTIUS).open("32566-07.html");
        quest.talk(GINBY)
                .atStep(MEET_LELRIKIA)
                .run(talk -> talk.open(
                        switch (talk.progress().get(WAY)) {
                            case GINBY_IS_PAID -> "32566-06.html";
                            case LELRIKIA_IS_FOUND -> "32566-08.html";
                            default -> "32566-01.html";
                        }));
        quest.link(GINBY, "32566-02.html").atStep(MEET_LELRIKIA).run(click -> {
            if (!isGinbyPaid(click.progress())) {
                click.open(isKnownToLelrikia(click.player()) ? "32566-03.html" : "32566-02.html");
            }
        });
        quest.link(GINBY, "32566-04.html").atStep(MEET_LELRIKIA).run(this::payGinby);
        quest.link(GINBY, "32566-06.html").atStep(MEET_LELRIKIA).run(click -> {
            if (isGinbyPaid(click.progress())) {
                click.open("32566-06.html");
            }
        });
        quest.talk(GINBY).atStep(REPORT_TO_ARTIUS).open("32566-09.html");
    }

    private void registerLelrikia(QuestRegistration quest) {
        quest.talk(LELRIKIA).atStep(MEET_LELRIKIA).run(this::meetLelrikia);
        quest.link(LELRIKIA, "32567-02.html", "32567-03.html")
                .atStep(MEET_LELRIKIA)
                .open();
        quest.link(LELRIKIA, "32567-04.html").atStep(MEET_LELRIKIA).run(click -> {
            if (isGinbyPaid(click.progress())) {
                click.progress().advanceTo(REPORT_TO_ARTIUS);
                click.open("32567-04.html");
            }
        });
        quest.talk(LELRIKIA).atStep(REPORT_TO_ARTIUS).open("32567-06.html");
        quest.link(LELRIKIA, "32567-05.html").atStep(REPORT_TO_ARTIUS).run(click -> {
            movements.teleport(click.player(), INSTANCE_EXIT, OPEN_WORLD);
            click.open("32567-05.html");
        });
    }

    private void find(QuestKill kill, int proof) {
        if (!items.has(kill.player(), proof)) {
            items.giveQuestItem(kill.player(), proof, 1);
        }
    }

    private void showTheEvidence(QuestTalk talk) {
        final Player player = talk.player();
        if (items.hasAll(player, YEHAN_KLODEKUS_BADGE, YEHAN_KLANIKUS_BADGE, LICH_CRYSTAL)) {
            items.takeAll(player, YEHAN_KLODEKUS_BADGE, YEHAN_KLANIKUS_BADGE, LICH_CRYSTAL);
            talk.progress().advanceTo(HEAR_ARTIUS);
            talk.open("32559-04.html");
            return;
        }

        final boolean some = items.has(player, YEHAN_KLODEKUS_BADGE)
                || items.has(player, YEHAN_KLANIKUS_BADGE)
                || items.has(player, LICH_CRYSTAL);
        talk.open(some ? "32559-05.html" : "32559-06.html");
    }

    private void payGinby(QuestClick click) {
        if (isGinbyPaid(click.progress())) {
            return;
        }
        if (!items.take(click.player(), Inventory.ADENA_ID, BRIBE)) {
            click.open("32566-04.html");
            return;
        }

        click.progress().set(WAY, GINBY_IS_PAID);
        click.open("32566-05.html");
    }

    /** Another quest leads to her as well: who has not paid for this one gets no answer. */
    private void meetLelrikia(QuestTalk talk) {
        if (!isGinbyPaid(talk.progress())) {
            talk.openNothingHere();
            return;
        }

        talk.progress().set(WAY, LELRIKIA_IS_FOUND);
        talk.open("32567-01.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (player.getLevel() < MIN_LEVEL) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(player, 133590);
        quests.rewardExperience(player, 625343, 48222);
        talk.progress().finish();
        talk.open("32559-11.html");
    }

    private static boolean isGinbyPaid(QuestProgress progress) {
        return progress.get(WAY) >= GINBY_IS_PAID;
    }

    /** From the step on at which she has told the player of the fragment. */
    private boolean isKnownToLelrikia(Player player) {
        final QuestProgress lightFragment = quests.of(player, Q10272_LightFragment.class);
        return lightFragment.isCompleted() || lightFragment.isAtStep(4, 5, 6, 7, 8);
    }
}
