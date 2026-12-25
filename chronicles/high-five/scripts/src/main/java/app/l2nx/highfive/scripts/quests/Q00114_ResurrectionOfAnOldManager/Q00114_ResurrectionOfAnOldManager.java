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
package app.l2nx.highfive.scripts.quests.Q00114_ResurrectionOfAnOldManager;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Sight;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00121_PavelTheGiant.Q00121_PavelTheGiant;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Resurrection of an Old Manager (114)<br>
 * Original Jython script by Kerberos
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00114_ResurrectionOfAnOldManager implements Script {
    // NPCs
    private static final int NEWYEAR = 31961;
    private static final int YUMI = 32041;
    private static final int STONES = 32046;
    private static final int WENDY = 32047;
    private static final int BOX = 32050;

    // Items
    private static final int STARSTONE_FOR_WENDY = 8287;
    private static final int LETTER = 8288;
    private static final int STARSTONE_FOR_THE_STONES = 8289;
    private static final int DETECTOR = 8090;
    private static final int DETECTOR_WITH_A_SIGNAL = 8091;

    // Monster
    private static final int GUARDIAN = 27318;
    private static final Location GUARDIAN_SPAWN = new Location(96977, -110625, -3280);
    private static final Duration GUARDIAN_STAYS = Duration.ofMinutes(5);

    // Misc
    private static final int MIN_LEVEL = 70;
    private static final int PRICE_OF_A_STARSTONE = 3000;

    // Steps
    private static final int LISTEN_TO_YUMI = 1;
    private static final int VISIT_WENDY = 2;
    private static final int RETURN_FROM_A_FRIEND = 3;
    private static final int RETURN_FROM_A_SUSPICIOUS_WENDY = 4;
    private static final int RETURN_FROM_A_COOL_WENDY = 5;
    private static final int QUESTION_WENDY = 6;
    private static final int TALK_TO_ANGRY_WENDY = 7;
    private static final int ASK_ABOUT_THE_FRIEND = 8;
    private static final int REPORT_THE_FRIEND = 9;
    private static final int DEFEAT_THE_GUARDIAN = 10;
    private static final int TALK_AFTER_THE_FIGHT = 11;
    private static final int REPORT_THE_CONTROLLER = 12;
    private static final int FIND_THE_STARSTONE = 13;
    private static final int BRING_WENDY_THE_STARSTONE = 14;
    private static final int LET_WENDY_REMEMBER = 15;
    private static final int REPORT_THE_FORMER_CONTROLLER = 16;
    private static final int SEARCH_FOR_THE_TRANSMITTER = 17;
    private static final int EXAMINE_THE_STONES = 18;
    private static final int REPORT_THE_STONES = 19;
    private static final int ASK_WENDY_FOR_A_STARSTONE = 20;
    private static final int ASK_NEWYEAR_FOR_A_STARSTONE = 21;
    private static final int RETURN_FROM_NEWYEAR = 22;
    private static final int TAKE_THE_STARSTONE_OUT_OF_THE_BOX = 23;
    private static final int THANK_WENDY = 24;
    private static final int RETURN_WITH_A_GIFT = 25;
    private static final int RETURN_WITH_A_PURCHASE = 26;
    private static final int WAKE_THE_STONES = 27;

    // Where a player who has closed the window goes on
    private static final QuestCounter HEARD_OF_THE_EXPLOSION = QuestCounter.named("heardOfTheExplosion");
    private static final QuestCounter ASKED_ABOUT_THE_PLACE = QuestCounter.named("askedAboutThePlace");
    private static final QuestCounter ASKED_ABOUT_CHAOS = QuestCounter.named("askedAboutChaos");
    private static final QuestCounter STORY_OF_CHAOS = QuestCounter.named("storyOfChaos");
    private static final int BEGUN = 1;
    private static final int ESCAPE_TOLD = 2;
    private static final QuestCounter BOX_IS_OPEN = QuestCounter.named("boxIsOpen");
    private static final QuestCounter DETECTOR_RETURNED = QuestCounter.named("detectorReturned");
    private static final QuestCounter PURCHASE_REFUSED = QuestCounter.named("purchaseRefused");

    /** What Wendy thinks of the player, from how they introduced themselves. */
    private static final QuestCounter ATTITUDE = QuestCounter.named("attitude");

    private static final int FRIENDLY = 1;
    private static final int SUSPICIOUS = 2;
    private static final int COOL = 3;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final NpcAi ai;
    private final Speech speech;

    private final CalledNpc guardian = new CalledNpc();

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 114)
                .items(STARSTONE_FOR_WENDY, STARSTONE_FOR_THE_STONES, DETECTOR, DETECTOR_WITH_A_SIGNAL, LETTER);

        registerTheStart(quest);
        registerTheFirstVisit(quest);
        registerTheAnswersOfWendy(quest);
        registerTheGuardian(quest);
        registerTheMemoryOfWendy(quest);
        registerTheTransmitter(on, quest);
        registerTheWaysToAStarstone(quest);
        registerTheEnd(quest);
    }

    private void registerTheStart(QuestRegistration quest) {
        quest.start(YUMI)
                .requires(
                        player -> quests.of(player, Q00121_PavelTheGiant.class).isCompleted(), "32041-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32041-03.htm")
                .offer("32041-02.htm")
                .accept("32041-04.htm");
        quest.talk(YUMI)
                .atStep(LISTEN_TO_YUMI)
                .run(talk ->
                        talk.open(talk.progress().get(HEARD_OF_THE_EXPLOSION) == 0 ? "32041-04.htm" : "32041-08.html"));
        quest.link(YUMI, "32041-05.html", "32041-06.html", "32041-07.html")
                .atStep(LISTEN_TO_YUMI)
                .open();
        quest.link(YUMI, "32041-08.html")
                .atStep(LISTEN_TO_YUMI)
                .run(click -> noteAndOpen(click, HEARD_OF_THE_EXPLOSION, "32041-08.html"));
        quest.link(YUMI, "32041-09.html")
                .atStep(LISTEN_TO_YUMI)
                .run(click -> advanceAndOpen(click, VISIT_WENDY, "32041-09.html"));
        quest.talk(YUMI).atStep(VISIT_WENDY).open("32041-10.html");
    }

    private void registerTheFirstVisit(QuestRegistration quest) {
        quest.talk(WENDY)
                .atStep(VISIT_WENDY)
                .run(talk -> talk.open(hasAskedEverything(talk.progress()) ? "32047-05.html" : "32047-01.html"));
        quest.link(WENDY, "32047-02.html")
                .atStep(VISIT_WENDY)
                .run(click -> noteAndOpen(click, ASKED_ABOUT_THE_PLACE, "32047-02.html"));
        quest.link(WENDY, "32047-03.html")
                .atStep(VISIT_WENDY)
                .run(click -> noteAndOpen(click, ASKED_ABOUT_CHAOS, "32047-03.html"));
        quest.link(WENDY, "32047-05.html")
                .atStep(VISIT_WENDY)
                .run(click -> click.open(hasAskedEverything(click.progress()) ? "32047-05.html" : "32047-04.html"));
        quest.link(WENDY, "32047-06.html").atStep(VISIT_WENDY).run(click -> {
            click.progress().set(ATTITUDE, FRIENDLY);
            advanceAndOpen(click, RETURN_FROM_A_FRIEND, "32047-06.html");
        });
        quest.link(WENDY, "32047-07.html").atStep(VISIT_WENDY).run(click -> {
            click.progress().set(ATTITUDE, SUSPICIOUS);
            advanceAndOpen(click, RETURN_FROM_A_SUSPICIOUS_WENDY, "32047-07.html");
        });
        quest.link(WENDY, "32047-09.html").atStep(VISIT_WENDY).run(click -> {
            click.progress().set(ATTITUDE, COOL);
            advanceAndOpen(click, RETURN_FROM_A_COOL_WENDY, "32047-09.html");
        });
        quest.link(WENDY, "32047-06a.html").atStep(RETURN_FROM_A_FRIEND).open();
        quest.talk(WENDY).atStep(RETURN_FROM_A_FRIEND).open("32047-06b.html");
        quest.talk(WENDY).atStep(RETURN_FROM_A_SUSPICIOUS_WENDY).open("32047-08.html");
        quest.talk(WENDY).atStep(RETURN_FROM_A_COOL_WENDY).open("32047-10.html");

        final int[] otherReturns = {RETURN_FROM_A_SUSPICIOUS_WENDY, RETURN_FROM_A_COOL_WENDY};
        quest.talk(YUMI).atStep(RETURN_FROM_A_FRIEND, otherReturns).run(this::goOnWithTheStoryOfChaos);
        quest.link(YUMI, "32041-12.html")
                .atStep(RETURN_FROM_A_FRIEND, otherReturns)
                .run(this::hearTheReport);
        quest.link(YUMI, "32041-15.html")
                .atStep(RETURN_FROM_A_FRIEND, otherReturns)
                .run(click -> {
                    click.progress().set(STORY_OF_CHAOS, BEGUN);
                    click.open("32041-15.html");
                });
        quest.link(
                        YUMI,
                        "32041-17.html",
                        "32041-18.html",
                        "32041-19.html",
                        "32041-20.html",
                        "32041-21.html",
                        "32041-22.html",
                        "32041-25.html")
                .atStep(RETURN_FROM_A_FRIEND, otherReturns)
                .open();
        quest.link(YUMI, "32041-23.html")
                .atStep(RETURN_FROM_A_FRIEND, otherReturns)
                .run(click -> {
                    click.progress().set(STORY_OF_CHAOS, ESCAPE_TOLD);
                    click.open("32041-23.html");
                });
        quest.link(YUMI, "32041-26.html")
                .atStep(RETURN_FROM_A_FRIEND, otherReturns)
                .run(click -> advanceAndOpen(click, QUESTION_WENDY, "32041-26.html"));
        quest.talk(YUMI)
                .atStep(
                        QUESTION_WENDY,
                        TALK_TO_ANGRY_WENDY,
                        ASK_ABOUT_THE_FRIEND,
                        DEFEAT_THE_GUARDIAN,
                        TALK_AFTER_THE_FIGHT,
                        FIND_THE_STARSTONE,
                        BRING_WENDY_THE_STARSTONE,
                        LET_WENDY_REMEMBER)
                .open("32041-27.html");
    }

    private void registerTheAnswersOfWendy(QuestRegistration quest) {
        quest.talk(WENDY)
                .atStep(QUESTION_WENDY)
                .run(talk -> talk.open(
                        switch (talk.progress().get(ATTITUDE)) {
                            case FRIENDLY -> "32047-11a.html";
                            case SUSPICIOUS -> "32047-11b.html";
                            default -> "32047-11c.html";
                        }));

        // To a friend she speaks of a friend of her own.
        quest.link(
                        WENDY,
                        "32047-12a.html",
                        "32047-13a.html",
                        "32047-13ab.html",
                        "32047-14a.html",
                        "32047-15a.html",
                        "32047-16a.html",
                        "32047-18a.html",
                        "32047-19a.html")
                .atStep(QUESTION_WENDY)
                .open();
        quest.link(WENDY, "32047-14ab.html").atStep(QUESTION_WENDY).run(click -> {
            click.progress().set(ATTITUDE, COOL);
            advanceAndOpen(click, TALK_TO_ANGRY_WENDY, "32047-14ab.html");
        });
        quest.link(WENDY, "32047-20a.html")
                .atStep(QUESTION_WENDY)
                .run(click -> advanceAndOpen(click, ASK_ABOUT_THE_FRIEND, "32047-20a.html"));
        quest.talk(WENDY).atStep(ASK_ABOUT_THE_FRIEND).open("32047-17a.html");
        quest.link(WENDY, "32047-17a.html", "32047-18ab.html", "32047-19ab.html")
                .atStep(ASK_ABOUT_THE_FRIEND)
                .open();
        quest.link(WENDY, "32047-21a.html")
                .atStep(ASK_ABOUT_THE_FRIEND)
                .run(click -> advanceAndOpen(click, REPORT_THE_FRIEND, "32047-21a.html"));

        // Suspicious, she can only be forced.
        quest.link(WENDY, "32047-12b.html", "32047-13b.html")
                .atStep(QUESTION_WENDY)
                .open();
        quest.link(WENDY, "32047-14b.html")
                .atStep(QUESTION_WENDY)
                .run(click -> advanceAndOpen(click, DEFEAT_THE_GUARDIAN, "32047-14b.html"));

        // Cool or angry, she has to be asked about herself.
        quest.talk(WENDY).atStep(TALK_TO_ANGRY_WENDY).open("32047-11c.html");
        quest.link(
                        WENDY,
                        "32047-12c.html",
                        "32047-13c.html",
                        "32047-14c.html",
                        "32047-15c.html",
                        "32047-16c.html",
                        "32047-17c.html",
                        "32047-18c.html",
                        "32047-19c.html")
                .atStep(QUESTION_WENDY, TALK_TO_ANGRY_WENDY)
                .open();
        quest.link(WENDY, "32047-20c.html")
                .atStep(QUESTION_WENDY, TALK_TO_ANGRY_WENDY)
                .run(click -> advanceAndOpen(click, FIND_THE_STARSTONE, "32047-20c.html"));

        quest.talk(WENDY)
                .atStep(REPORT_THE_FRIEND, REPORT_THE_CONTROLLER, REPORT_THE_FORMER_CONTROLLER)
                .open("32047-25c.html");
    }

    private void registerTheGuardian(QuestRegistration quest) {
        quest.talk(WENDY).atStep(DEFEAT_THE_GUARDIAN).open("32047-18b.html");
        quest.link(WENDY, "32047-15b.html").atStep(DEFEAT_THE_GUARDIAN).run(this::callTheGuardian);
        quest.kill(GUARDIAN)
                .atStep(DEFEAT_THE_GUARDIAN)
                .byRandomMember(guardian::isCalledBy)
                .run(this::winTheFight);
        quest.talk(WENDY).atStep(TALK_AFTER_THE_FIGHT).open("32047-19b.html");
        quest.link(WENDY, "32047-21b.html").atStep(TALK_AFTER_THE_FIGHT).open();
        quest.link(WENDY, "32047-20b.html")
                .atStep(TALK_AFTER_THE_FIGHT)
                .run(click -> advanceAndOpen(click, REPORT_THE_CONTROLLER, "32047-20b.html"));
    }

    private void registerTheMemoryOfWendy(QuestRegistration quest) {
        quest.talk(WENDY).atStep(FIND_THE_STARSTONE).open("32047-21c.html");
        quest.talk(BOX)
                .atStep(FIND_THE_STARSTONE)
                .run(talk -> talk.open(talk.progress().get(BOX_IS_OPEN) == 0 ? "32050-01.html" : "32050-02.html"));
        quest.link(BOX, "32050-01r.html")
                .atStep(FIND_THE_STARSTONE)
                .run(click -> noteAndOpen(click, BOX_IS_OPEN, "32050-01r.html"));
        quest.link(BOX, "32050-03.html").atStep(FIND_THE_STARSTONE).run(click -> {
            items.give(click.player(), STARSTONE_FOR_WENDY, 1);
            advanceAndOpen(click, BRING_WENDY_THE_STARSTONE, "32050-03.html");
        });
        quest.talk(BOX).atStep(BRING_WENDY_THE_STARSTONE).open("32050-04.html");
        quest.giveAgain(items, BOX, STARSTONE_FOR_WENDY, BRING_WENDY_THE_STARSTONE);
        quest.talk(WENDY).atStep(BRING_WENDY_THE_STARSTONE).open("32047-22c.html");
        quest.link(WENDY, "32047-23c.html").atStep(BRING_WENDY_THE_STARSTONE).run(click -> {
            if (items.take(click.player(), STARSTONE_FOR_WENDY, 1)) {
                advanceAndOpen(click, LET_WENDY_REMEMBER, "32047-23c.html");
            } else {
                click.openNothingHere();
            }
        });
        quest.talk(WENDY)
                .atStep(LET_WENDY_REMEMBER)
                .run(talk -> advanceAndOpen(talk, REPORT_THE_FORMER_CONTROLLER, "32047-24c.html"));
    }

    private void registerTheTransmitter(ScriptRegistration on, QuestRegistration quest) {
        final int[] otherReports = {REPORT_THE_CONTROLLER, REPORT_THE_FORMER_CONTROLLER};
        quest.talk(YUMI).atStep(REPORT_THE_FRIEND, otherReports).open("32041-28.html");
        quest.link(YUMI, "32041-29.html", "32041-30.html")
                .atStep(REPORT_THE_FRIEND, otherReports)
                .open();
        quest.link(YUMI, "32041-31.html")
                .atStep(REPORT_THE_FRIEND, otherReports)
                .run(click -> {
                    items.give(click.player(), DETECTOR, 1);
                    advanceAndOpen(click, SEARCH_FOR_THE_TRANSMITTER, "32041-31.html");
                });
        quest.talk(YUMI).atStep(SEARCH_FOR_THE_TRANSMITTER, EXAMINE_THE_STONES).open("32041-32.html");
        quest.giveAgain(items, YUMI, DETECTOR, SEARCH_FOR_THE_TRANSMITTER);

        on.npc(STONES).sees(this::receiveTheSignal);
        quest.talk(STONES).atStep(EXAMINE_THE_STONES).open("32046-02.html");
        quest.link(STONES, "32046-03.html")
                .atStep(EXAMINE_THE_STONES)
                .run(click -> advanceAndOpen(click, REPORT_THE_STONES, "32046-03.html"));
        quest.talk(STONES).atStep(REPORT_THE_STONES).open("32046-03.html");
    }

    private void registerTheWaysToAStarstone(QuestRegistration quest) {
        quest.talk(YUMI)
                .atStep(REPORT_THE_STONES)
                .run(talk ->
                        talk.open(talk.progress().get(DETECTOR_RETURNED) == 0 ? "32041-33.html" : "32041-34z.html"));
        quest.link(YUMI, "32041-34.html").atStep(REPORT_THE_STONES).run(click -> {
            items.takeAll(click.player(), DETECTOR_WITH_A_SIGNAL);
            noteAndOpen(click, DETECTOR_RETURNED, "32041-34.html");
        });
        quest.link(YUMI, "32041-35.html", "32041-36.html")
                .atStep(REPORT_THE_STONES)
                .open();
        quest.link(YUMI, "32041-38.html")
                .atStep(REPORT_THE_STONES)
                .run(click ->
                        click.open(click.progress().get(ATTITUDE) == SUSPICIOUS ? "32041-37.html" : "32041-38.html"));
        quest.link(YUMI, "32041-39.html")
                .atStep(REPORT_THE_STONES)
                .run(click -> advanceAndOpen(click, ASK_WENDY_FOR_A_STARSTONE, "32041-39.html"));
        quest.talk(YUMI).atStep(ASK_WENDY_FOR_A_STARSTONE).open("32041-39z.html");
        quest.link(YUMI, "32041-40.html").atStep(REPORT_THE_STONES).run(click -> {
            items.give(click.player(), LETTER, 1);
            advanceAndOpen(click, ASK_NEWYEAR_FOR_A_STARSTONE, "32041-40.html");
        });
        quest.talk(YUMI).atStep(ASK_NEWYEAR_FOR_A_STARSTONE).open("32041-40z.html");
        quest.giveAgain(items, YUMI, LETTER, ASK_NEWYEAR_FOR_A_STARSTONE);

        quest.talk(NEWYEAR).atStep(ASK_NEWYEAR_FOR_A_STARSTONE).open("31961-01.html");
        quest.link(NEWYEAR, "31961-02.html").atStep(ASK_NEWYEAR_FOR_A_STARSTONE).run(this::showNewyearTheLetter);
        quest.talk(NEWYEAR).atStep(RETURN_FROM_NEWYEAR).open("31961-03.html");

        quest.talk(WENDY).atStep(ASK_WENDY_FOR_A_STARSTONE).run(this::askWendyForAStarstone);
        quest.link(WENDY, "32047-23a.html")
                .atStep(ASK_WENDY_FOR_A_STARSTONE)
                .run(click -> advanceAndOpen(click, TAKE_THE_STARSTONE_OUT_OF_THE_BOX, "32047-23a.html"));
        quest.talk(WENDY).atStep(TAKE_THE_STARSTONE_OUT_OF_THE_BOX).open("32047-23z.html");
        quest.talk(BOX).atStep(TAKE_THE_STARSTONE_OUT_OF_THE_BOX).open("32050-04b.html");
        quest.link(BOX, "32050-05.html")
                .atStep(TAKE_THE_STARSTONE_OUT_OF_THE_BOX)
                .run(click -> {
                    items.give(click.player(), STARSTONE_FOR_THE_STONES, 1);
                    advanceAndOpen(click, THANK_WENDY, "32050-05.html");
                });
        quest.talk(BOX).atStep(THANK_WENDY).open("32050-05z.html");
        quest.talk(WENDY).atStep(THANK_WENDY).run(talk -> advanceAndOpen(talk, RETURN_WITH_A_GIFT, "32047-24a.html"));
        quest.talk(WENDY).atStep(RETURN_WITH_A_GIFT).open("32047-24a.html");

        quest.link(WENDY, "32047-27c.html", "32047-28c.html")
                .atStep(ASK_WENDY_FOR_A_STARSTONE)
                .open();
        quest.link(WENDY, "32047-29c.html").atStep(ASK_WENDY_FOR_A_STARSTONE).run(this::buyAStarstone);
        quest.link(WENDY, "32047-30c.html")
                .atStep(ASK_WENDY_FOR_A_STARSTONE)
                .run(click -> noteAndOpen(click, PURCHASE_REFUSED, "32047-30c.html"));
        quest.talk(WENDY).atStep(RETURN_WITH_A_PURCHASE).open("32047-32c.html");
    }

    private void registerTheEnd(QuestRegistration quest) {
        quest.talk(YUMI)
                .atStep(RETURN_FROM_NEWYEAR, RETURN_WITH_A_GIFT, RETURN_WITH_A_PURCHASE)
                .run(talk -> advanceAndOpen(talk, WAKE_THE_STONES, "32041-41.html"));
        quest.talk(YUMI).atStep(WAKE_THE_STONES).open("32041-42.html");
        quest.talk(STONES).atStep(WAKE_THE_STONES).open("32046-04.html");
        quest.link(STONES, "32046-05.html", "32046-06.html")
                .atStep(WAKE_THE_STONES)
                .open();
        quest.link(STONES, "32046-07.html").atStep(WAKE_THE_STONES).run(click -> {
            quests.rewardExperience(click.player(), 1_846_611, 144_270);
            click.progress().finish();
            click.open("32046-07.html");
        });
    }

    private static void noteAndOpen(QuestClick click, QuestCounter counter, String page) {
        click.progress().set(counter, 1);
        click.open(page);
    }

    private static void advanceAndOpen(QuestClick click, int step, String page) {
        click.progress().advanceTo(step);
        click.open(page);
    }

    private static void advanceAndOpen(QuestTalk talk, int step, String page) {
        talk.progress().advanceTo(step);
        talk.open(page);
    }

    private static boolean hasAskedEverything(QuestProgress progress) {
        return (progress.get(ASKED_ABOUT_THE_PLACE) != 0) && (progress.get(ASKED_ABOUT_CHAOS) != 0);
    }

    private void goOnWithTheStoryOfChaos(QuestTalk talk) {
        talk.open(
                switch (talk.progress().get(STORY_OF_CHAOS)) {
                    case BEGUN -> "32041-16.html";
                    case ESCAPE_TOLD -> "32041-24.html";
                    default -> "32041-11.html";
                });
    }

    private void hearTheReport(QuestClick click) {
        click.open(
                switch (click.progress().get(ATTITUDE)) {
                    case FRIENDLY -> "32041-12.html";
                    case SUSPICIOUS -> "32041-13.html";
                    default -> "32041-14.html";
                });
    }

    private void callTheGuardian(QuestClick click) {
        final Player player = click.player();
        if (guardian.isThere()) {
            click.open(guardian.isCalledBy(player) ? "32047-17b.html" : "32047-16b.html");
            return;
        }

        final String caller = player.getName();
        final Npc called = spawns.spawn(GUARDIAN, GUARDIAN_SPAWN);
        guardian.set(called, player);
        speech.say(called, NpcStringId.YOU_S1_YOU_ATTACKED_WENDY_PREPARE_TO_DIE, caller);
        ai.attack(called, player);
        // It goes whether or not the player who called it is still in the world.
        timers.with(called).after(GUARDIAN_STAYS, () -> withdraw(called, caller));
        click.open("32047-15b.html");
    }

    private void withdraw(Npc called, String caller) {
        if (!called.isDead()) {
            speech.say(
                    called,
                    NpcStringId.S1_YOUR_ENEMY_WAS_DRIVEN_OUT_I_WILL_NOW_WITHDRAW_AND_AWAIT_YOUR_NEXT_COMMAND,
                    caller);
            spawns.despawn(called);
        }
    }

    private void winTheFight(QuestKill kill) {
        speech.say(kill.npc(), NpcStringId.THIS_ENEMY_IS_FAR_TOO_POWERFUL_FOR_ME_TO_FIGHT_I_MUST_WITHDRAW);
        kill.progress().advanceTo(TALK_AFTER_THE_FIGHT);
    }

    private void receiveTheSignal(Sight sight) {
        if (!sight.seen().isPlayer()) {
            return;
        }

        final Player player = sight.seen().asPlayer();
        final QuestProgress progress = quests.of(player, getClass());
        if (progress.isAtStep(SEARCH_FOR_THE_TRANSMITTER)
                && items.exchange(player, Items.item(DETECTOR, 1), Items.item(DETECTOR_WITH_A_SIGNAL, 1))
                        .isDone()) {
            progress.advanceTo(EXAMINE_THE_STONES);
            player.tell(ScreenLineShown.of(
                    NpcStringId.THE_RADIO_SIGNAL_DETECTOR_IS_RESPONDING_A_SUSPICIOUS_PILE_OF_STONES_CATCHES_YOUR_EYE,
                    Duration.ofMillis(4500)));
        }
    }

    private void showNewyearTheLetter(QuestClick click) {
        switch (items.exchange(click.player(), Items.item(LETTER, 1), Items.item(STARSTONE_FOR_THE_STONES, 1))) {
            case DONE -> advanceAndOpen(click, RETURN_FROM_NEWYEAR, "31961-02.html");
            case NOT_ENOUGH -> click.openNothingHere();
            case REFUSED -> {}
        }
    }

    private void askWendyForAStarstone(QuestTalk talk) {
        if (talk.progress().get(ATTITUDE) == FRIENDLY) {
            talk.open("32047-22a.html");
        } else {
            talk.open(talk.progress().get(PURCHASE_REFUSED) == 0 ? "32047-26c.html" : "32047-31c.html");
        }
    }

    private void buyAStarstone(QuestClick click) {
        switch (items.exchange(
                click.player(), Items.adena(PRICE_OF_A_STARSTONE), Items.item(STARSTONE_FOR_THE_STONES, 1))) {
            case DONE -> advanceAndOpen(click, RETURN_WITH_A_PURCHASE, "32047-29c.html");
            case NOT_ENOUGH -> click.open("32047-29ca.html");
            case REFUSED -> {}
        }
    }
}
