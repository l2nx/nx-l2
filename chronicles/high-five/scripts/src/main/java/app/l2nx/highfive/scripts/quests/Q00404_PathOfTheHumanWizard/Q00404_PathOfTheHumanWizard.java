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
package app.l2nx.highfive.scripts.quests.Q00404_PathOfTheHumanWizard;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Human Wizard (404)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00404_PathOfTheHumanWizard implements Script {
    // NPCs
    private static final int PARINA = 30391;
    private static final int EARTH_SNAKE = 30409;
    private static final int WASTELAND_LIZARDMAN = 30410;
    private static final int FLAME_SALAMANDER = 30411;
    private static final int WIND_SYLPH = 30412;
    private static final int WATER_UNDINE = 30413;

    // Items
    private static final int MAP_OF_LUSTER = 1280;
    private static final int KEY_OF_FLAME = 1281;
    private static final int FLAME_EARING = 1282;
    private static final int BROKEN_BRONZE_MIRROR = 1283;
    private static final int WIND_FEATHER = 1284;
    private static final int WIND_BANGLE = 1285;
    private static final int RAMAS_DIARY = 1286;
    private static final int SPARKLE_PEBBLE = 1287;
    private static final int WATER_NECKLACE = 1288;
    private static final int RUSTY_COIN = 1289;
    private static final int RED_SOIL = 1290;
    private static final int EARTH_RING = 1291;

    // Reward
    private static final int BEAD_OF_SEASON = 1292;

    // Monsters
    private static final int RED_BEAR = 20021;
    private static final int RATMAN_WARRIOR = 20359;

    // Quest Monster
    private static final int WATER_SEER = 27030;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int PEBBLES = 2;

    private static final int FIND_THE_MAP = 2;
    private static final int BRING_THE_KEY = 3;
    private static final int FLAME_IS_DONE = 4;
    private static final int ASK_FOR_A_FEATHER = 5;
    private static final int BRING_THE_FEATHER = 6;
    private static final int WIND_IS_DONE = 7;
    private static final int HUNT_THE_SEERS = 8;
    private static final int BRING_THE_PEBBLES = 9;
    private static final int WATER_IS_DONE = 10;
    private static final int DIG_THE_SOIL = 11;
    private static final int BRING_THE_SOIL = 12;
    private static final int EARTH_IS_DONE = 13;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 404)
                .items(
                        MAP_OF_LUSTER,
                        KEY_OF_FLAME,
                        FLAME_EARING,
                        BROKEN_BRONZE_MIRROR,
                        WIND_FEATHER,
                        WIND_BANGLE,
                        RAMAS_DIARY,
                        SPARKLE_PEBBLE,
                        WATER_NECKLACE,
                        RUSTY_COIN,
                        RED_SOIL,
                        EARTH_RING);

        quest.start(PARINA)
                .offer("30391-04.htm")
                .requires(click -> click.player().getPlayerClass() != PlayerClass.WIZARD, "30391-02a.htm")
                .requires(click -> click.player().getPlayerClass() == PlayerClass.MAGE, "30391-01.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30391-02.htm")
                .requires(click -> !items.has(click.player(), BEAD_OF_SEASON), "30391-03.htm")
                .accept("ACCEPT", click -> click.open("30391-07.htm"));
        quest.talkAfterwards(PARINA, player -> items.has(player, BEAD_OF_SEASON))
                .open("30391-03.htm");
        // The elements may be visited out of the order of the steps: what the player holds tells what each still wants.
        quest.talk(PARINA).atAnyStep().run(this::talkToParina);
        quest.talk(EARTH_SNAKE).atAnyStep().run(this::talkToTheSnake);
        quest.talk(WASTELAND_LIZARDMAN).atAnyStep().run(this::talkToTheLizardman);
        quest.talk(FLAME_SALAMANDER).atAnyStep().run(this::talkToTheSalamander);
        quest.talk(WIND_SYLPH).atAnyStep().run(this::talkToTheSylph);
        quest.talk(WATER_UNDINE).atAnyStep().run(this::talkToTheUndine);

        quest.link(WASTELAND_LIZARDMAN, "30410-02.html").atAnyStep().open();
        quest.link(WASTELAND_LIZARDMAN, "30410-03.html").atAnyStep().run(this::takeTheFeather);

        quest.kill(RED_BEAR).atAnyStep().byKiller().run(kill -> find(kill, RUSTY_COIN, RED_SOIL, 0.2, BRING_THE_SOIL));
        quest.kill(RATMAN_WARRIOR)
                .atAnyStep()
                .byKiller()
                .run(kill -> find(kill, MAP_OF_LUSTER, KEY_OF_FLAME, 0.8, BRING_THE_KEY));
        quest.kill(WATER_SEER).atAnyStep().byKiller().run(this::collectAPebble);
    }

    private void takeTheFeather(QuestClick click) {
        if (items.has(click.player(), BROKEN_BRONZE_MIRROR) && !items.has(click.player(), WIND_FEATHER)) {
            items.give(click.player(), WIND_FEATHER, 1);
            click.progress().advanceTo(BRING_THE_FEATHER);
            click.open("30410-03.html");
        }
    }

    private void talkToParina(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, FLAME_EARING, WIND_BANGLE, WATER_NECKLACE, EARTH_RING)) {
            talk.open("30391-05.html");
            return;
        }

        items.rewardAdena(player, 163800);
        if (!items.has(player, BEAD_OF_SEASON)) {
            items.give(player, BEAD_OF_SEASON, 1);
        }
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320534, 23152);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456128, 29850);
        } else {
            quests.rewardExperience(player, 591724, 36548);
        }
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30391-06.html");
    }

    private void talkToTheSnake(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, WATER_NECKLACE) && !items.has(player, RUSTY_COIN) && !items.has(player, EARTH_RING)) {
            items.give(player, RUSTY_COIN, 1);
            talk.progress().advanceTo(DIG_THE_SOIL);
            talk.open("30409-01.html");
        } else if (items.has(player, RUSTY_COIN)) {
            if (!items.has(player, RED_SOIL)) {
                talk.open("30409-02.html");
            } else {
                items.take(player, RUSTY_COIN, 1);
                items.take(player, RED_SOIL, 1);
                if (!items.has(player, EARTH_RING)) {
                    items.give(player, EARTH_RING, 1);
                }
                talk.progress().advanceTo(EARTH_IS_DONE);
                talk.open("30409-03.html");
            }
        } else if (items.has(player, EARTH_RING)) {
            talk.open("30409-04.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void talkToTheLizardman(QuestTalk talk) {
        if (!items.has(talk.player(), BROKEN_BRONZE_MIRROR)) {
            talk.openNothingHere();
            return;
        }

        talk.open(items.has(talk.player(), WIND_FEATHER) ? "30410-04.html" : "30410-01.html");
    }

    private void talkToTheSalamander(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, MAP_OF_LUSTER) && !items.has(player, FLAME_EARING)) {
            items.give(player, MAP_OF_LUSTER, 1);
            talk.progress().advanceTo(FIND_THE_MAP);
            talk.open("30411-01.html");
        } else if (!items.has(player, MAP_OF_LUSTER)) {
            talk.open("30411-04.html");
        } else if (!items.has(player, KEY_OF_FLAME)) {
            talk.open("30411-02.html");
        } else {
            items.take(player, MAP_OF_LUSTER, 1);
            items.take(player, KEY_OF_FLAME, 1);
            if (!items.has(player, FLAME_EARING)) {
                items.give(player, FLAME_EARING, 1);
            }
            talk.progress().advanceTo(FLAME_IS_DONE);
            talk.open("30411-03.html");
        }
    }

    private void talkToTheSylph(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, FLAME_EARING)
                && !items.has(player, BROKEN_BRONZE_MIRROR)
                && !items.has(player, WIND_BANGLE)) {
            items.give(player, BROKEN_BRONZE_MIRROR, 1);
            talk.progress().advanceTo(ASK_FOR_A_FEATHER);
            talk.open("30412-01.html");
        } else if (items.has(player, BROKEN_BRONZE_MIRROR)) {
            if (!items.has(player, WIND_FEATHER)) {
                talk.open("30412-02.html");
            } else {
                items.take(player, BROKEN_BRONZE_MIRROR, 1);
                items.take(player, WIND_FEATHER, 1);
                if (!items.has(player, WIND_BANGLE)) {
                    items.give(player, WIND_BANGLE, 1);
                }
                talk.progress().advanceTo(WIND_IS_DONE);
                talk.open("30412-03.html");
            }
        } else if (items.has(player, WIND_BANGLE)) {
            talk.open("30412-04.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void talkToTheUndine(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, WIND_BANGLE) && !items.has(player, RAMAS_DIARY) && !items.has(player, WATER_NECKLACE)) {
            items.give(player, RAMAS_DIARY, 1);
            talk.progress().advanceTo(HUNT_THE_SEERS);
            talk.open("30413-01.html");
        } else if (items.has(player, RAMAS_DIARY)) {
            if (items.count(player, SPARKLE_PEBBLE) < PEBBLES) {
                talk.open("30413-02.html");
            } else {
                items.take(player, RAMAS_DIARY, 1);
                items.takeAll(player, SPARKLE_PEBBLE);
                if (!items.has(player, WATER_NECKLACE)) {
                    items.give(player, WATER_NECKLACE, 1);
                }
                talk.progress().advanceTo(WATER_IS_DONE);
                talk.open("30413-03.html");
            }
        } else if (items.has(player, WATER_NECKLACE)) {
            talk.open("30413-04.html");
        } else {
            talk.openNothingHere();
        }
    }

    /** @param errand the item that shows the player was sent for this one */
    private void find(QuestKill kill, int errand, int trophy, double chance, int nextStep) {
        if (items.has(kill.player(), errand)
                && !items.has(kill.player(), trophy)
                && items.collect(kill.player(), kill.npc(), trophy, 1, 1, chance)) {
            kill.progress().advanceQuietlyTo(nextStep);
        }
    }

    private void collectAPebble(QuestKill kill) {
        if (items.has(kill.player(), RAMAS_DIARY)
                && (items.count(kill.player(), SPARKLE_PEBBLE) < PEBBLES)
                && items.collect(kill.player(), kill.npc(), SPARKLE_PEBBLE, 1, PEBBLES, 0.8)) {
            kill.progress().advanceQuietlyTo(BRING_THE_PEBBLES);
        }
    }
}
