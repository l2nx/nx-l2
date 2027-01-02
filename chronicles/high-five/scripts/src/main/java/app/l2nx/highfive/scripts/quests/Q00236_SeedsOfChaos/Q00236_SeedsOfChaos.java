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
package app.l2nx.highfive.scripts.quests.Q00236_SeedsOfChaos;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00025_HidingBehindTheTruth.Q00025_HidingBehindTheTruth;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Seeds Of Chaos (236)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00236_SeedsOfChaos implements Script {
    // NPCs
    private static final int KURSTIN = 31387;
    private static final int MYSTERIOU_WIZARD = 31522;
    private static final int HIERARCH_KEKROPUS = 32138;
    private static final int VICE_HIERARCH_MAO = 32190;
    private static final int KATENAR = 32235;
    private static final int HARKILGAMED = 32236;
    private static final int RODENPICULA = 32237;
    private static final int ROCK = 32238;
    private static final int MOTHER_NORNIL = 32239;
    private static final int KATENAR_A = 32332;
    private static final int KATENAR_B = 32333;
    private static final int HARKILGAMED_A = 32334;

    // Items
    private static final int STAR_OF_DESTINY = 5011;
    private static final int SHINING_MEDALLION = 9743;
    private static final int BLOOD_JEWEL = 9744;
    private static final int BLACK_ECHO_CRYSTAL = 9745;

    // Reward
    private static final int SCROLL_ENCHANT_WEAPON_A_GRADE = 729;

    // Monster
    private static final int NEEDLE_STAKATO_DRONE = 21516;
    private static final int SHOUT_OF_SPLENDOR = 21532;
    private static final int ALLIANCE_OF_SPLENDOR = 21533;
    private static final int ALLIANCE_OF_SPLENDOR_1 = 21534;
    private static final int SIGNET_OF_SPLENDOR = 21535;
    private static final int CROWN_OF_SPLENDOR = 21536;
    private static final int FANG_OF_SPLENDOR = 21537;
    private static final int FANG_OF_SPLENDOR_1 = 21538;
    private static final int WAILINGOF_SPLENDOR = 21539;
    private static final int WAILINGOF_SPLENDOR_1 = 21540;
    private static final int VAMPIRE_WIZARD = 21588;
    private static final int VAMPIRE_WIZARD_A = 21589;

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final double CRYSTAL_CHANCE = 0.2;
    private static final double JEWEL_CHANCE = 0.08;
    private static final double MEDALLION_CHANCE = 0.7;
    private static final int MEDALLIONS = 62;
    private static final Duration STAY_OF_A_VISITOR = Duration.ofMinutes(2);
    private static final Location SHADOW_OF_THE_ROCK = new Location(71722, -78853, -4464);

    private static final int MEET_THE_WIZARD = 1;
    private static final int FIND_THE_CRYSTAL = 2;
    private static final int BRING_THE_CRYSTAL = 3;
    private static final int MEET_KATENAR = 4;
    private static final int FIND_HARKILGAMED = 5;
    private static final int WAIT = 6;
    private static final int MEET_KATENAR_AFTER_THE_WAIT = 7;
    private static final int FIND_THE_JEWEL = 8;
    private static final int SHOW_THE_JEWEL = 9;
    private static final int TAKE_THE_JEWEL_TO_KURSTIN = 10;
    private static final int FIND_HARKILGAMED_BY_THE_NOTE = 11;
    private static final int HELP_HARKILGAMED = 12;
    private static final int RETURN_TO_HARKILGAMED = 13;
    private static final int RETURN_TO_KEKROPUS = 14;
    private static final int GO_TO_THE_GARDEN = 15;
    private static final int MEET_RODENPICULA = 16;
    private static final int MEET_MOTHER_NORNIL = 17;
    private static final int ASK_FOR_THE_APPROVAL = 18;
    private static final int BRING_THE_APPROVAL = 19;
    private static final int RETURN_TO_RODENPICULA = 20;

    private static final QuestCounter ASKED_TO_WAIT_LONGER = QuestCounter.named("askedToWaitLonger");
    private static final QuestCounter JEWEL_HANDED_OVER = QuestCounter.named("jewelHandedOver");

    private static final Visit KATENAR_WITH_AN_ANSWER = Visit.builder()
            .visitor(KATENAR)
            .greeting(NpcStringId.S1_FINALLY_WE_MEET)
            .missed(NpcStringId.HMM_WHERE_DID_MY_FRIEND_GO)
            .comesPage("31522-12a.html")
            .waitsPage("31522-13a.html")
            .busyPage("31522-14a.html")
            .build();
    private static final Visit KATENAR_WITH_A_TEST = Visit.builder()
            .visitor(KATENAR_A)
            .greeting(NpcStringId.S1_DID_YOU_WAIT_FOR_LONG)
            .missed(NpcStringId.HMM_WHERE_DID_MY_FRIEND_GO)
            .comesPage("31522-09b.html")
            .waitsPage("31522-10b.html")
            .busyPage("31522-11b.html")
            .build();
    private static final Visit KATENAR_FOR_THE_JEWEL = Visit.builder()
            .visitor(KATENAR_B)
            .greeting(NpcStringId.DID_YOU_BRING_WHAT_I_ASKED_S1)
            .missed(NpcStringId.HMM_WHERE_DID_MY_FRIEND_GO)
            .comesPage("31522-14b.html")
            .waitsPage("31522-15b.html")
            .busyPage("31522-15bz.html")
            .build();
    private static final Visit HARKILGAMED_IN_NEED = Visit.builder()
            .visitor(HARKILGAMED)
            .greeting(NpcStringId.HMM_IS_SOMEONE_APPROACHING)
            .missed(NpcStringId.GRAAAH_WE_RE_BEING_ATTACKED)
            .comesPage("32238-02.html")
            .waitsPage("32238-03.html")
            .busyPage("32238-04z.html")
            .build();
    private static final Visit HARKILGAMED_WITH_THE_STORY = Visit.builder()
            .visitor(HARKILGAMED_A)
            .greeting(NpcStringId.S1_HAS_EVERYTHING_BEEN_FOUND)
            .missed(NpcStringId.GRAAAH_WE_RE_BEING_ATTACKED)
            .comesPage("32238-06.html")
            .waitsPage("32238-07.html")
            .busyPage("32238-08.html")
            .build();

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final ScriptState<Appointment> appointments = ScriptState.of(Appointment.class, Appointment::new);

    /**
     * Somebody the wizard or the rock brings for one player.
     *
     * @param greeting with a place for the name of the player, or without one
     * @param missed what they say when the player has not come to them
     */
    @Builder(toBuilder = true)
    private record Visit(
            int visitor,
            NpcStringId greeting,
            NpcStringId missed,
            String comesPage,
            String waitsPage,
            String busyPage) {}

    @RequiredArgsConstructor
    private static final class Meeting {
        private final Visit visit;
        private final CalledNpc visitor = new CalledNpc();

        /** The player has spoken to the visitor: the next one may call theirs. */
        private boolean begun;
    }

    /** The visitor and who has brought them, the wizard or the rock, know of the same meeting. */
    private static final class Appointment {
        /** {@code null} while nobody was called. */
        private Meeting meeting;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 236).items(SHINING_MEDALLION, BLOOD_JEWEL, BLACK_ECHO_CRYSTAL);

        quest.start(HIERARCH_KEKROPUS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32138-01z.html")
                .requires(player -> player.getRace() == Race.KAMAEL, "32138-01y.html")
                .requires(player -> items.has(player, STAR_OF_DESTINY), "32138-01x.html")
                .offer("32138-01.htm")
                .pages("32138-02.html", "32138-03.htm")
                .accept("32138-04.htm");
        quest.talk(HIERARCH_KEKROPUS).atStep(MEET_THE_WIZARD).open("32138-05.html");
        registerTheWizard(quest);
        registerTheFavor(quest);
        registerTheWait(quest);
        registerTheJewel(quest);
        registerHarkilgamed(quest);

        quest.talk(HIERARCH_KEKROPUS).atStep(RETURN_TO_KEKROPUS).open("32138-06.html");
        quest.link(
                        HIERARCH_KEKROPUS,
                        "32138-07.html",
                        "32138-08.html",
                        "32138-09.html",
                        "32138-10.html",
                        "32138-11.html")
                .atStep(RETURN_TO_KEKROPUS)
                .open();
        quest.link(HIERARCH_KEKROPUS, "32138-12.html")
                .atStep(RETURN_TO_KEKROPUS)
                .run(click -> advance(click, GO_TO_THE_GARDEN, "32138-12.html"));
        quest.talk(HIERARCH_KEKROPUS).atStep(GO_TO_THE_GARDEN, MEET_RODENPICULA).open("32138-13.html");
        registerTheGarden(quest);
        on.npc(RODENPICULA).link("32237-18.html", click -> {
            // The way out, told on the page of the reward.
            if (quests.of(click.player(), getClass()).isCompleted()) {
                click.open("32237-18.html");
            }
        });
    }

    private void registerTheWizard(QuestRegistration quest) {
        quest.talk(MYSTERIOU_WIZARD).atStep(MEET_THE_WIZARD).open("31522-01.html");
        quest.link(MYSTERIOU_WIZARD, "31522-02.html", "31522-03.html", "31522-04a.html", "31522-04b.html")
                .atStep(MEET_THE_WIZARD)
                .open();
        quest.link(MYSTERIOU_WIZARD, "31522-05a.html")
                .atStep(MEET_THE_WIZARD)
                .run(click -> advance(click, FIND_THE_CRYSTAL, "31522-05a.html"));
        quest.link(MYSTERIOU_WIZARD, "31522-05b.html")
                .atStep(MEET_THE_WIZARD)
                .run(click -> advance(click, WAIT, "31522-05b.html"));
    }

    private void registerTheFavor(QuestRegistration quest) {
        // Also at the next step: who has lost the crystal goes back to the hunt.
        quest.kill(NEEDLE_STAKATO_DRONE)
                .atStep(FIND_THE_CRYSTAL, BRING_THE_CRYSTAL)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), BLACK_ECHO_CRYSTAL, 1, 1, CRYSTAL_CHANCE)
                            && kill.progress().isAtStep(FIND_THE_CRYSTAL)) {
                        kill.progress().advanceQuietlyTo(BRING_THE_CRYSTAL);
                    }
                });
        quest.talk(MYSTERIOU_WIZARD)
                .atStep(FIND_THE_CRYSTAL, BRING_THE_CRYSTAL)
                .run(talk ->
                        talk.open(items.has(talk.player(), BLACK_ECHO_CRYSTAL) ? "31522-07a.html" : "31522-06a.html"));
        quest.link(MYSTERIOU_WIZARD, "31522-08a.html")
                .atStep(FIND_THE_CRYSTAL, BRING_THE_CRYSTAL)
                .open();
        quest.link(MYSTERIOU_WIZARD, "31522-09a.html")
                .atStep(FIND_THE_CRYSTAL, BRING_THE_CRYSTAL)
                .run(click -> {
                    if (items.has(click.player(), BLACK_ECHO_CRYSTAL)) {
                        items.takeAll(click.player(), BLACK_ECHO_CRYSTAL);
                        advance(click, MEET_KATENAR, "31522-09a.html");
                    }
                });
        quest.talk(MYSTERIOU_WIZARD).atStep(MEET_KATENAR).open("31522-10a.html");
        quest.link(MYSTERIOU_WIZARD, "31522-11a.html").atStep(MEET_KATENAR).open();
        quest.link(MYSTERIOU_WIZARD, KATENAR_WITH_AN_ANSWER.comesPage())
                .atStep(MEET_KATENAR)
                .run(click -> call(click, KATENAR_WITH_AN_ANSWER, beside(click.player())));

        quest.talk(KATENAR).atStep(MEET_KATENAR).run(talk -> meet(talk, "32235-01a.html", "32235-01z.html"));
        quest.link(
                        KATENAR,
                        "32235-02a.html",
                        "32235-03a.html",
                        "32235-04a.html",
                        "32235-05a.html",
                        "32235-06a.html",
                        "32235-08a.html")
                .atStep(MEET_KATENAR)
                .open();
        quest.link(KATENAR, "32235-09a.html").atStep(MEET_KATENAR).run(click -> {
            if (hasCalled(click.player(), click.npc())) {
                advance(click, FIND_HARKILGAMED, "32235-09a.html");
            }
        });
        quest.talk(KATENAR).atStep(FIND_HARKILGAMED).open("32235-09z.html");
        quest.link(KATENAR, "KEITNAR_DESPAWN")
                .atStep(FIND_HARKILGAMED)
                .run(click -> dismiss(click, NpcStringId.BEST_OF_LUCK_WITH_YOUR_FUTURE_ENDEAVOURS));
        quest.talk(MYSTERIOU_WIZARD).atStep(FIND_HARKILGAMED).open("31522-15a.html");
    }

    private void registerTheWait(QuestRegistration quest) {
        quest.talk(MYSTERIOU_WIZARD).atStep(WAIT).run(talk -> {
            if (talk.progress().get(ASKED_TO_WAIT_LONGER) == 0) {
                talk.progress().set(ASKED_TO_WAIT_LONGER, 1);
                talk.open("31522-06b.html");
            } else {
                talk.progress().advanceTo(MEET_KATENAR_AFTER_THE_WAIT);
                talk.open("31522-07b.html");
            }
        });
        quest.talk(MYSTERIOU_WIZARD).atStep(MEET_KATENAR_AFTER_THE_WAIT).open("31522-08b.html");
        quest.link(MYSTERIOU_WIZARD, KATENAR_WITH_A_TEST.comesPage())
                .atStep(MEET_KATENAR_AFTER_THE_WAIT)
                .run(click -> call(click, KATENAR_WITH_A_TEST, beside(click.player())));

        quest.talk(KATENAR_A)
                .atStep(MEET_KATENAR_AFTER_THE_WAIT)
                .run(talk -> meet(talk, "32332-01b.html", "32332-01z.html"));
        quest.link(KATENAR_A, "32332-02b.html", "32332-03b.html", "32332-04b.html")
                .atStep(MEET_KATENAR_AFTER_THE_WAIT)
                .open();
        quest.link(KATENAR_A, "32332-05b.html")
                .atStep(MEET_KATENAR_AFTER_THE_WAIT)
                .run(click -> {
                    if (hasCalled(click.player(), click.npc())) {
                        advance(click, FIND_THE_JEWEL, "32332-05b.html");
                    }
                });
        quest.talk(KATENAR_A).atStep(FIND_THE_JEWEL).open("32332-05z.html");
        quest.link(KATENAR_A, "KEITNAR_A_DESPAWN")
                .atStep(FIND_THE_JEWEL, SHOW_THE_JEWEL)
                .run(click -> dismiss(click, NpcStringId.BEST_OF_LUCK_WITH_YOUR_FUTURE_ENDEAVOURS));
    }

    private void registerTheJewel(QuestRegistration quest) {
        // Also at the next step: who has lost the jewel goes back to the hunt.
        quest.kill(VAMPIRE_WIZARD, VAMPIRE_WIZARD_A)
                .atStep(FIND_THE_JEWEL, SHOW_THE_JEWEL)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), BLOOD_JEWEL, 1, 1, JEWEL_CHANCE)
                            && kill.progress().isAtStep(FIND_THE_JEWEL)) {
                        kill.progress().advanceQuietlyTo(SHOW_THE_JEWEL);
                    }
                });
        quest.talk(MYSTERIOU_WIZARD)
                .atStep(FIND_THE_JEWEL, SHOW_THE_JEWEL)
                .run(talk -> talk.open(items.has(talk.player(), BLOOD_JEWEL) ? "31522-13b.html" : "31522-12b.html"));
        quest.link(MYSTERIOU_WIZARD, KATENAR_FOR_THE_JEWEL.comesPage())
                .atStep(SHOW_THE_JEWEL)
                .run(click -> {
                    if (items.has(click.player(), BLOOD_JEWEL)) {
                        call(click, KATENAR_FOR_THE_JEWEL, beside(click.player()));
                    }
                });
        // Whoever has a jewel may go on, not only who has called him: he has the same answer for both.
        quest.talk(KATENAR_B).atStep(SHOW_THE_JEWEL).run(talk -> {
            if (items.has(talk.player(), BLOOD_JEWEL)) {
                talk.progress().advanceTo(TAKE_THE_JEWEL_TO_KURSTIN);
                meet(talk, "32333-06bz.html", "32333-06b.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.talk(KATENAR_B).atStep(TAKE_THE_JEWEL_TO_KURSTIN).open("32333-06b.html");
        quest.link(KATENAR_B, "KEITNAR_B_DESPAWN")
                .atStep(TAKE_THE_JEWEL_TO_KURSTIN)
                .run(click -> dismiss(click, NpcStringId.BEST_OF_LUCK_WITH_YOUR_FUTURE_ENDEAVOURS));
        quest.talk(MYSTERIOU_WIZARD).atStep(TAKE_THE_JEWEL_TO_KURSTIN).open("31522-16b.html");

        quest.talk(KURSTIN)
                .atStep(TAKE_THE_JEWEL_TO_KURSTIN)
                .run(talk -> talk.open(isJewelHandedOver(talk.progress()) ? "31387-04.html" : "31387-01.html"));
        quest.link(KURSTIN, "31387-02.html", "31387-04.html", "31387-06.html", "31387-07.html")
                .atStep(TAKE_THE_JEWEL_TO_KURSTIN)
                .open();
        quest.link(KURSTIN, "31387-03.html").atStep(TAKE_THE_JEWEL_TO_KURSTIN).run(click -> {
            items.takeAll(click.player(), BLOOD_JEWEL);
            click.progress().set(JEWEL_HANDED_OVER, 1);
            click.open("31387-03.html");
        });
        quest.link(KURSTIN, "31387-05a.html")
                .atStep(TAKE_THE_JEWEL_TO_KURSTIN)
                .run(click -> click.open(
                        quests.of(click.player(), Q00025_HidingBehindTheTruth.class)
                                        .isCompleted()
                                ? "31387-05a.html"
                                : "31387-05b.html"));
        quest.link(KURSTIN, "31387-08.html")
                .atStep(TAKE_THE_JEWEL_TO_KURSTIN, FIND_HARKILGAMED_BY_THE_NOTE)
                .open();
        quest.link(KURSTIN, "31387-10.html")
                .atStep(TAKE_THE_JEWEL_TO_KURSTIN, FIND_HARKILGAMED_BY_THE_NOTE)
                .run(click -> {
                    if (click.progress().isAtStep(FIND_HARKILGAMED_BY_THE_NOTE)) {
                        click.open("31387-10.html");
                    } else if (isJewelHandedOver(click.progress())) {
                        advance(click, FIND_HARKILGAMED_BY_THE_NOTE, "31387-10.html");
                    }
                });
        quest.talk(KURSTIN).atStep(FIND_HARKILGAMED_BY_THE_NOTE).open("31387-11.html");
    }

    private void registerHarkilgamed(QuestRegistration quest) {
        quest.talk(ROCK).atStep(FIND_HARKILGAMED, FIND_HARKILGAMED_BY_THE_NOTE).open("32238-01.html");
        quest.link(ROCK, HARKILGAMED_IN_NEED.comesPage())
                .atStep(FIND_HARKILGAMED, FIND_HARKILGAMED_BY_THE_NOTE)
                .run(click -> call(click, HARKILGAMED_IN_NEED, SHADOW_OF_THE_ROCK));
        quest.talk(HARKILGAMED)
                .atStep(FIND_HARKILGAMED, FIND_HARKILGAMED_BY_THE_NOTE)
                .run(talk -> meet(talk, "32236-01.html", "32236-02.html"));
        quest.link(HARKILGAMED, "32236-03.html", "32236-04.html", "32236-05.html", "32236-06.html")
                .atStep(FIND_HARKILGAMED, FIND_HARKILGAMED_BY_THE_NOTE)
                .open();
        quest.link(HARKILGAMED, "32236-07.html")
                .atStep(FIND_HARKILGAMED, FIND_HARKILGAMED_BY_THE_NOTE)
                .run(click -> {
                    if (hasCalled(click.player(), click.npc())) {
                        advance(click, HELP_HARKILGAMED, "32236-07.html");
                    }
                });
        quest.link(HARKILGAMED, "HARKILGAMED_DESPAWN")
                .atStep(HELP_HARKILGAMED)
                .run(click -> dismiss(click, NpcStringId.IN_THAT_CASE_I_WISH_YOU_GOOD_LUCK));
        quest.talk(HARKILGAMED).atStep(HELP_HARKILGAMED).open("32236-07z.html");
        quest.talk(HARKILGAMED).atStep(RETURN_TO_HARKILGAMED).open("32236-08z.html");

        quest.talk(ROCK).atStep(HELP_HARKILGAMED).open("32238-04.html");
        quest.kill(
                        SHOUT_OF_SPLENDOR,
                        ALLIANCE_OF_SPLENDOR,
                        ALLIANCE_OF_SPLENDOR_1,
                        SIGNET_OF_SPLENDOR,
                        CROWN_OF_SPLENDOR,
                        FANG_OF_SPLENDOR,
                        FANG_OF_SPLENDOR_1,
                        WAILINGOF_SPLENDOR,
                        WAILINGOF_SPLENDOR_1)
                .atStep(HELP_HARKILGAMED)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), SHINING_MEDALLION, 1, MEDALLIONS, MEDALLION_CHANCE)) {
                        kill.progress().advanceQuietlyTo(RETURN_TO_HARKILGAMED);
                    }
                });

        quest.talk(ROCK).atStep(RETURN_TO_HARKILGAMED).open("32238-05.html");
        quest.link(ROCK, HARKILGAMED_WITH_THE_STORY.comesPage())
                .atStep(RETURN_TO_HARKILGAMED)
                .run(click -> call(click, HARKILGAMED_WITH_THE_STORY, SHADOW_OF_THE_ROCK));
        quest.talk(HARKILGAMED_A)
                .atStep(RETURN_TO_HARKILGAMED)
                .run(talk -> meet(talk, "32334-08.html", "32334-09.html"));
        quest.link(
                        HARKILGAMED_A,
                        "32334-10.html",
                        "32334-11.html",
                        "32334-12.html",
                        "32334-13.html",
                        "32334-14.html",
                        "32334-15.html",
                        "32334-16.html")
                .atStep(RETURN_TO_HARKILGAMED)
                .open();
        quest.link(HARKILGAMED_A, "32334-17.html").atStep(RETURN_TO_HARKILGAMED).run(click -> {
            if (hasCalled(click.player(), click.npc())) {
                items.takeAll(click.player(), SHINING_MEDALLION);
                advance(click, RETURN_TO_KEKROPUS, "32334-17.html");
            }
        });
        quest.link(HARKILGAMED_A, "HARKILGAMED_A_DESPAWN")
                .atStep(RETURN_TO_KEKROPUS)
                .run(click -> dismiss(click, NpcStringId.SAFE_TRAVELS));
        quest.talk(HARKILGAMED_A).atStep(RETURN_TO_KEKROPUS).open("32334-18.html");
        quest.talk(ROCK).atStep(RETURN_TO_KEKROPUS).open("32238-09.html");
    }

    private void registerTheGarden(QuestRegistration quest) {
        // The zone behind the link of this page is a script of its own, which leads to the next step.
        quest.talk(VICE_HIERARCH_MAO)
                .atStep(
                        GO_TO_THE_GARDEN,
                        MEET_RODENPICULA,
                        MEET_MOTHER_NORNIL,
                        ASK_FOR_THE_APPROVAL,
                        BRING_THE_APPROVAL,
                        RETURN_TO_RODENPICULA)
                .open("32190-01.html");

        quest.talk(RODENPICULA).atStep(GO_TO_THE_GARDEN, MEET_RODENPICULA).open("32237-01.html");
        quest.link(
                        RODENPICULA,
                        "32237-02.html",
                        "32237-03.html",
                        "32237-04.html",
                        "32237-05.html",
                        "32237-06.html",
                        "32237-07.html",
                        "32237-08.html",
                        "32237-10.html")
                .atStep(GO_TO_THE_GARDEN, MEET_RODENPICULA)
                .open();
        quest.link(RODENPICULA, "32237-11.html")
                .atStep(GO_TO_THE_GARDEN, MEET_RODENPICULA)
                .run(click -> advance(click, MEET_MOTHER_NORNIL, "32237-11.html"));
        quest.talk(RODENPICULA).atStep(MEET_MOTHER_NORNIL).open("32237-11a.html");
        quest.talk(RODENPICULA).atStep(ASK_FOR_THE_APPROVAL).open("32237-12.html");
        quest.link(RODENPICULA, "32237-13.html")
                .atStep(ASK_FOR_THE_APPROVAL)
                .run(click -> advance(click, BRING_THE_APPROVAL, "32237-13.html"));
        quest.talk(RODENPICULA).atStep(BRING_THE_APPROVAL).open("32237-14.html");
        quest.talk(RODENPICULA).atStep(RETURN_TO_RODENPICULA).open("32237-15.html");
        quest.link(RODENPICULA, "32237-16.html").atStep(RETURN_TO_RODENPICULA).open();
        quest.link(RODENPICULA, "32237-17.html").atStep(RETURN_TO_RODENPICULA).run(click -> {
            if (items.take(click.player(), STAR_OF_DESTINY, 1)) {
                items.give(click.player(), SCROLL_ENCHANT_WEAPON_A_GRADE, 1);
                click.progress().finish();
                click.open("32237-17.html");
            }
        });

        quest.talk(MOTHER_NORNIL).atStep(GO_TO_THE_GARDEN, MEET_RODENPICULA).open("32239-01.html");
        quest.talk(MOTHER_NORNIL).atStep(MEET_MOTHER_NORNIL).open("32239-02.html");
        quest.link(MOTHER_NORNIL, "32239-03.html").atStep(MEET_MOTHER_NORNIL).open();
        quest.link(MOTHER_NORNIL, "32239-04.html")
                .atStep(MEET_MOTHER_NORNIL)
                .run(click -> advance(click, ASK_FOR_THE_APPROVAL, "32239-04.html"));
        quest.talk(MOTHER_NORNIL).atStep(ASK_FOR_THE_APPROVAL).open("32239-05.html");
        quest.talk(MOTHER_NORNIL).atStep(BRING_THE_APPROVAL).open("32239-06.html");
        quest.link(MOTHER_NORNIL, "32239-07.html").atStep(BRING_THE_APPROVAL).open();
        quest.link(MOTHER_NORNIL, "32239-08.html")
                .atStep(BRING_THE_APPROVAL)
                .run(click -> advance(click, RETURN_TO_RODENPICULA, "32239-08.html"));
        quest.talk(MOTHER_NORNIL).atStep(RETURN_TO_RODENPICULA).open("32239-09.html");
    }

    /** For the script of Nornil's Garden, which has no instance of this one. */
    public static boolean isExpectedInTheGarden(Quests quests, Player player) {
        return quests.of(player, Q00236_SeedsOfChaos.class)
                .isAtStep(
                        GO_TO_THE_GARDEN,
                        MEET_RODENPICULA,
                        MEET_MOTHER_NORNIL,
                        ASK_FOR_THE_APPROVAL,
                        BRING_THE_APPROVAL,
                        RETURN_TO_RODENPICULA);
    }

    /** As {@link #isExpectedInTheGarden}; who comes back to the garden goes on where they left off. */
    public static void enterTheGarden(Quests quests, Player player) {
        final QuestProgress progress = quests.of(player, Q00236_SeedsOfChaos.class);
        if (progress.isAtStep(GO_TO_THE_GARDEN)) {
            progress.advanceTo(MEET_RODENPICULA);
        }
    }

    private static boolean isJewelHandedOver(QuestProgress progress) {
        return progress.get(JEWEL_HANDED_OVER) != 0;
    }

    private static Location beside(Player player) {
        return new Location(player.getX() + 10, player.getY() + 10, player.getZ(), 10);
    }

    private static void advance(QuestClick click, int step, String page) {
        click.progress().advanceTo(step);
        click.open(page);
    }

    private void call(QuestClick click, Visit visit, Location place) {
        final Player player = click.player();
        final Appointment host = appointments.of(click.npc());
        if ((host.meeting != null) && host.meeting.visitor.isThere()) {
            if (host.meeting.visitor.isCalledBy(player) && host.meeting.visit.equals(visit)) {
                click.open(visit.waitsPage());
                return;
            }
            if (!host.meeting.begun) {
                click.open(visit.busyPage());
                return;
            }
        }

        final Npc visitor = spawns.spawn(visit.visitor(), place);
        final Meeting meeting = new Meeting(visit);
        meeting.visitor.set(visitor, player);
        host.meeting = meeting;
        appointments.of(visitor).meeting = meeting;
        timers.with(visitor).after(STAY_OF_A_VISITOR, () -> {
            if (!meeting.begun) {
                speech.say(visitor, visit.missed());
            }
            spawns.despawn(visitor);
        });
        if (visit.greeting().hasParameters()) {
            speech.say(visitor, visit.greeting(), player.getAppearance().getVisibleName());
        } else {
            speech.say(visitor, visit.greeting());
        }
        click.open(visit.comesPage());
    }

    private void meet(QuestTalk talk, String page, String pageForOthers) {
        if (hasCalled(talk.player(), talk.npc())) {
            appointments.of(talk.npc()).meeting.begun = true;
            talk.open(page);
        } else {
            talk.open(pageForOthers);
        }
    }

    private boolean hasCalled(Player player, Npc visitor) {
        final Meeting meeting = appointments.of(visitor).meeting;
        return (meeting != null) && meeting.visitor.isCalledBy(player);
    }

    private void dismiss(QuestClick click, NpcStringId farewell) {
        if (hasCalled(click.player(), click.npc())) {
            speech.say(click.npc(), farewell);
            spawns.despawn(click.npc());
        }
    }
}
