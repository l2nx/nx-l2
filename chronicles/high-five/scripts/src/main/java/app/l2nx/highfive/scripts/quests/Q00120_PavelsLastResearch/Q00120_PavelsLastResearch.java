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
package app.l2nx.highfive.scripts.quests.Q00120_PavelsLastResearch;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.scripts.quests.Q00114_ResurrectionOfAnOldManager.Q00114_ResurrectionOfAnOldManager;
import app.l2nx.highfive.scripts.quests.Riddle;
import app.l2nx.highfive.world.casting.Casting;
import java.util.Arrays;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Pavel's Last Research (120)
 * @author jurchiks
 */
@RequiredArgsConstructor
public final class Q00120_PavelsLastResearch implements Script {
    // NPCs
    private static final int ATLANTA = 32046;
    private static final int WENDY = 32047;
    private static final int YUMI = 32041;
    private static final int NORTH_WEATHERMASTER = 32042;
    private static final int EAST_WEATHERMASTER = 32043;
    private static final int WEST_WEATHERMASTER = 32044;
    private static final int DOCTOR_CHAOS_SECRET_BOOKSHELF = 32045;

    // Items
    private static final int FLOWER_OF_PAVEL = 8290;
    private static final int HEART_OF_ATLANTA = 8291;
    private static final int WENDYS_NECKLACE = 8292;
    private static final int LOCKUP_RESEARCH_REPORT = 8058;
    private static final int RESEARCH_REPORT = 8059;
    private static final int KEY_OF_ENIGMA = 8060;

    // Skills
    private static final SkillHolder QUEST_TRAP_POWER_SHOT = new SkillHolder(5073, 5);
    private static final SkillHolder NPC_DEFAULT = new SkillHolder(7000, 1);

    // Reward
    private static final int SEALED_PHOENIX_EARRING = 6324;

    // Misc
    private static final int MIN_LEVEL = 70;
    private static final String DRONE = "AmbSound.ed_drone_02";

    // Steps
    private static final int ANSWER_ATLANTA = 1;
    private static final int LOOK_FOR_THE_CHILD = 2;
    private static final int GO_TO_WENDY = 3;
    private static final int GO_TO_SUSPICIOUS_WENDY = 4;
    private static final int FIND_A_MEMENTO = 5;
    private static final int BRING_THE_FLOWER = 6;
    private static final int LET_WENDY_THINK = 7;
    private static final int ASK_ABOUT_CHAOS = 8;
    private static final int ASK_ABOUT_ETERNAL_SPRING = 9;
    private static final int ENTER_THE_NORTH_WING = 10;
    private static final int STOP_THE_PROTOTYPE = 11;
    private static final int REPORT_THE_NORTH_WING = 12;
    private static final int ASK_ABOUT_THE_EAST_WING = 13;
    private static final int FIND_THE_LOCKED_BOOK = 14;
    private static final int SHOW_THE_LOCKED_BOOK = 15;
    private static final int READ_THE_BOOK = 16;
    private static final int ENTER_THE_EAST_WING = 17;
    private static final int END_THE_DANGER = 18;
    private static final int REPORT_THE_EAST_WING = 19;
    private static final int ENTER_THE_WEST_WING = 20;
    private static final int STOP_THE_LAST_STUDY = 21;
    private static final int REPORT_THE_WEST_WING = 22;
    private static final int BRING_THE_HEART = 23;
    private static final int HEAR_THE_LAST_MESSAGE = 24;
    private static final int TELL_YUMI_THE_END = 25;

    /** Yumi knows of Atlanta already, though the player may as well have gone to Wendy without telling her. */
    private static final QuestCounter YUMI_KNOWS = QuestCounter.named("yumiKnows");

    private static final QuestCounter MESSAGE_HEARD = QuestCounter.named("messageHeard");

    private static final int KEYS = 3;
    private static final Riddle PASSWORD = new Riddle(QuestCounter.named("rightKeys"), KEYS);

    // What the player has done at the Weathermaster of the north wing
    private static final QuestCounter PROTOTYPE_FOUND = QuestCounter.named("prototypeFound");
    private static final QuestCounter NORTH_GOLEMS_CHECKED = QuestCounter.named("northGolemsChecked");
    private static final QuestCounter BUILDING_CHECKED = QuestCounter.named("buildingChecked");
    private static final QuestCounter ADMINISTRATORS_CHECKED = QuestCounter.named("administratorsChecked");

    // In the east wing
    private static final QuestCounter ENERGY_FLOW_FOUND = QuestCounter.named("energyFlowFound");
    private static final QuestCounter EAST_GOLEMS_CHECKED = QuestCounter.named("eastGolemsChecked");
    private static final QuestCounter OUTPUT_LOWERED = QuestCounter.named("outputLowered");
    private static final QuestCounter GUARD_SYSTEM_CHECKED = QuestCounter.named("guardSystemChecked");
    private static final QuestCounter WEST_PASSWORD_READ = QuestCounter.named("westPasswordRead");

    // In the west wing
    private static final QuestCounter WATER_CHECKED = QuestCounter.named("waterChecked");
    private static final QuestCounter FIRE_CHECKED = QuestCounter.named("fireChecked");
    private static final QuestCounter FIRE_CONTROLLED = QuestCounter.named("fireControlled");

    private static final Password NORTH_PASSWORD = Password.builder()
            .weathermaster(NORTH_WEATHERMASTER)
            .link("wm1")
            .askedAt(ENTER_THE_NORTH_WING)
            .opens(STOP_THE_PROTOTYPE)
            .firstKeys(List.of("a", "b", "c", "d", "l", "m", "n", "s", "t", "u"))
            .otherKeys(List.of("a", "b", "c", "d", "l", "m", "n", "s", "t", "u"))
            .answer(List.of("a", "t", "l"))
            .build();
    private static final Password EAST_PASSWORD = Password.builder()
            .weathermaster(EAST_WEATHERMASTER)
            .link("wm2")
            .askedAt(ENTER_THE_EAST_WING)
            .opens(END_THE_DANGER)
            .firstKeys(List.of("a", "b", "c", "d", "l", "m", "n", "v", "w", "x"))
            .otherKeys(List.of("a", "b", "c", "d", "l", "m", "n", "v", "w", "x"))
            .answer(List.of("w", "d", "l"))
            .build();
    private static final Password WEST_PASSWORD = Password.builder()
            .weathermaster(WEST_WEATHERMASTER)
            .link("wm3")
            .askedAt(ENTER_THE_WEST_WING)
            .opens(STOP_THE_LAST_STUDY)
            .firstKeys(List.of("a", "b", "c", "d", "l", "m", "n", "v", "w", "x"))
            .otherKeys(List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10"))
            .answer(List.of("n", "4", "5"))
            .sound("AmbSound.ac_percussion_02")
            .build();

    private final Quests quests;
    private final Items items;
    private final Casting casting;

    /** @param sound of a password accepted, {@code null} for none */
    @Builder(toBuilder = true)
    private record Password(
            int weathermaster,
            String link,
            int askedAt,
            int opens,
            List<String> firstKeys,
            List<String> otherKeys,
            List<String> answer,
            String sound) {
        String page(int number) {
            return weathermaster + "-0" + number + ".html";
        }

        List<String> keysOf(int place) {
            return place == 0 ? firstKeys : otherKeys;
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 120)
                .items(
                        FLOWER_OF_PAVEL,
                        HEART_OF_ATLANTA,
                        WENDYS_NECKLACE,
                        LOCKUP_RESEARCH_REPORT,
                        RESEARCH_REPORT,
                        KEY_OF_ENIGMA);

        registerTheStart(quest);
        registerTheMemoryOfWendy(quest);
        registerTheNorthWing(quest);
        registerTheLockedBook(quest);
        registerTheEastWing(quest);
        registerTheWestWing(quest);
        registerTheEnd(quest);
        on.npc(NORTH_WEATHERMASTER, EAST_WEATHERMASTER, WEST_WEATHERMASTER).skillSeen(this::answerTheSkill);
    }

    private void registerTheStart(QuestRegistration quest) {
        quest.start(ATLANTA)
                .requires(
                        player -> quests.of(player, Q00114_ResurrectionOfAnOldManager.class)
                                .isCompleted(),
                        "32046-02.htm")
                .offer("32046-01.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "32046-07.htm")
                .pages("32046-03.html", "32046-04.htm", "32046-05.html", "32046-06.html")
                .accept("quest_accept", click -> click.open("32046-08.htm"));
        quest.talk(ATLANTA).atStep(ANSWER_ATLANTA).open("32046-09.htm");
        quest.link(ATLANTA, "32046-10.html").atStep(ANSWER_ATLANTA).open();
        quest.link(ATLANTA, "32046-11.html")
                .atStep(ANSWER_ATLANTA)
                .run(click -> advanceAndOpen(click, LOOK_FOR_THE_CHILD, "32046-11.html"));
        quest.talk(ATLANTA)
                .atStep(LOOK_FOR_THE_CHILD, GO_TO_WENDY, GO_TO_SUSPICIOUS_WENDY)
                .open("32046-12.html");
        quest.talk(YUMI).atStep(LOOK_FOR_THE_CHILD).open("32041-01.html");
        quest.link(YUMI, "32041-02.html").atStep(LOOK_FOR_THE_CHILD).open();
        quest.link(YUMI, "32041-03.html").atStep(LOOK_FOR_THE_CHILD).run(click -> {
            click.progress().set(YUMI_KNOWS, 1);
            advanceAndOpen(click, GO_TO_WENDY, "32041-03.html");
        });
        quest.link(YUMI, "32041-05.html").atStep(LOOK_FOR_THE_CHILD).run(click -> {
            click.progress().set(YUMI_KNOWS, 1);
            advanceAndOpen(click, GO_TO_SUSPICIOUS_WENDY, "32041-05.html");
        });
        quest.talk(YUMI).atStep(GO_TO_WENDY).open("32041-04.html");
        quest.talk(YUMI).atStep(GO_TO_SUSPICIOUS_WENDY).open("32041-06.html");
    }

    private void registerTheMemoryOfWendy(QuestRegistration quest) {
        final int[] ofYumi = {GO_TO_WENDY, GO_TO_SUSPICIOUS_WENDY};
        quest.talk(WENDY).atStep(LOOK_FOR_THE_CHILD, ofYumi).open("32047-01.html");
        quest.link(WENDY, "32047-02.html", "32047-03.html", "32047-04.html", "32047-05.html")
                .atStep(LOOK_FOR_THE_CHILD, ofYumi)
                .open();
        quest.link(WENDY, "32047-06.html")
                .atStep(LOOK_FOR_THE_CHILD, ofYumi)
                .run(click -> advanceAndOpen(click, FIND_A_MEMENTO, "32047-06.html"));
        quest.talk(WENDY).atStep(FIND_A_MEMENTO).open("32047-07.html");

        quest.talk(ATLANTA).atStep(FIND_A_MEMENTO).open("32046-13.html");
        quest.link(ATLANTA, "32046-14.html").atStep(FIND_A_MEMENTO).open();
        quest.link(ATLANTA, "32046-15.html").atStep(FIND_A_MEMENTO).run(click -> {
            items.give(click.player(), FLOWER_OF_PAVEL, 1);
            advanceAndOpen(click, BRING_THE_FLOWER, "32046-15.html");
        });
        quest.talk(ATLANTA).atStep(BRING_THE_FLOWER).open("32046-16.html");
        quest.giveAgain(items, ATLANTA, FLOWER_OF_PAVEL, BRING_THE_FLOWER);

        quest.talk(WENDY).atStep(BRING_THE_FLOWER).run(talk -> openFor(talk, FLOWER_OF_PAVEL, "32047-08.html"));
        quest.link(WENDY, "32047-09.html")
                .atStep(BRING_THE_FLOWER)
                .run(click -> openFor(click, FLOWER_OF_PAVEL, "32047-09.html"));
        quest.link(WENDY, "32047-10.html")
                .atStep(BRING_THE_FLOWER)
                .run(click -> handOver(click, FLOWER_OF_PAVEL, LET_WENDY_THINK, "32047-10.html"));
        quest.talk(WENDY).atStep(LET_WENDY_THINK).open("32047-11.html");

        quest.talk(YUMI)
                .atStep(LET_WENDY_THINK)
                .run(talk -> talk.open(talk.progress().get(YUMI_KNOWS) == 0 ? "32041-08.html" : "32041-07.html"));
        quest.link(YUMI, "32041-09.html", "32041-10.html", "32041-11.html", "32041-12.html")
                .atStep(LET_WENDY_THINK)
                .open();
        quest.link(YUMI, "32041-13.html")
                .atStep(LET_WENDY_THINK)
                .run(click -> advanceAndOpen(click, ASK_ABOUT_CHAOS, "32041-13.html"));
        quest.talk(YUMI).atStep(ASK_ABOUT_CHAOS).open("32041-14.html");
        quest.talk(WENDY).atStep(ASK_ABOUT_CHAOS).open("32047-12.html");
        quest.link(WENDY, "32047-13.html", "32047-14.html")
                .atStep(ASK_ABOUT_CHAOS)
                .open();
        quest.link(WENDY, "32047-15.html")
                .atStep(ASK_ABOUT_CHAOS)
                .run(click -> advanceAndOpen(click, ASK_ABOUT_ETERNAL_SPRING, "32047-15.html"));
        quest.talk(WENDY).atStep(ASK_ABOUT_ETERNAL_SPRING).open("32047-16.html");
    }

    private void registerTheNorthWing(QuestRegistration quest) {
        quest.talk(ATLANTA).atStep(ASK_ABOUT_ETERNAL_SPRING).open("32046-17.html");
        quest.link(
                        ATLANTA,
                        "32046-18.html",
                        "32046-19.html",
                        "32046-20.html",
                        "32046-21.html",
                        "32046-22.html",
                        "32046-23.html",
                        "32046-24.html")
                .atStep(ASK_ABOUT_ETERNAL_SPRING)
                .open();
        quest.link(ATLANTA, "32046-25.html")
                .atStep(ASK_ABOUT_ETERNAL_SPRING)
                .run(click -> advanceAndOpen(click, ENTER_THE_NORTH_WING, "32046-25.html"));
        quest.talk(ATLANTA).atStep(ENTER_THE_NORTH_WING).open("32046-28.html");
        quest.link(ATLANTA, "32046-26.html", "32046-27.html", "32046-28.html")
                .atStep(ENTER_THE_NORTH_WING)
                .open();

        quest.talk(NORTH_WEATHERMASTER).atStep(ENTER_THE_NORTH_WING).run(talk -> {
            play(talk.player(), "AmbSound.cd_crystal_loop");
            talk.open("32042-01.html");
        });
        registerThePassword(quest, NORTH_PASSWORD);
        quest.talk(NORTH_WEATHERMASTER).atStep(STOP_THE_PROTOTYPE).run(talk -> {
            if (talk.progress().get(PROTOTYPE_FOUND) == 0) {
                talk.open("32042-06.html");
            } else {
                talk.open(menuOfTheNorth(talk.progress()));
            }
        });
        quest.link(NORTH_WEATHERMASTER, "32042-06.html", "32042-07.html", "32042-15.html")
                .atStep(STOP_THE_PROTOTYPE)
                .open();
        quest.link(NORTH_WEATHERMASTER, "32042-08.html")
                .atStep(STOP_THE_PROTOTYPE)
                .run(click -> {
                    play(click.player(), "AmbSound.dt_percussion_01");
                    noteAndOpen(click, PROTOTYPE_FOUND, "32042-08.html");
                });
        quest.link(NORTH_WEATHERMASTER, "wm1_return")
                .atStep(STOP_THE_PROTOTYPE)
                .run(click -> click.open(menuOfTheNorth(click.progress())));
        quest.link(NORTH_WEATHERMASTER, "32042-10.html")
                .atStep(STOP_THE_PROTOTYPE)
                .run(click -> noteAndOpen(click, NORTH_GOLEMS_CHECKED, "32042-10.html"));
        quest.link(NORTH_WEATHERMASTER, "32042-11.html")
                .atStep(STOP_THE_PROTOTYPE)
                .run(click -> noteAndOpen(click, BUILDING_CHECKED, "32042-11.html"));
        quest.link(NORTH_WEATHERMASTER, "32042-12.html")
                .atStep(STOP_THE_PROTOTYPE)
                .run(click -> noteAndOpen(click, ADMINISTRATORS_CHECKED, "32042-12.html"));
        quest.link(NORTH_WEATHERMASTER, "32042-14.html")
                .atStep(STOP_THE_PROTOTYPE)
                .run(click -> {
                    if (isNorthDone(click.progress())) {
                        advanceAndOpen(click, REPORT_THE_NORTH_WING, "32042-14.html");
                    } else {
                        click.openNothingHere();
                    }
                });
        quest.talk(NORTH_WEATHERMASTER).atStep(REPORT_THE_NORTH_WING).open("32042-14.html");

        quest.talk(ATLANTA).atStep(REPORT_THE_NORTH_WING).open("32046-29.html");
        quest.link(ATLANTA, "32046-30.html", "32046-31.html", "32046-32.html", "32046-33.html", "32046-34.html")
                .atStep(REPORT_THE_NORTH_WING)
                .open();
        quest.link(ATLANTA, "32046-35.html")
                .atStep(REPORT_THE_NORTH_WING)
                .run(click -> advanceAndOpen(click, ASK_ABOUT_THE_EAST_WING, "32046-35.html"));
        quest.talk(ATLANTA).atStep(ASK_ABOUT_THE_EAST_WING).open("32046-36.html");
    }

    private void registerTheLockedBook(QuestRegistration quest) {
        quest.talk(WENDY).atStep(ASK_ABOUT_THE_EAST_WING).open("32047-17.html");
        quest.link(WENDY, "32047-18.html").atStep(ASK_ABOUT_THE_EAST_WING).open();
        quest.link(WENDY, "32047-19.html")
                .atStep(ASK_ABOUT_THE_EAST_WING)
                .run(click -> advanceAndOpen(click, FIND_THE_LOCKED_BOOK, "32047-19.html"));
        quest.talk(WENDY).atStep(FIND_THE_LOCKED_BOOK).open("32047-20.html");

        quest.talk(DOCTOR_CHAOS_SECRET_BOOKSHELF).atStep(FIND_THE_LOCKED_BOOK).open("32045-01.html");
        quest.link(DOCTOR_CHAOS_SECRET_BOOKSHELF, "32045-02.html")
                .atStep(FIND_THE_LOCKED_BOOK)
                .run(click -> {
                    items.give(click.player(), LOCKUP_RESEARCH_REPORT, 1);
                    casting.cast(click.npc(), click.player(), QUEST_TRAP_POWER_SHOT);
                    advanceAndOpen(click, SHOW_THE_LOCKED_BOOK, "32045-02.html");
                });
        quest.talk(DOCTOR_CHAOS_SECRET_BOOKSHELF).atStep(SHOW_THE_LOCKED_BOOK).run(this::searchTheBookshelfAgain);

        quest.talk(WENDY)
                .atStep(SHOW_THE_LOCKED_BOOK)
                .run(talk -> openFor(talk, LOCKUP_RESEARCH_REPORT, "32047-21.html"));
        quest.talk(YUMI)
                .atStep(SHOW_THE_LOCKED_BOOK)
                .run(talk -> openFor(talk, LOCKUP_RESEARCH_REPORT, "32041-15.html"));
        quest.link(YUMI, "32041-16.html")
                .atStep(SHOW_THE_LOCKED_BOOK)
                .run(click -> openFor(click, LOCKUP_RESEARCH_REPORT, "32041-16.html"));
        quest.link(YUMI, "32041-17.html").atStep(SHOW_THE_LOCKED_BOOK).run(click -> {
            if (items.has(click.player(), LOCKUP_RESEARCH_REPORT)) {
                items.give(click.player(), KEY_OF_ENIGMA, 1);
                advanceAndOpen(click, READ_THE_BOOK, "32041-17.html");
            } else {
                click.openNothingHere();
            }
        });

        quest.talk(YUMI).atStep(READ_THE_BOOK).run(this::askWhatIsInTheBook);
        quest.link(YUMI, "32041-20.html").atStep(READ_THE_BOOK).run(click -> openForTheReader(click, "32041-20.html"));
        quest.link(YUMI, "pavel", "e=mc2").atStep(READ_THE_BOOK).run(click -> openForTheReader(click, "32041-21.html"));
        quest.link(YUMI, "wdl").atStep(READ_THE_BOOK).run(click -> openForTheReader(click, "32041-22.html"));
        quest.link(YUMI, "32041-23.html").atStep(READ_THE_BOOK).run(click -> {
            if (items.has(click.player(), RESEARCH_REPORT)) {
                handOver(click, KEY_OF_ENIGMA, ENTER_THE_EAST_WING, "32041-23.html");
            } else {
                click.openNothingHere();
            }
        });
        quest.talk(YUMI).atStep(ENTER_THE_EAST_WING).open("32041-27.html");
        quest.link(YUMI, "32041-24.html", "32041-25.html", "32041-26.html")
                .atStep(ENTER_THE_EAST_WING)
                .open();
    }

    private void registerTheEastWing(QuestRegistration quest) {
        quest.talk(EAST_WEATHERMASTER).atStep(ENTER_THE_EAST_WING).open("32043-01.html");
        registerThePassword(quest, EAST_PASSWORD);
        quest.talk(EAST_WEATHERMASTER)
                .atStep(END_THE_DANGER)
                .run(talk ->
                        talk.open(talk.progress().get(ENERGY_FLOW_FOUND) == 0 ? "32043-06.html" : "32043-09.html"));
        quest.link(
                        EAST_WEATHERMASTER,
                        "32043-06.html",
                        "32043-07.html",
                        "32043-08.html",
                        "32043-10.html",
                        "32043-14.html",
                        "32043-16.html",
                        "32043-19.html",
                        "32043-20.html",
                        "32043-24.html",
                        "32043-25.html",
                        "32043-27.html",
                        "32043-28.html",
                        "32043-29.html",
                        "32043-30.html",
                        "32043-31.html")
                .atStep(END_THE_DANGER)
                .open();
        quest.link(EAST_WEATHERMASTER, "32043-09.html")
                .atStep(END_THE_DANGER)
                .run(click -> noteAndOpen(click, ENERGY_FLOW_FOUND, "32043-09.html"));
        quest.link(EAST_WEATHERMASTER, "wm2_return")
                .atStep(END_THE_DANGER)
                .run(click -> click.open(isEastDone(click.progress()) ? "32043-12.html" : "32043-11.html"));
        quest.link(EAST_WEATHERMASTER, "32043-13.html")
                .atStep(END_THE_DANGER)
                .run(click -> noteAndOpen(click, EAST_GOLEMS_CHECKED, "32043-13.html"));
        quest.link(EAST_WEATHERMASTER, "wm2_output")
                .atStep(END_THE_DANGER)
                .run(click ->
                        click.open(click.progress().get(OUTPUT_LOWERED) == 0 ? "32043-15.html" : "32043-18.html"));
        quest.link(EAST_WEATHERMASTER, "32043-17.html").atStep(END_THE_DANGER).run(click -> {
            play(click.player(), DRONE);
            noteAndOpen(click, OUTPUT_LOWERED, "32043-17.html");
        });
        quest.link(EAST_WEATHERMASTER, "32043-21.html")
                .atStep(END_THE_DANGER)
                .run(click -> noteAndOpen(click, GUARD_SYSTEM_CHECKED, "32043-21.html"));
        quest.link(EAST_WEATHERMASTER, "32043-26.html")
                .atStep(END_THE_DANGER)
                .run(click -> noteAndOpen(click, WEST_PASSWORD_READ, "32043-26.html"));
        quest.link(EAST_WEATHERMASTER, "32043-22.html").atStep(END_THE_DANGER).run(click -> {
            if (isEastDone(click.progress())) {
                advanceAndOpen(click, REPORT_THE_EAST_WING, "32043-22.html");
            } else {
                click.openNothingHere();
            }
        });
        quest.talk(EAST_WEATHERMASTER).atStep(REPORT_THE_EAST_WING).open("32043-23.html");

        quest.talk(ATLANTA).atStep(REPORT_THE_EAST_WING).open("32046-37.html");
        quest.link(ATLANTA, "32046-38.html", "32046-39.html", "32046-40.html")
                .atStep(REPORT_THE_EAST_WING)
                .open();
        quest.link(ATLANTA, "32046-41.html")
                .atStep(REPORT_THE_EAST_WING)
                .run(click -> advanceAndOpen(click, ENTER_THE_WEST_WING, "32046-41.html"));
        quest.talk(ATLANTA).atStep(ENTER_THE_WEST_WING).open("32046-42.html");
    }

    private void registerTheWestWing(QuestRegistration quest) {
        quest.talk(WEST_WEATHERMASTER).atStep(ENTER_THE_WEST_WING).open("32044-01.html");
        registerThePassword(quest, WEST_PASSWORD);
        quest.talk(WEST_WEATHERMASTER).atStep(STOP_THE_LAST_STUDY).open("32044-08.html");
        quest.link(WEST_WEATHERMASTER, "32044-07.html", "32044-17.html", "32044-18.html", "32044-19.html")
                .atStep(STOP_THE_LAST_STUDY)
                .open();
        quest.link(WEST_WEATHERMASTER, "wm3_observe")
                .atStep(STOP_THE_LAST_STUDY)
                .run(this::observeTheStudy);
        quest.link(WEST_WEATHERMASTER, "32044-11.html")
                .atStep(STOP_THE_LAST_STUDY)
                .run(click -> noteAndOpen(click, WATER_CHECKED, "32044-11.html"));
        quest.link(WEST_WEATHERMASTER, "wm3_fire_of_paagrio")
                .atStep(STOP_THE_LAST_STUDY)
                .run(click -> noteAndOpen(
                        click, FIRE_CHECKED, isFireControlled(click.progress()) ? "32044-13.html" : "32044-12.html"));
        quest.link(WEST_WEATHERMASTER, "wm3_control")
                .atStep(STOP_THE_LAST_STUDY)
                .run(click -> click.open(isFireControlled(click.progress()) ? "32044-15.html" : "32044-14.html"));
        quest.link(WEST_WEATHERMASTER, "32044-16.html")
                .atStep(STOP_THE_LAST_STUDY)
                .run(click -> noteAndOpen(click, FIRE_CONTROLLED, "32044-16.html"));
        quest.link(WEST_WEATHERMASTER, "32044-20.html")
                .atStep(STOP_THE_LAST_STUDY)
                .run(this::terminateTheStudy);
        quest.link(WEST_WEATHERMASTER, "32044-21.html")
                .atStep(REPORT_THE_WEST_WING)
                .open();
        quest.talk(WEST_WEATHERMASTER).atStep(REPORT_THE_WEST_WING).open("32044-22.html");
    }

    private void registerTheEnd(QuestRegistration quest) {
        quest.talk(ATLANTA).atStep(REPORT_THE_WEST_WING).open("32046-43.html");
        quest.link(ATLANTA, "32046-44.html").atStep(REPORT_THE_WEST_WING).run(click -> {
            items.give(click.player(), HEART_OF_ATLANTA, 1);
            advanceAndOpen(click, BRING_THE_HEART, "32046-44.html");
        });
        quest.talk(ATLANTA).atStep(BRING_THE_HEART).open("32046-45.html");
        quest.giveAgain(items, ATLANTA, HEART_OF_ATLANTA, BRING_THE_HEART);

        quest.talk(WENDY).atStep(BRING_THE_HEART).run(talk -> openFor(talk, HEART_OF_ATLANTA, "32047-22.html"));
        for (String page : List.of("32047-23.html", "32047-24.html", "32047-25.html", "32047-26.html")) {
            quest.link(WENDY, page).atStep(BRING_THE_HEART).run(click -> openFor(click, HEART_OF_ATLANTA, page));
        }
        quest.link(WENDY, "32047-27.html")
                .atStep(BRING_THE_HEART)
                .run(click -> handOver(click, HEART_OF_ATLANTA, HEAR_THE_LAST_MESSAGE, "32047-27.html"));
        quest.talk(WENDY)
                .atStep(HEAR_THE_LAST_MESSAGE)
                .run(talk -> talk.open(talk.progress().get(MESSAGE_HEARD) == 0 ? "32047-27.html" : "32047-30.html"));
        quest.link(WENDY, "32047-28.html", "32047-29.html", "32047-31.html", "32047-32.html")
                .atStep(HEAR_THE_LAST_MESSAGE)
                .open();
        quest.link(WENDY, "32047-30.html")
                .atStep(HEAR_THE_LAST_MESSAGE)
                .run(click -> noteAndOpen(click, MESSAGE_HEARD, "32047-30.html"));
        quest.link(WENDY, "32047-33.html").atStep(HEAR_THE_LAST_MESSAGE).run(click -> {
            items.give(click.player(), WENDYS_NECKLACE, 1);
            advanceAndOpen(click, TELL_YUMI_THE_END, "32047-33.html");
        });
        quest.talk(WENDY).atStep(TELL_YUMI_THE_END).open("32047-34.html");
        quest.giveAgain(items, WENDY, WENDYS_NECKLACE, TELL_YUMI_THE_END);

        quest.talk(YUMI).atStep(TELL_YUMI_THE_END).run(talk -> openFor(talk, WENDYS_NECKLACE, "32041-28.html"));
        for (String page :
                List.of("32041-29.html", "32041-30.html", "32041-31.html", "32041-32.html", "32041-33.html")) {
            quest.link(YUMI, page).atStep(TELL_YUMI_THE_END).run(click -> openFor(click, WENDYS_NECKLACE, page));
        }
        quest.link(YUMI, "32041-34.html").atStep(TELL_YUMI_THE_END).run(this::sellTheNecklace);
    }

    private void registerThePassword(QuestRegistration quest, Password password) {
        quest.link(password.weathermaster(), password.page(2))
                .atStep(password.askedAt())
                .open();
        for (int place = 0; place < KEYS; place++) {
            for (String key : password.keysOf(place)) {
                final int typedAt = place;
                final boolean right = password.answer().get(place).equals(key);
                quest.link(password.weathermaster(), password.link() + "_" + (place + 1) + "_" + key)
                        .atStep(password.askedAt())
                        .run(click -> type(click, password, typedAt, right));
            }
        }
    }

    private void type(QuestClick click, Password password, int place, boolean right) {
        PASSWORD.answer(click.progress(), place, right);
        if (place < (KEYS - 1)) {
            click.open(password.page(place + 3));
        } else if (PASSWORD.isSolved(click.progress())) {
            if (password.sound() != null) {
                play(click.player(), password.sound());
            }
            advanceAndOpen(click, password.opens(), password.page(6));
        } else {
            click.open(password.page(5));
        }
    }

    private static void play(Player player, String sound) {
        player.tell(new SoundPlayed(sound));
    }

    private static void noteAndOpen(QuestClick click, QuestCounter counter, String page) {
        click.progress().set(counter, 1);
        click.open(page);
    }

    private static void advanceAndOpen(QuestClick click, int step, String page) {
        click.progress().advanceTo(step);
        click.open(page);
    }

    private void openFor(QuestTalk talk, int item, String page) {
        if (items.has(talk.player(), item)) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private void openFor(QuestClick click, int item, String page) {
        if (items.has(click.player(), item)) {
            click.open(page);
        } else {
            click.openNothingHere();
        }
    }

    private void openForTheReader(QuestClick click, String page) {
        if (items.hasAll(click.player(), RESEARCH_REPORT, KEY_OF_ENIGMA)) {
            click.open(page);
        } else {
            click.openNothingHere();
        }
    }

    private void handOver(QuestClick click, int item, int step, String page) {
        if (items.take(click.player(), item, 1)) {
            advanceAndOpen(click, step, page);
        } else {
            click.openNothingHere();
        }
    }

    private static boolean isNorthDone(QuestProgress progress) {
        return areNoted(progress, NORTH_GOLEMS_CHECKED, BUILDING_CHECKED, ADMINISTRATORS_CHECKED);
    }

    private static boolean isEastDone(QuestProgress progress) {
        return areNoted(progress, EAST_GOLEMS_CHECKED, OUTPUT_LOWERED, GUARD_SYSTEM_CHECKED, WEST_PASSWORD_READ);
    }

    private static boolean areNoted(QuestProgress progress, QuestCounter... counters) {
        return Arrays.stream(counters).allMatch(counter -> progress.get(counter) != 0);
    }

    private static String menuOfTheNorth(QuestProgress progress) {
        return isNorthDone(progress) ? "32042-13.html" : "32042-09.html";
    }

    /** No quest items by their data, so that {@code giveAgain} does not take them; nobody can trade or sell them, though. */
    private void searchTheBookshelfAgain(QuestTalk talk) {
        giveIfMissing(talk.player(), LOCKUP_RESEARCH_REPORT);
        talk.open("32045-03.html");
    }

    /** Her page asks for the key to be used on the book, so she hands out both. */
    private void askWhatIsInTheBook(QuestTalk talk) {
        final Player player = talk.player();
        giveIfMissing(player, KEY_OF_ENIGMA);
        if (!items.owns(player, RESEARCH_REPORT)) {
            giveIfMissing(player, LOCKUP_RESEARCH_REPORT);
        }
        talk.open(items.has(player, RESEARCH_REPORT) ? "32041-19.html" : "32041-18.html");
    }

    private void giveIfMissing(Player player, int item) {
        if (!items.owns(player, item)) {
            items.give(player, item, 1);
        }
    }

    private void observeTheStudy(QuestClick click) {
        click.open(areNoted(click.progress(), WATER_CHECKED, FIRE_CHECKED) ? "32044-10.html" : "32044-09.html");
    }

    private static boolean isFireControlled(QuestProgress progress) {
        return progress.get(FIRE_CONTROLLED) != 0;
    }

    private void terminateTheStudy(QuestClick click) {
        if (!isFireControlled(click.progress())) {
            click.openNothingHere();
            return;
        }

        play(click.player(), DRONE);
        casting.cast(click.npc(), click.player(), QUEST_TRAP_POWER_SHOT);
        advanceAndOpen(click, REPORT_THE_WEST_WING, "32044-20.html");
    }

    private void sellTheNecklace(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, WENDYS_NECKLACE, 1)) {
            click.openNothingHere();
            return;
        }

        items.reward(player, SEALED_PHOENIX_EARRING, 1);
        items.rewardAdena(player, 783_720);
        quests.rewardExperience(player, 3_447_315, 272_615);
        click.progress().finish();
        click.open("32041-34.html");
    }

    private void answerTheSkill(SkillSeen seen) {
        if (quests.of(seen.caster(), getClass()).isStarted()) {
            casting.cast(seen.npc(), seen.caster(), NPC_DEFAULT);
            casting.cast(seen.npc(), seen.caster(), NPC_DEFAULT);
        }
    }
}
