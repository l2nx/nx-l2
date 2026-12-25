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
package app.l2nx.highfive.scripts.quests.Q00420_LittleWing;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Optional;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Little Wing (420)
 * @author Mobius
 */
@RequiredArgsConstructor
public final class Q00420_LittleWing implements Script {
    // NPCs
    private static final int MARIA = 30608;
    private static final int CRONOS = 30610;
    private static final int BYRON = 30711;
    private static final int MIMYU = 30747;
    private static final int EXARION = 30748;
    private static final int ZWOV = 30749;
    private static final int KALIBRAN = 30750;
    private static final int SUZET = 30751;
    private static final int SHAMHAI = 30752;
    private static final int COOPER = 30829;

    // Items
    private static final int COAL = 1870;
    private static final int CHARCOAL = 1871;
    private static final int SILVER_NUGGET = 1873;
    private static final int STONE_OF_PURITY = 1875;
    private static final int GEMSTONE_D = 2130;
    private static final int GEMSTONE_C = 2131;
    private static final int FAIRY_DUST = 3499;
    private static final int FAIRY_STONE = 3816;
    private static final int DELUXE_FAIRY_STONE = 3817;
    private static final int FAIRY_STONE_LIST = 3818;
    private static final int DELUXE_STONE_LIST = 3819;
    private static final int TOAD_SKIN = 3820;
    private static final int MONKSHOOD_JUICE = 3821;
    private static final int EXARION_SCALE = 3822;
    private static final int EXARION_EGG = 3823;
    private static final int ZWOV_SCALE = 3824;
    private static final int ZWOV_EGG = 3825;
    private static final int KALIBRAN_SCALE = 3826;
    private static final int KALIBRAN_EGG = 3827;
    private static final int SUZET_SCALE = 3828;
    private static final int SUZET_EGG = 3829;
    private static final int SHAMHAI_SCALE = 3830;
    private static final int SHAMHAI_EGG = 3831;

    // Monsters
    private static final int DEAD_SEEKER = 20202;
    private static final int TOAD_LORD = 20231;
    private static final int MARSH_SPIDER = 20233;
    private static final int BREKA_OVERLORD = 20270;
    private static final int ROAD_SCAVENGER = 20551;
    private static final int LETO_WARRIOR = 20580;
    private static final int[] DELUXE_STONE_BREAKERS = {
        20589, // Fline
        20590, // Liele
        20591, // Valley Treant
        20592, // Satyr
        20593, // Unicorn
        20594, // Forest Runner
        20595, // Fline Elder
        20596, // Liele Elder
        20597, // Valley Treant Elder
        20598, // Satyr Elder
        20599, // Unicorn Elder
        27185, // Fairy Tree of Wind (Quest Monster)
        27186, // Fairy Tree of Star (Quest Monster)
        27187, // Fairy Tree of Twilight (Quest Monster)
        27188, // Fairy Tree of Abyss (Quest Monster)
        27189, // Soul of Tree Guardian (Quest Monster)
    };

    // Rewards
    private static final int DRAGONFLUTE_OF_WIND = 3500;
    private static final int DRAGONFLUTE_OF_STAR = 3501;
    private static final int DRAGONFLUTE_OF_TWILIGHT = 3502;
    private static final int HATCHLING_ARMOR = 3912;
    private static final int HATCHLING_FOOD = 4038;

    // Misc
    private static final int MIN_LEVEL = 35;
    private static final double CHANCE_OF_A_SKIN = 0.3;
    private static final double CHANCE_OF_AN_EGG = 0.5;
    private static final int STOLEN_EGGS = 20;
    private static final int PERCENT_TO_BREAK_THE_STONE = 30;
    private static final int PERCENT_OF_ARMOR = 5;

    // Steps, the last one of which the journal of the client does not name.
    private static final int ASK_CRONOS = 1;
    private static final int MAKE_A_STONE = 2;
    private static final int ASK_BYRON = 3;
    private static final int FIND_A_FAIRY = 4;
    private static final int FIND_A_DRAKE = 5;
    private static final int FIND_THE_EGGS = 6;
    private static final int HATCH_THE_EGG = 7;
    private static final int DECIDE_ON_THE_DUST = 8;

    /** The kind of the {@link Recipe} the player has chosen last. */
    private static final QuestCounter STONE = QuestCounter.named("stone");
    /** The kind of the stone that was lost, 0 for who makes the first one. */
    private static final QuestCounter STONE_BEFORE = QuestCounter.named("stoneBefore");
    /** The monster that has the eggs of the drake the player helps. */
    private static final QuestCounter THIEF = QuestCounter.named("thief");

    private static final Recipe ORDINARY = Recipe.builder()
            .kind(1)
            .list(FAIRY_STONE_LIST)
            .skins(10)
            .others(List.of(
                    Items.item(COAL, 10),
                    Items.item(CHARCOAL, 10),
                    Items.item(GEMSTONE_D, 1),
                    Items.item(SILVER_NUGGET, 3)))
            .stone(FAIRY_STONE)
            .readyPage("30608-02.html")
            .build();
    private static final Recipe DELUXE = Recipe.builder()
            .kind(2)
            .list(DELUXE_STONE_LIST)
            .skins(20)
            .others(List.of(
                    Items.item(COAL, 10),
                    Items.item(CHARCOAL, 10),
                    Items.item(GEMSTONE_C, 1),
                    Items.item(STONE_OF_PURITY, 1),
                    Items.item(SILVER_NUGGET, 5)))
            .stone(DELUXE_FAIRY_STONE)
            .readyPage("30608-04.html")
            .build();

    private static final List<Drake> DRAKES = List.of(
            Drake.builder()
                    .npc(EXARION)
                    .scale(EXARION_SCALE)
                    .egg(EXARION_EGG)
                    .thief(LETO_WARRIOR)
                    .percentMoreForWind(0)
                    .askingPage("30748-01.html")
                    .sendingPage("30748-02.html")
                    .waitingPage("30748-03.html")
                    .thankingPage("30748-04.html")
                    .partingPage("30748-05.html")
                    .build(),
            Drake.builder()
                    .npc(SUZET)
                    .scale(SUZET_SCALE)
                    .egg(SUZET_EGG)
                    .thief(BREKA_OVERLORD)
                    .percentMoreForWind(5)
                    .askingPage("30751-01.html")
                    .sendingPage("30751-03.html")
                    .waitingPage("30751-04.html")
                    .thankingPage("30751-05.html")
                    .partingPage("30751-06.html")
                    .build(),
            Drake.builder()
                    .npc(KALIBRAN)
                    .scale(KALIBRAN_SCALE)
                    .egg(KALIBRAN_EGG)
                    .thief(ROAD_SCAVENGER)
                    .percentMoreForWind(10)
                    .askingPage("30750-01.html")
                    .sendingPage("30750-02.html")
                    .waitingPage("30750-03.html")
                    .thankingPage("30750-05.html")
                    .partingPage("30750-06.html")
                    .build(),
            Drake.builder()
                    .npc(SHAMHAI)
                    .scale(SHAMHAI_SCALE)
                    .egg(SHAMHAI_EGG)
                    .thief(DEAD_SEEKER)
                    .percentMoreForWind(15)
                    .askingPage("30752-01.html")
                    .sendingPage("30752-02.html")
                    .waitingPage("30752-03.html")
                    .thankingPage("30752-04.html")
                    .partingPage("30752-05.html")
                    .build(),
            Drake.builder()
                    .npc(ZWOV)
                    .scale(ZWOV_SCALE)
                    .egg(ZWOV_EGG)
                    .thief(MARSH_SPIDER)
                    .percentMoreForWind(20)
                    .askingPage("30749-01.html")
                    .sendingPage("30749-02.html")
                    .waitingPage("30749-03.html")
                    .thankingPage("30749-04.html")
                    .partingPage("30749-05.html")
                    .build());

    private final Quests quests;
    private final Items items;
    private final Speech speech;

    /** @param others what Maria needs beside the skins of toad lords */
    @Builder(toBuilder = true)
    private record Recipe(int kind, int list, int skins, List<ItemHolder> others, int stone, String readyPage) {}

    /**
     * A drake or wyvern whose eggs were stolen.
     *
     * @param percentMoreForWind how much likelier its egg brings the flute of wind, at the cost of that of twilight
     */
    @Builder(toBuilder = true)
    private record Drake(
            int npc,
            int scale,
            int egg,
            int thief,
            int percentMoreForWind,
            String askingPage,
            String sendingPage,
            String waitingPage,
            String thankingPage,
            String partingPage) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 420)
                .items(
                        FAIRY_DUST,
                        FAIRY_STONE,
                        DELUXE_FAIRY_STONE,
                        FAIRY_STONE_LIST,
                        DELUXE_STONE_LIST,
                        TOAD_SKIN,
                        MONKSHOOD_JUICE,
                        EXARION_SCALE,
                        EXARION_EGG,
                        ZWOV_SCALE,
                        ZWOV_EGG,
                        KALIBRAN_SCALE,
                        KALIBRAN_EGG,
                        SUZET_SCALE,
                        SUZET_EGG,
                        SHAMHAI_SCALE,
                        SHAMHAI_EGG);

        quest.start(COOPER)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30829-03.html")
                .offer("30829-01.htm")
                .accept("30829-02.htm");
        quest.talk(COOPER).atAnyStep().open("30829-04.html");

        registerCronos(quest);
        registerMaria(quest);
        registerByron(quest);
        registerMimyu(quest);
        DRAKES.forEach(drake -> registerDrake(quest, drake));
        quest.link(SUZET, "30751-02.html").atStep(FIND_A_DRAKE).open();

        quest.kill(TOAD_LORD)
                .atStep(MAKE_A_STONE)
                .byRandomMember(member -> items.count(member, TOAD_SKIN)
                        < recipeOf(quests.of(member, getClass())).skins())
                .run(kill -> items.collect(
                        kill.player(),
                        kill.npc(),
                        TOAD_SKIN,
                        1,
                        recipeOf(kill.progress()).skins(),
                        CHANCE_OF_A_SKIN));
        on.npc(DELUXE_STONE_BREAKERS).attack(this::endangerTheStone);
    }

    private void registerCronos(QuestRegistration quest) {
        quest.talk(CRONOS).atStep(ASK_CRONOS).open("30610-01.html");
        quest.link(CRONOS, "30610-02.html", "30610-03.html", "30610-04.html")
                .atStep(ASK_CRONOS)
                .open();
        quest.link(CRONOS, "30610-05.html").atStep(ASK_CRONOS).run(click -> {
            choose(click, ORDINARY);
            click.open("30610-05.html");
        });
        quest.link(CRONOS, "30610-06.html").atStep(ASK_CRONOS).run(click -> {
            choose(click, DELUXE);
            click.open("30610-06.html");
        });

        quest.talk(CRONOS).atStep(MAKE_A_STONE).open("30610-07.html");
        giveTheListAgain(quest, ORDINARY);
        giveTheListAgain(quest, DELUXE);

        quest.talk(CRONOS).atStep(ASK_BYRON, FIND_A_FAIRY).run(this::showCronosTheStone);
        quest.link(CRONOS, "30610-12.html")
                .atStep(ASK_BYRON, FIND_A_FAIRY)
                .run(click -> chooseAgain(click, ORDINARY, "30610-12.html"));
        quest.link(CRONOS, "30610-13.html")
                .atStep(ASK_BYRON, FIND_A_FAIRY)
                .run(click -> chooseAgain(click, DELUXE, "30610-13.html"));

        quest.talk(CRONOS).atStep(FIND_A_DRAKE).open("30610-11.html");
    }

    private void giveTheListAgain(QuestRegistration quest, Recipe recipe) {
        quest.giveAgain(items, CRONOS, recipe.list(), progress -> recipeOf(progress) == recipe, MAKE_A_STONE);
    }

    private void registerMaria(QuestRegistration quest) {
        quest.talk(MARIA).atStep(MAKE_A_STONE).run(talk -> {
            final Recipe recipe = recipeOf(talk.progress());
            talk.open(hasAllFor(talk.player(), recipe) ? recipe.readyPage() : "30608-01.html");
        });
        quest.link(MARIA, "30608-03.html")
                .atStep(MAKE_A_STONE)
                .run(click -> makeTheStone(click, ORDINARY, "30608-03.html"));
        quest.link(MARIA, "30608-05.html")
                .atStep(MAKE_A_STONE)
                .run(click -> makeTheStone(click, DELUXE, "30608-05.html"));
        quest.talk(MARIA).atStep(ASK_BYRON).open("30608-06.html");
    }

    private void registerByron(QuestRegistration quest) {
        quest.talk(BYRON).atStep(MAKE_A_STONE).open("30711-10.html");
        quest.talk(BYRON).atStep(ASK_BYRON, FIND_A_FAIRY).run(this::showByronTheStone);
        quest.link(BYRON, "30711-02.html").atStep(ASK_BYRON).run(click -> {
            if (hasAStone(click.player())) {
                click.open("30711-02.html");
            } else {
                click.openNothingHere();
            }
        });
        quest.link(BYRON, "30711-03.html").atStep(ASK_BYRON).run(click -> {
            if (!hasAStone(click.player())) {
                click.openNothingHere();
                return;
            }

            click.progress().advanceTo(FIND_A_FAIRY);
            click.open(items.has(click.player(), DELUXE_FAIRY_STONE) ? "30711-04.html" : "30711-03.html");
        });
    }

    private void registerMimyu(QuestRegistration quest) {
        quest.talk(MIMYU).atStep(FIND_A_FAIRY).run(talk -> {
            if (items.has(talk.player(), FAIRY_STONE)) {
                talk.open("30747-01.html");
            } else if (items.has(talk.player(), DELUXE_FAIRY_STONE)) {
                talk.open("30747-03.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(MIMYU, "30747-02.html").atStep(FIND_A_FAIRY).run(click -> {
            if (giveTheStoneAway(click, FAIRY_STONE)) {
                click.open("30747-02.html");
            }
        });
        quest.link(MIMYU, "30747-04.html").atStep(FIND_A_FAIRY).run(click -> {
            if (giveTheStoneAway(click, DELUXE_FAIRY_STONE)) {
                items.give(click.player(), FAIRY_DUST, 1);
                click.open("30747-04.html");
            }
        });

        quest.talk(MIMYU).atStep(FIND_A_DRAKE).run(talk -> {
            if (items.has(talk.player(), MONKSHOOD_JUICE)) {
                talk.open("30747-09.html");
            } else {
                talk.open(recipeOf(talk.progress()) == ORDINARY ? "30747-05.html" : "30747-06.html");
            }
        });
        quest.link(MIMYU, "30747-05.html", "30747-06.html").atStep(FIND_A_DRAKE).open();
        quest.link(MIMYU, "30747-07.html").atStep(FIND_A_DRAKE).run(click -> handOverTheJuice(click, "30747-07.html"));
        quest.link(MIMYU, "30747-08.html").atStep(FIND_A_DRAKE).run(click -> handOverTheJuice(click, "30747-08.html"));

        quest.talk(MIMYU)
                .atStep(FIND_THE_EGGS)
                .run(talk -> talk.open(
                        DRAKES.stream().anyMatch(drake -> hasAllEggs(talk.player(), drake))
                                ? "30747-10.html"
                                : "30747-09.html"));
        quest.talk(MIMYU)
                .atStep(HATCH_THE_EGG)
                .run(talk -> talk.open(motherOfTheEgg(talk.player()).isPresent() ? "30747-11.html" : "30747-09.html"));
        quest.talk(MIMYU)
                .atStep(DECIDE_ON_THE_DUST)
                .run(talk -> talk.open(motherOfTheEgg(talk.player()).isPresent() ? "30747-12.html" : "30747-09.html"));
        quest.link(MIMYU, "30747-12.html")
                .atStep(HATCH_THE_EGG, DECIDE_ON_THE_DUST)
                .run(this::giveTheEgg);
        quest.link(MIMYU, "30747-13.html").atStep(DECIDE_ON_THE_DUST).run(this::keepTheDust);
        quest.link(MIMYU, "30747-15.html").atStep(DECIDE_ON_THE_DUST).run(this::giveTheDust);
    }

    private void registerDrake(QuestRegistration quest, Drake drake) {
        quest.talk(drake.npc()).atStep(FIND_A_DRAKE).run(talk -> {
            if (items.has(talk.player(), MONKSHOOD_JUICE)) {
                talk.open(drake.askingPage());
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(drake.npc(), drake.sendingPage()).atStep(FIND_A_DRAKE).run(click -> promiseToHelp(click, drake));

        quest.kill(drake.thief())
                .atStep(FIND_THE_EGGS)
                .byRandomMember(member -> isAfterTheThief(member, drake) && !hasAllEggs(member, drake))
                .run(kill -> items.collect(kill.player(), kill.npc(), drake.egg(), 1, STOLEN_EGGS, CHANCE_OF_AN_EGG));

        quest.talk(drake.npc()).atStep(FIND_THE_EGGS).run(talk -> askForTheEggs(talk, drake));
        if (drake.npc() == KALIBRAN) {
            quest.link(KALIBRAN, drake.thankingPage()).atStep(FIND_THE_EGGS).run(click -> {
                if (hasAllEggs(click.player(), drake)) {
                    returnTheEggs(click.player(), click.progress(), drake);
                    click.open(drake.thankingPage());
                } else {
                    click.openNothingHere();
                }
            });
        }
        quest.talk(drake.npc()).atStep(HATCH_THE_EGG, DECIDE_ON_THE_DUST).run(talk -> {
            rememberIfUnknown(talk.progress(), drake);
            talk.open(drake.partingPage());
        });

        quest.giveAgain(items, drake.npc(), drake.scale(), progress -> isHelped(progress, drake), FIND_THE_EGGS);
        quest.giveAgain(
                items,
                drake.npc(),
                drake.egg(),
                progress -> isHelped(progress, drake),
                HATCH_THE_EGG,
                DECIDE_ON_THE_DUST);
    }

    private static Recipe recipeOf(QuestProgress progress) {
        return progress.get(STONE) == DELUXE.kind() ? DELUXE : ORDINARY;
    }

    private void choose(QuestClick click, Recipe recipe) {
        click.progress().set(STONE, recipe.kind());
        items.give(click.player(), recipe.list(), 1);
        click.progress().advanceTo(MAKE_A_STONE);
    }

    private void showCronosTheStone(QuestTalk talk) {
        if (!hasAStone(talk.player())) {
            talk.open("30610-10.html");
        } else if (talk.progress().isAtStep(FIND_A_FAIRY)) {
            talk.open("30610-09.html");
        } else {
            talk.open(talk.progress().get(STONE_BEFORE) == 0 ? "30610-08.html" : "30610-14.html");
        }
    }

    private void chooseAgain(QuestClick click, Recipe recipe, String page) {
        if (hasAStone(click.player())) {
            click.openNothingHere();
            return;
        }

        click.progress().set(STONE_BEFORE, recipeOf(click.progress()).kind());
        choose(click, recipe);
        click.open(page);
    }

    private boolean hasAllFor(Player player, Recipe recipe) {
        return (items.count(player, TOAD_SKIN) >= recipe.skins())
                && recipe.others().stream().allMatch(other -> items.count(player, other.getId()) >= other.getCount());
    }

    private void makeTheStone(QuestClick click, Recipe recipe, String page) {
        final Player player = click.player();
        if (recipeOf(click.progress()) != recipe) {
            click.openNothingHere();
        } else if ((items.count(player, TOAD_SKIN) >= recipe.skins()) && items.take(player, recipe.others())) {
            items.takeAll(player, TOAD_SKIN, recipe.list());
            items.give(player, recipe.stone(), 1);
            click.progress().advanceTo(ASK_BYRON);
            click.open(page);
        } else {
            click.open("30608-01.html");
        }
    }

    private boolean hasAStone(Player player) {
        return items.has(player, FAIRY_STONE) || items.has(player, DELUXE_FAIRY_STONE);
    }

    private void showByronTheStone(QuestTalk talk) {
        final boolean isDeluxe = items.has(talk.player(), DELUXE_FAIRY_STONE);
        if (!hasAStone(talk.player())) {
            talk.open("30711-09.html");
        } else if (talk.progress().isAtStep(FIND_A_FAIRY)) {
            talk.open(isDeluxe ? "30711-08.html" : "30711-07.html");
        } else if (talk.progress().get(STONE_BEFORE) == 0) {
            talk.open("30711-01.html");
        } else {
            talk.progress().advanceTo(FIND_A_FAIRY);
            talk.open(isDeluxe ? "30711-06.html" : "30711-05.html");
        }
    }

    private void endangerTheStone(Attack attack) {
        final Player player = attack.player();
        if (quests.of(player, getClass()).isStarted()
                && items.has(player, DELUXE_FAIRY_STONE)
                && (ClockBridge.random().nextInt(100) < PERCENT_TO_BREAK_THE_STONE)) {
            items.takeAll(player, DELUXE_FAIRY_STONE);
            quests.playMilestone(player);
            speech.say(attack.npc(), NpcStringId.THE_STONE_THE_ELVEN_STONE_BROKE);
        }
    }

    private boolean giveTheStoneAway(QuestClick click, int stone) {
        if (!items.take(click.player(), stone, 1)) {
            click.openNothingHere();
            return false;
        }

        click.progress().advanceTo(FIND_A_DRAKE);
        return true;
    }

    private void handOverTheJuice(QuestClick click, String page) {
        if (items.has(click.player(), MONKSHOOD_JUICE)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), MONKSHOOD_JUICE, 1);
        click.open(page);
    }

    private void promiseToHelp(QuestClick click, Drake drake) {
        if (!items.take(click.player(), MONKSHOOD_JUICE, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), drake.scale(), 1);
        click.progress().set(THIEF, drake.thief());
        click.progress().advanceTo(FIND_THE_EGGS);
        click.open(drake.sendingPage());
    }

    /** Also the first drake asked by a player of whom it is not written down. */
    private static boolean isHelped(QuestProgress progress, Drake drake) {
        return (progress.get(THIEF) == 0) || (progress.get(THIEF) == drake.thief());
    }

    private static void rememberIfUnknown(QuestProgress progress, Drake drake) {
        if (progress.get(THIEF) == 0) {
            progress.set(THIEF, drake.thief());
        }
    }

    /** Of a player of the old quest only the scale in the bag tells which drake they help. */
    private boolean isAfterTheThief(Player player, Drake drake) {
        final int thief = quests.of(player, getClass()).get(THIEF);
        return thief == 0 ? items.has(player, drake.scale()) : thief == drake.thief();
    }

    private boolean hasAllEggs(Player player, Drake drake) {
        return items.count(player, drake.egg()) >= STOLEN_EGGS;
    }

    private void askForTheEggs(QuestTalk talk, Drake drake) {
        rememberIfUnknown(talk.progress(), drake);
        if (!hasAllEggs(talk.player(), drake)) {
            talk.open(drake.waitingPage());
        } else if (drake.npc() == KALIBRAN) {
            talk.open("30750-04.html");
        } else {
            returnTheEggs(talk.player(), talk.progress(), drake);
            talk.open(drake.thankingPage());
        }
    }

    /** All but the one that was promised. */
    private void returnTheEggs(Player player, QuestProgress progress, Drake drake) {
        items.takeAll(player, drake.scale(), drake.egg());
        items.give(player, drake.egg(), 1);
        progress.advanceTo(HATCH_THE_EGG);
    }

    private Optional<Drake> motherOfTheEgg(Player player) {
        return DRAKES.stream().filter(drake -> items.has(player, drake.egg())).findFirst();
    }

    private void giveTheEgg(QuestClick click) {
        final Optional<Drake> mother = motherOfTheEgg(click.player());
        if (mother.isEmpty()) {
            click.openNothingHere();
        } else if (click.progress().isAtStep(DECIDE_ON_THE_DUST)) {
            click.open("30747-12.html");
        } else if ((recipeOf(click.progress()) == DELUXE) && items.has(click.player(), FAIRY_DUST)) {
            click.progress().advanceQuietlyTo(DECIDE_ON_THE_DUST);
            click.open("30747-12.html");
        } else {
            hatch(click, mother.get(), false);
            click.open("30747-16.html");
        }
    }

    private void keepTheDust(QuestClick click) {
        final Optional<Drake> mother = motherOfTheEgg(click.player());
        if (mother.isEmpty()) {
            click.openNothingHere();
            return;
        }

        hatch(click, mother.get(), items.has(click.player(), FAIRY_DUST));
        click.open("30747-13.html");
    }

    private void giveTheDust(QuestClick click) {
        final Player player = click.player();
        final Optional<Drake> mother = motherOfTheEgg(player);
        if (mother.isEmpty() || !items.take(player, FAIRY_DUST, 1)) {
            click.openNothingHere();
            return;
        }

        final boolean isArmor = ClockBridge.random().nextInt(100) < PERCENT_OF_ARMOR;
        if (isArmor) {
            items.give(player, HATCHLING_ARMOR, 1);
        } else {
            items.give(player, HATCHLING_FOOD, 20);
        }
        hatch(click, mother.get(), true);
        click.open(isArmor ? "30747-14.html" : "30747-15.html");
    }

    /** @param withDust better flutes for who has brought the dust as far as this, whether Mimyu gets it or not */
    private void hatch(QuestClick click, Drake mother, boolean withDust) {
        final int draw = ClockBridge.random().nextInt(100) - mother.percentMoreForWind();
        final int flute;
        if (draw < (withDust ? 45 : 50)) {
            flute = DRAGONFLUTE_OF_WIND;
        } else if (draw < (withDust ? 75 : 85)) {
            flute = DRAGONFLUTE_OF_STAR;
        } else {
            flute = DRAGONFLUTE_OF_TWILIGHT;
        }
        items.give(click.player(), flute, 1);
        click.progress().finishRepeatable();
    }
}
