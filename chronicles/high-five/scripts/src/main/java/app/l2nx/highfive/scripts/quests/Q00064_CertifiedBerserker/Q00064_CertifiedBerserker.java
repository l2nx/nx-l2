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
package app.l2nx.highfive.scripts.quests.Q00064_CertifiedBerserker;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Certified Berserker (64)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00064_CertifiedBerserker implements Script {
    // NPCs
    private static final int MASTER_ENTIENS = 32200;
    private static final int MASTER_ORKURUS = 32207;
    private static final int MASTER_TENAIN = 32215;
    private static final int CARAVANER_GORT = 32252;
    private static final int HARKILGAMED = 32253;

    // Items
    private static final int BREKA_ORC_HEAD = 9754;
    private static final int MESSAGE_PLATE = 9755;
    private static final int REPORT_EAST = 9756;
    private static final int REPORT_NORTH = 9757;
    private static final int HARKILGAMEDS_LETTER = 9758;
    private static final int TENAINS_RECOMMENDATION = 9759;

    // Reward
    private static final int DIMENSIONAL_DIAMOND = 7562;
    private static final int ORKURUS_RECOMMENDATION = 9760;

    // Monster
    private static final int DEAD_SEEKER = 20202;
    private static final int MARSH_STAKATO_DRONE = 20234;
    private static final int BREKA_ORC = 20267;
    private static final int BREKA_ORC_ARCHER = 20268;
    private static final int BREKA_ORC_SHAMAN = 20269;
    private static final int BREKA_ORC_OVERLORD = 20270;
    private static final int BREKA_ORC_WARRIOR = 20271;
    private static final int ROAD_SCAVENGER = 20551;

    // Quest Monster
    private static final int DIVINE_EMISSARY = 27323;

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final int HEADS_NEEDED = 20;
    private static final double PLATE_CHANCE = 0.2;
    private static final double REPORT_CHANCE = 0.2;
    private static final int PERCENT_OF_A_RESCUE = 20;
    private static final Duration STAY_OF_HARKILGAMED = Duration.ofMinutes(1);

    private static final int MEET_TENAIN = 1;
    private static final int KILL_BREKA_ORCS = 2;
    private static final int BRING_THE_HEADS = 3;
    private static final int FOLLOW_THE_TRANSPORT = 4;
    private static final int FIND_THE_PLATE = 5;
    private static final int RETURN_TO_GORT = 6;
    private static final int LET_THE_PLATE_BE_DECODED = 7;
    private static final int MEET_ENTIENS = 8;
    private static final int STOP_THE_LEAKS = 9;
    private static final int RETURN_TO_ENTIENS = 10;
    private static final int RETURN_TO_TENAIN = 11;
    private static final int SAVE_HARKILGAMED = 12;
    private static final int BRING_THE_LETTER = 13;
    private static final int COMPLETE_THE_TEST = 14;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final Speech speech;

    /** Who has saved a Harkilgamed. */
    private final ScriptState<CalledNpc> rescues = ScriptState.of(CalledNpc.class, CalledNpc::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 64)
                .items(
                        BREKA_ORC_HEAD,
                        MESSAGE_PLATE,
                        REPORT_EAST,
                        REPORT_NORTH,
                        HARKILGAMEDS_LETTER,
                        TENAINS_RECOMMENDATION);

        registerOrkurus(quest);
        registerTenain(quest);
        registerGort(quest);
        registerEntiens(quest);
        registerHarkilgamed(quest);
    }

    private void registerOrkurus(QuestRegistration quest) {
        quest.start(MASTER_ORKURUS)
                .requires(player -> player.getRace() == Race.KAMAEL, "32207-04.html")
                .requires(player -> player.getPlayerClass() == PlayerClass.TROOPER, "32207-03.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32207-02.html")
                .offer("32207-01.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(MASTER_ORKURUS).atStep(MEET_TENAIN).open("32207-07.html");
        quest.talk(MASTER_ORKURUS)
                .atStep(
                        KILL_BREKA_ORCS,
                        BRING_THE_HEADS,
                        FOLLOW_THE_TRANSPORT,
                        FIND_THE_PLATE,
                        RETURN_TO_GORT,
                        LET_THE_PLATE_BE_DECODED,
                        MEET_ENTIENS,
                        STOP_THE_LEAKS,
                        RETURN_TO_ENTIENS,
                        RETURN_TO_TENAIN,
                        SAVE_HARKILGAMED,
                        BRING_THE_LETTER)
                .open("32207-08.html");
        quest.talk(MASTER_ORKURUS).atStep(COMPLETE_THE_TEST).open("32207-09.html");
        quest.link(MASTER_ORKURUS, "32207-10.html").atStep(COMPLETE_THE_TEST).open();
        quest.link(MASTER_ORKURUS, "32207-11.html").atStep(COMPLETE_THE_TEST).run(this::reward);
        quest.talkAfterwards(MASTER_ORKURUS).open("32207-05.html");
    }

    private void registerTenain(QuestRegistration quest) {
        quest.talk(MASTER_TENAIN).atStep(MEET_TENAIN).open("32215-01.html");
        quest.link(MASTER_TENAIN, "32215-02.html")
                .atStep(MEET_TENAIN)
                .run(click -> advanceAndOpen(click, KILL_BREKA_ORCS, "32215-02.html"));
        quest.kill(BREKA_ORC, BREKA_ORC_ARCHER, BREKA_ORC_SHAMAN, BREKA_ORC_OVERLORD, BREKA_ORC_WARRIOR)
                .atStep(KILL_BREKA_ORCS, BRING_THE_HEADS)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), BREKA_ORC_HEAD, 1, HEADS_NEEDED)) {
                        kill.progress().advanceQuietlyTo(BRING_THE_HEADS);
                    }
                });
        quest.talk(MASTER_TENAIN).atStep(KILL_BREKA_ORCS, BRING_THE_HEADS).run(this::takeTheHeads);
        quest.talk(MASTER_TENAIN).atStep(FOLLOW_THE_TRANSPORT).open("32215-05.html");

        quest.talk(MASTER_TENAIN).atStep(LET_THE_PLATE_BE_DECODED).open("32215-06.html");
        quest.link(MASTER_TENAIN, "32215-07.html", "32215-08.html", "32215-09.html")
                .atStep(LET_THE_PLATE_BE_DECODED)
                .open();
        quest.link(MASTER_TENAIN, "32215-10.html")
                .atStep(LET_THE_PLATE_BE_DECODED)
                .run(click -> {
                    items.takeAll(click.player(), MESSAGE_PLATE);
                    advanceAndOpen(click, MEET_ENTIENS, "32215-10.html");
                });
        quest.talk(MASTER_TENAIN).atStep(MEET_ENTIENS).open("32215-11.html");

        quest.talk(MASTER_TENAIN).atStep(RETURN_TO_TENAIN).run(talk -> {
            talk.progress().advanceTo(SAVE_HARKILGAMED);
            talk.open("32215-12.html");
        });
        quest.talk(MASTER_TENAIN).atStep(SAVE_HARKILGAMED).open("32215-13.html");
        quest.talk(MASTER_TENAIN).atStep(BRING_THE_LETTER).open("32215-14.html");
        quest.link(MASTER_TENAIN, "32215-15.html").atStep(BRING_THE_LETTER).run(click -> {
            items.takeAll(click.player(), HARKILGAMEDS_LETTER);
            items.give(click.player(), TENAINS_RECOMMENDATION, 1);
            advanceAndOpen(click, COMPLETE_THE_TEST, "32215-15.html");
        });
        quest.talk(MASTER_TENAIN).atStep(COMPLETE_THE_TEST).open("32215-16.html");
        quest.giveAgain(items, MASTER_TENAIN, TENAINS_RECOMMENDATION, COMPLETE_THE_TEST);
    }

    private void registerGort(QuestRegistration quest) {
        quest.talk(CARAVANER_GORT).atStep(FOLLOW_THE_TRANSPORT).open("32252-01.html");
        quest.link(CARAVANER_GORT, "32252-02.html")
                .atStep(FOLLOW_THE_TRANSPORT)
                .run(click -> advanceAndOpen(click, FIND_THE_PLATE, "32252-02.html"));
        quest.kill(ROAD_SCAVENGER)
                .atStep(FIND_THE_PLATE, RETURN_TO_GORT)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), MESSAGE_PLATE, 1, 1, PLATE_CHANCE)) {
                        kill.progress().advanceQuietlyTo(RETURN_TO_GORT);
                    }
                });
        quest.talk(CARAVANER_GORT).atStep(FIND_THE_PLATE, RETURN_TO_GORT).run(this::showThePlate);
        quest.talk(CARAVANER_GORT).atStep(LET_THE_PLATE_BE_DECODED).open("32252-05.html");
    }

    private void registerEntiens(QuestRegistration quest) {
        quest.talk(MASTER_ENTIENS).atStep(MEET_ENTIENS).run(this::hearOfTheThieves);
        quest.kill(DEAD_SEEKER)
                .atStep(STOP_THE_LEAKS, RETURN_TO_ENTIENS)
                .byKiller()
                .run(kill -> catchAThief(kill, REPORT_EAST));
        quest.kill(MARSH_STAKATO_DRONE)
                .atStep(STOP_THE_LEAKS, RETURN_TO_ENTIENS)
                .byKiller()
                .run(kill -> catchAThief(kill, REPORT_NORTH));
        quest.talk(MASTER_ENTIENS).atStep(STOP_THE_LEAKS, RETURN_TO_ENTIENS).run(this::takeTheReports);
        quest.talk(MASTER_ENTIENS).atStep(RETURN_TO_TENAIN).open("32200-04.html");
    }

    private void registerHarkilgamed(QuestRegistration quest) {
        quest.kill(DIVINE_EMISSARY).atStep(SAVE_HARKILGAMED).byKiller().run(this::rescue);
        quest.talk(HARKILGAMED).atStep(SAVE_HARKILGAMED).run(talk -> talkToTheSaved(talk, "32253-01.html"));
        quest.link(HARKILGAMED, "32253-02.html").atStep(SAVE_HARKILGAMED).run(this::takeTheLetter);
        quest.talk(HARKILGAMED).atStep(BRING_THE_LETTER).run(talk -> talkToTheSaved(talk, "32253-03.html"));
    }

    private static void advanceAndOpen(QuestClick click, int step, String page) {
        click.progress().advanceTo(step);
        click.open(page);
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        if (SecondClassDiamonds.areDueTo(player)) {
            items.give(player, DIMENSIONAL_DIAMOND, 48);
            SecondClassDiamonds.given(player);
            click.open("32207-06.htm");
        } else {
            click.open("32207-06a.htm");
        }
    }

    private void takeTheHeads(QuestTalk talk) {
        if (items.count(talk.player(), BREKA_ORC_HEAD) < HEADS_NEEDED) {
            talk.open("32215-03.html");
            return;
        }

        items.takeAll(talk.player(), BREKA_ORC_HEAD);
        talk.progress().advanceTo(FOLLOW_THE_TRANSPORT);
        talk.open("32215-04.html");
    }

    private void showThePlate(QuestTalk talk) {
        if (!items.has(talk.player(), MESSAGE_PLATE)) {
            talk.open("32252-03.html");
            return;
        }

        talk.progress().advanceTo(LET_THE_PLATE_BE_DECODED);
        talk.open("32252-04.html");
    }

    private void hearOfTheThieves(QuestTalk talk) {
        talk.progress().advanceTo(STOP_THE_LEAKS);
        Radar.mark(talk.player(), 27956, 106003, -3831);
        Radar.mark(talk.player(), 50568, 152408, -2656);
        talk.open("32200-01.html");
    }

    private void catchAThief(QuestKill kill, int report) {
        if (items.collectUntil(kill.player(), kill.npc(), report, 1, 1, REPORT_CHANCE, this::hasBothReports)) {
            kill.progress().advanceQuietlyTo(RETURN_TO_ENTIENS);
        }
    }

    private boolean hasBothReports(Player player) {
        return items.hasAll(player, REPORT_EAST, REPORT_NORTH);
    }

    private void takeTheReports(QuestTalk talk) {
        if (!hasBothReports(talk.player())) {
            talk.open("32200-02.html");
            return;
        }

        items.takeAll(talk.player(), REPORT_EAST, REPORT_NORTH);
        talk.progress().advanceTo(RETURN_TO_TENAIN);
        talk.open("32200-03.html");
    }

    private void rescue(QuestKill kill) {
        if (ClockBridge.random().nextInt(100) >= PERCENT_OF_A_RESCUE) {
            return;
        }

        final Player player = kill.player();
        final Npc harkilgamed = spawns.spawnNear(HARKILGAMED, kill.npc().getLocation());
        rescues.of(harkilgamed).set(harkilgamed, player);
        timers.with(harkilgamed).after(STAY_OF_HARKILGAMED, () -> spawns.despawn(harkilgamed));
        speech.say(
                harkilgamed,
                NpcStringId.S1_DID_YOU_COME_TO_HELP_ME,
                player.getAppearance().getVisibleName());
        quests.playMilestone(player);
    }

    private void talkToTheSaved(QuestTalk talk, String page) {
        if (rescues.of(talk.npc()).isCalledBy(talk.player())) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private void takeTheLetter(QuestClick click) {
        if (!rescues.of(click.npc()).isCalledBy(click.player())) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), HARKILGAMEDS_LETTER, 1);
        advanceAndOpen(click, BRING_THE_LETTER, "32253-02.html");
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        items.rewardAdena(player, 63_104);
        items.give(player, ORKURUS_RECOMMENDATION, 1);
        quests.rewardExperience(player, 349_006, 23_948);
        click.progress().finish();
        quests.celebrate(player);
        click.open("32207-11.html");
    }
}
