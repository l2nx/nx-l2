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
package app.l2nx.highfive.scripts.quests.Q00419_GetAPet;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Get A Pet (419)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00419_GetAPet implements Script {
    // NPCs
    private static final int GUARD_METTY = 30072;
    private static final int ACCESSORY_MERCHANT_ELICE = 30091;
    private static final int GATEKEEPER_BELLA = 30256;
    private static final int PET_MENAGER_MARTIN = 30731;

    // Items
    private static final int ANIMAL_LOVERS_LIST = 3417;
    private static final int ANIMAL_SLAYERS_1ST_LIST = 3418;
    private static final int ANIMAL_SLAYERS_2ND_LIST = 3419;
    private static final int ANIMAL_SLAYERS_3RD_LIST = 3420;
    private static final int ANIMAL_SLAYERS_4TH_LIST = 3421;
    private static final int ANIMAL_SLAYERS_5TH_LIST = 3422;
    private static final int BLOODY_FANG = 3423;
    private static final int BLOODY_CLAW = 3424;
    private static final int BLOODY_NAIL = 3425;
    private static final int BLOODY_KASHA_FANG = 3426;
    private static final int BLOODY_TARANTULA_NAIL = 3427;
    private static final int ANIMAL_SLAYERS_LIST = 10164;
    private static final int BLOODY_RED_CLAW = 10165;

    // Reward
    private static final int WOLF_COLLAR = 2375;

    // Monster
    private static final int LESSER_DARK_HORROR = 20025;
    private static final int PROWLER = 20034;
    private static final int GIANT_SPIDER = 20103;
    private static final int DARK_HORROR = 20105;
    private static final int TALON_SPIDER = 20106;
    private static final int BLADE_SPIDER = 20108;
    private static final int HOOK_SPIDER = 20308;
    private static final int HUNTER_TARANTULA = 20403;
    private static final int CRIMSON_SPIDER = 20460;
    private static final int PINCER_SPIDER = 20466;
    private static final int KASHA_SPIDER = 20474;
    private static final int KASHA_FANG_SPIDER = 20476;
    private static final int KASHA_BLADE_SPIDER = 20478;
    private static final int PLUNDER_TARANTULA = 20508;
    private static final int CRIMSON_SPIDER2 = 22244;

    // Misc
    private static final int MIN_LEVEL = 15;
    private static final int TROPHIES = 50;
    /** The journal of the client has no steps for this quest. */
    private static final int PROVE_YOURSELF = 1;

    private static final List<Hunt> HUNTS = List.of(
            Hunt.builder()
                    .race(Race.HUMAN)
                    .list(ANIMAL_SLAYERS_1ST_LIST)
                    .page("30731-04.htm")
                    .trophy(BLOODY_FANG)
                    .monsters(Map.of(GIANT_SPIDER, 0.6, TALON_SPIDER, 0.75, BLADE_SPIDER, 1.0))
                    .build(),
            Hunt.builder()
                    .race(Race.ELF)
                    .list(ANIMAL_SLAYERS_2ND_LIST)
                    .page("30731-05.htm")
                    .trophy(BLOODY_CLAW)
                    .monsters(Map.of(CRIMSON_SPIDER, 0.6, HOOK_SPIDER, 0.75, PINCER_SPIDER, 1.0))
                    .build(),
            Hunt.builder()
                    .race(Race.DARK_ELF)
                    .list(ANIMAL_SLAYERS_3RD_LIST)
                    .page("30731-06.htm")
                    .trophy(BLOODY_NAIL)
                    .monsters(Map.of(LESSER_DARK_HORROR, 0.6, DARK_HORROR, 0.75, PROWLER, 1.0))
                    .build(),
            Hunt.builder()
                    .race(Race.ORC)
                    .list(ANIMAL_SLAYERS_4TH_LIST)
                    .page("30731-07.htm")
                    .trophy(BLOODY_KASHA_FANG)
                    .monsters(Map.of(KASHA_SPIDER, 0.6, KASHA_FANG_SPIDER, 0.75, KASHA_BLADE_SPIDER, 1.0))
                    .build(),
            Hunt.builder()
                    .race(Race.DWARF)
                    .list(ANIMAL_SLAYERS_5TH_LIST)
                    .page("30731-08.htm")
                    .trophy(BLOODY_TARANTULA_NAIL)
                    .monsters(Map.of(HUNTER_TARANTULA, 0.75, PLUNDER_TARANTULA, 1.0))
                    .build(),
            Hunt.builder()
                    .race(Race.KAMAEL)
                    .list(ANIMAL_SLAYERS_LIST)
                    .page("30731-08a.htm")
                    .trophy(BLOODY_RED_CLAW)
                    .monsters(Map.of(CRIMSON_SPIDER2, 0.75))
                    .build());

    private static final int QUESTIONS_OF_AN_EXAM = 10;
    private static final int REPLIES = 5;
    /** The last reply of every page, "none of the above", stays in its place. */
    private static final int NONE_OF_THEM = REPLIES - 1;

    /** The first question is on the page of this number, the others on the pages after it. */
    private static final int FIRST_QUESTION = 20;

    private static final List<Question> QUESTIONS = List.of(
            new Question(
                    List.of(
                            "Can be used for item transportation.",
                            "Can help during hunting by assisting in attacks.",
                            "Can be sent to the village to buy items.",
                            "Can be traded or sold to a new owner for adena."),
                    2),
            new Question(
                    List.of(
                            "When taking down a monster, always have a pet's company.",
                            "Tell your pet to pick up items.",
                            "Tell your pet to attack monsters first.",
                            "Let your pet do what it wants."),
                    0),
            new Question(List.of("10 hours", "15 hours", "It won't disappear.", "25 hours"), 2),
            new Question(List.of("Dire Wolf", "Air Wolf", "Turek Wolf", "Kasha Wolf"), 0),
            new Question(
                    List.of(
                            "It's tail is always pointing straight down.",
                            "It's tail is always curled up.",
                            "It's tail is always wagging back and forth.",
                            "What are you talking about?! A wolf doesn't have a tail."),
                    0),
            new Question(List.of("Raccoon", "Jackal", "Fox", "Shepherd Dog"), NONE_OF_THEM),
            new Question(List.of("1.4 km", "2.4 km", "3.4 km", "4.4 km"), 1),
            new Question(
                    List.of("Male", "Female", "A baby that was born last year", "A baby that was born two years ago"),
                    0),
            new Question(List.of("Goat", "Meat of a dead animal", "Berries", "Wild Bird"), NONE_OF_THEM),
            new Question(
                    List.of(
                            "Breeding season is January-February.",
                            "Pregnancy is nine months.",
                            "Babies are born in April-June.",
                            "Has up to ten offspring at one time."),
                    1),
            new Question(List.of("3-6 years", "6-9 years", "9-12 years", "12-15 years"), 3),
            new Question(
                    List.of(
                            "Wolves gather and move in groups of 7-13 animals.",
                            "Wolves can eat a whole calf in one sitting.",
                            "If they have water, wolves can live for 5-6 days without eating anything.",
                            "A pregnant wolf makes its home in a wide open place to have its babies."),
                    3),
            new Question(
                    List.of(
                            "A grown wolf is still not as heavy as a fully-grown male adult human.",
                            "A wolf changes into a werewolf during a full-moon.",
                            "The color of a wolf's fur is the same as the place where it lives.",
                            "A wolf enjoys eating Dwarves."),
                    0),
            new Question(
                    List.of(
                            "Talking Island - Wolf",
                            "Dark Forest - Ashen Wolf",
                            "Elven Forest - Gray Wolf",
                            "Orc - Black Wolf"),
                    3));

    /** The list Martin has handed over last: he gives it again to who has lost it. */
    private static final QuestCounter LIST = QuestCounter.named("list");

    /** A bit for each member of the association the player has met since the last exam. */
    private static final QuestCounter MET = QuestCounter.named("met");

    private static final int METTY = 1;
    private static final int ELICE = 2;
    private static final int BELLA = 4;
    private static final int ALL_MEMBERS = METTY | ELICE | BELLA;

    /** A bit for each question of this exam. */
    private static final QuestCounter ASKED = QuestCounter.named("asked");

    /** The number of the page with the open question, 0 without one. */
    private static final QuestCounter OPEN_QUESTION = QuestCounter.named("openQuestion");

    /** Where on that page the right reply stands, from 0. */
    private static final QuestCounter RIGHT_REPLY = QuestCounter.named("rightReply");

    private final Quests quests;
    private final Items items;

    /**
     * What a player of this race has to bring.
     *
     * @param page the answer to the yes, which names the monsters
     * @param monsters the chance of a trophy, by the monster
     */
    @Builder(toBuilder = true)
    private record Hunt(Race race, int list, String page, int trophy, Map<Integer, Double> monsters) {}

    /** @param right the place of the right one among the replies, or {@link #NONE_OF_THEM} */
    @Builder(toBuilder = true)
    private record Question(List<String> replies, int right) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 419)
                .items(
                        ANIMAL_LOVERS_LIST,
                        ANIMAL_SLAYERS_1ST_LIST,
                        ANIMAL_SLAYERS_2ND_LIST,
                        ANIMAL_SLAYERS_3RD_LIST,
                        ANIMAL_SLAYERS_4TH_LIST,
                        ANIMAL_SLAYERS_5TH_LIST,
                        BLOODY_FANG,
                        BLOODY_CLAW,
                        BLOODY_NAIL,
                        BLOODY_KASHA_FANG,
                        BLOODY_TARANTULA_NAIL,
                        ANIMAL_SLAYERS_LIST,
                        BLOODY_RED_CLAW);

        quest.start(PET_MENAGER_MARTIN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30731-01.htm")
                .offer("30731-02.htm")
                .pages("30731-03.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(PET_MENAGER_MARTIN).atStep(PROVE_YOURSELF).run(this::talkToMartin);
        quest.link(PET_MENAGER_MARTIN, "30731-12.html").atStep(PROVE_YOURSELF).run(this::handInTheTrophies);
        registerTheExam(quest);

        registerMember(quest, GUARD_METTY, METTY, "30072-01.html");
        quest.link(GUARD_METTY, "30072-02.html").atStep(PROVE_YOURSELF).open();
        registerMember(quest, ACCESSORY_MERCHANT_ELICE, ELICE, "30091-01.html");
        quest.link(ACCESSORY_MERCHANT_ELICE, "30091-02.html")
                .atStep(PROVE_YOURSELF)
                .open();
        registerMember(quest, GATEKEEPER_BELLA, BELLA, "30256-01.html");
        quest.link(GATEKEEPER_BELLA, "30256-02.html", "30256-03.html")
                .atStep(PROVE_YOURSELF)
                .open();

        giveAgain(quest, ANIMAL_LOVERS_LIST);
        for (Hunt hunt : HUNTS) {
            giveAgain(quest, hunt.list());
            hunt.monsters()
                    .forEach((monster, chance) -> quest.kill(monster)
                            .atStep(PROVE_YOURSELF)
                            .byKiller()
                            .run(kill -> {
                                if (items.has(kill.player(), hunt.list())) {
                                    items.collect(kill.player(), kill.npc(), hunt.trophy(), 1, TROPHIES, chance);
                                }
                            }));
        }
    }

    private void registerMember(QuestRegistration quest, int npc, int member, String page) {
        quest.talk(npc).atStep(PROVE_YOURSELF).run(talk -> {
            if (!items.has(talk.player(), ANIMAL_LOVERS_LIST)) {
                talk.openNothingHere();
                return;
            }

            talk.progress().set(MET, talk.progress().get(MET) | member);
            talk.open(page);
        });
    }

    private void registerTheExam(QuestRegistration quest) {
        quest.link(PET_MENAGER_MARTIN, "QUESTIONS").atStep(PROVE_YOURSELF).run(this::beginTheExam);
        for (int page = FIRST_QUESTION; page < (FIRST_QUESTION + QUESTIONS.size()); page++) {
            for (int reply = 0; reply < REPLIES; reply++) {
                final int question = page;
                final int chosen = reply;
                quest.link(PET_MENAGER_MARTIN, "answer" + question + "-" + chosen)
                        .atStep(PROVE_YOURSELF)
                        .run(click -> judge(click, question, chosen));
            }
        }
    }

    private void giveAgain(QuestRegistration quest, int list) {
        quest.giveAgain(items, PET_MENAGER_MARTIN, list, progress -> progress.get(LIST) == list, PROVE_YOURSELF);
    }

    private void begin(QuestClick click) {
        final Hunt hunt = HUNTS.stream()
                .filter(any -> any.race() == click.player().getRace())
                .findFirst()
                .orElseThrow();
        handOver(click, hunt.list());
        click.open(hunt.page());
    }

    private void handOver(QuestClick click, int list) {
        items.give(click.player(), list, 1);
        click.progress().set(LIST, list);
    }

    private void talkToMartin(QuestTalk talk) {
        final Player player = talk.player();
        final Optional<Hunt> hunt = huntOf(player);
        if (hunt.isPresent()) {
            talk.open(pageOf(player, hunt.get()));
        } else if (items.has(player, ANIMAL_LOVERS_LIST)) {
            talk.open(hasMetAll(talk.progress()) ? "30731-13.html" : "30731-16.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void handInTheTrophies(QuestClick click) {
        final Player player = click.player();
        final Optional<Hunt> hunt = huntOf(player);
        if (hunt.isPresent()) {
            if (items.count(player, hunt.get().trophy()) < TROPHIES) {
                click.open(pageOf(player, hunt.get()));
                return;
            }

            items.takeAll(player, hunt.get().list(), hunt.get().trophy());
            handOver(click, ANIMAL_LOVERS_LIST);
        }
        click.open("30731-12.html");
    }

    /** The hunt whose list the player holds. */
    private Optional<Hunt> huntOf(Player player) {
        return HUNTS.stream().filter(hunt -> items.has(player, hunt.list())).findFirst();
    }

    private String pageOf(Player player, Hunt hunt) {
        final long trophies = items.count(player, hunt.trophy());
        if (trophies >= TROPHIES) {
            return "30731-11.html";
        }
        return trophies > 0 ? "30731-10.html" : "30731-09.html";
    }

    /** Uses the lessons up: who breaks the exam off goes to the members again, as who fails it. */
    private void beginTheExam(QuestClick click) {
        if (hasMetAll(click.progress())) {
            click.progress().set(MET, 0);
            click.progress().set(ASKED, 0);
            ask(click);
        }
    }

    private void ask(QuestClick click) {
        final QuestProgress progress = click.progress();
        final int asked = progress.get(ASKED);
        final int[] left = IntStream.range(0, QUESTIONS.size())
                .filter(candidate -> (asked & (1 << candidate)) == 0)
                .toArray();
        final int number = left[ClockBridge.random().nextInt(left.length)];
        final Question question = QUESTIONS.get(number);
        final List<String> replies = new ArrayList<>(question.replies());
        Collections.shuffle(replies, ClockBridge.random());

        progress.set(ASKED, asked | (1 << number));
        progress.set(OPEN_QUESTION, FIRST_QUESTION + number);
        progress.set(
                RIGHT_REPLY,
                question.right() == NONE_OF_THEM
                        ? NONE_OF_THEM
                        : replies.indexOf(question.replies().get(question.right())));
        click.open(
                "30731-" + (FIRST_QUESTION + number) + ".htm",
                Map.of(
                        "reply1", replies.get(0),
                        "reply2", replies.get(1),
                        "reply3", replies.get(2),
                        "reply4", replies.get(3)));
    }

    private void judge(QuestClick click, int question, int chosen) {
        final QuestProgress progress = click.progress();
        if (progress.get(OPEN_QUESTION) != question) {
            // A second click, or a page of an earlier question.
            return;
        }

        if (progress.get(RIGHT_REPLY) != chosen) {
            progress.set(OPEN_QUESTION, 0);
            progress.set(MET, 0);
            click.open("30731-14.html");
        } else if (Integer.bitCount(progress.get(ASKED)) < QUESTIONS_OF_AN_EXAM) {
            ask(click);
        } else {
            items.give(click.player(), WOLF_COLLAR, 1);
            progress.finishRepeatable();
            click.open("30731-15.html");
        }
    }

    private static boolean hasMetAll(QuestProgress progress) {
        return progress.get(MET) == ALL_MEMBERS;
    }
}
