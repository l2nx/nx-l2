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
package app.l2nx.highfive.scripts.quests.Q10275_ContainingTheAttributePower;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.casting.Casting;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Containing the Attribute Power (10275)<br>
 * Original Jython script by Kerberos v1.0 on 2009/05/03.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q10275_ContainingTheAttributePower implements Script {
    // NPCs
    private static final int HOLLY = 30839;
    private static final int WEBER = 31307;
    private static final int YIN = 32325;
    private static final int YANG = 32326;

    // Monsters
    private static final int WATER = 27380;
    private static final int AIR = 27381;

    // Items
    private static final int YINSWORD = 13845;
    private static final int YANGSWORD = 13881;
    private static final int SOULPIECEWATER = 13861;
    private static final int SOULPIECEAIR = 13862;

    /** In the order of the links and of the pages 11 to 16. */
    private static final List<Integer> ORES = List.of(
            10521, // Rough Fire Ore
            10522, // Rough Water Ore
            10523, // Rough Earth Ore
            10524, // Rough Wind Ore
            10525, // Rough Dark Ore
            10526); // Rough Holy Ore

    // Skills
    private static final SkillHolder BLESSING_OF_FIRE = new SkillHolder(2635, 1);
    private static final SkillHolder BLESSING_OF_EARTH = new SkillHolder(2636, 1);

    // Misc
    private static final int MIN_LEVEL = 76;
    private static final int POWER_OF_THE_SWORD = 10;
    private static final int PIECES = 6;

    /** The same with both traders, and either of them sends the player to their own master. */
    private static final int HEAR_A_TRADER = 1;

    private static final Side WITH_YIN = Side.builder()
            .trader(HOLLY)
            .master(YIN)
            .sword(YINSWORD)
            .attribute(Elementals.FIRE)
            .blessing(BLESSING_OF_FIRE)
            .sprite(WATER)
            .piece(SOULPIECEWATER)
            .meetTheMaster(2)
            .build();
    private static final Side WITH_YANG = Side.builder()
            .trader(WEBER)
            .master(YANG)
            .sword(YANGSWORD)
            .attribute(Elementals.EARTH)
            .blessing(BLESSING_OF_EARTH)
            .sprite(AIR)
            .piece(SOULPIECEAIR)
            .meetTheMaster(7)
            .build();

    /**
     * One of the two ways through the quest.
     *
     * @param attribute of the sword
     * @param meetTheMaster the first step of this way, the others follow it
     */
    @Builder(toBuilder = true)
    private record Side(
            int trader,
            int master,
            int sword,
            byte attribute,
            SkillHolder blessing,
            int sprite,
            int piece,
            int meetTheMaster) {
        int hunt() {
            return meetTheMaster + 1;
        }

        int bringThePieces() {
            return meetTheMaster + 2;
        }

        int huntAgain() {
            return meetTheMaster + 3;
        }

        int chooseTheOre() {
            return meetTheMaster + 4;
        }

        String traderPage(String name) {
            return trader + name;
        }

        String masterPage(String name) {
            return master + name;
        }
    }

    private final Quests quests;
    private final Items items;
    private final Casting casting;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 10275).items(YINSWORD, YANGSWORD, SOULPIECEWATER, SOULPIECEAIR);

        for (Side side : List.of(WITH_YIN, WITH_YANG)) {
            registerTrader(quest, side);
            registerMaster(quest, side);
            registerHunt(quest, side, side.hunt(), side.bringThePieces());
            registerHunt(quest, side, side.huntAgain(), side.chooseTheOre());
        }
    }

    private void registerTrader(QuestRegistration quest, Side side) {
        quest.start(side.trader())
                .requires(player -> player.getLevel() >= MIN_LEVEL, side.traderPage("-00.html"))
                .offer(side.traderPage("-01.htm"))
                .accept(side.traderPage("-02.html"));
        quest.talk(side.trader()).atStep(HEAR_A_TRADER).open(side.traderPage("-03.html"));
        quest.link(side.trader(), side.traderPage("-04.html"))
                .atStep(HEAR_A_TRADER)
                .open();
        quest.link(side.trader(), side.traderPage("-05.html"))
                .atStep(HEAR_A_TRADER)
                .run(click -> {
                    click.progress().advanceTo(side.meetTheMaster());
                    click.open(side.traderPage("-05.html"));
                });
        quest.talk(side.trader()).atStep(side.meetTheMaster()).open(side.traderPage("-05.html"));
        quest.talkAfterwards(side.trader()).open(side.traderPage("-0a.html"));
    }

    private void registerMaster(QuestRegistration quest, Side side) {
        quest.talk(side.master()).atStep(side.meetTheMaster()).open(side.masterPage("-01.html"));
        quest.link(side.master(), side.masterPage("-02.html"))
                .atStep(side.meetTheMaster())
                .open();
        quest.link(side.master(), side.masterPage("-03.html"))
                .atStep(side.meetTheMaster())
                .run(click -> beginTheHunt(click, side));

        quest.talk(side.master()).atStep(side.hunt(), side.huntAgain()).open(side.masterPage("-04.html"));
        quest.link(side.master(), side.masterPage("-05.html"))
                .atStep(side.hunt(), side.huntAgain())
                .open();
        quest.link(side.master(), side.masterPage("-06.html"))
                .atStep(side.hunt(), side.huntAgain())
                .run(click -> replaceTheSword(click, side));

        quest.talk(side.master()).atStep(side.bringThePieces()).run(talk -> takeThePieces(talk, side));
        quest.link(side.master(), side.masterPage("-09.html"))
                .atStep(side.bringThePieces())
                .run(click -> beginTheSecondHunt(click, side));

        quest.talk(side.master()).atStep(side.chooseTheOre()).open(side.masterPage("-10.html"));
        for (int number = 1; number <= ORES.size(); number++) {
            final int ore = ORES.get(number - 1);
            final String page = side.masterPage("-1" + number + ".html");
            quest.link(side.master(), String.valueOf(number))
                    .atStep(side.chooseTheOre())
                    .run(click -> reward(click, ore, page));
        }
    }

    private void registerHunt(QuestRegistration quest, Side side, int hunt, int next) {
        quest.kill(side.sprite()).atStep(hunt).byKiller().run(kill -> {
            if (holds(kill.player(), side.sword()) && collectAPiece(kill, side)) {
                kill.progress().advanceQuietlyTo(next);
            }
        });
    }

    private static boolean holds(Player player, int sword) {
        return player.getActiveWeaponItem().getId() == sword;
    }

    private boolean collectAPiece(QuestKill kill, Side side) {
        return items.collect(kill.player(), kill.npc(), side.piece(), 1, PIECES, 0.3);
    }

    private void beginTheHunt(QuestClick click, Side side) {
        click.progress().advanceTo(side.hunt());
        giveTheSword(click.player(), side);
        click.open(side.masterPage("-03.html"));
    }

    private void replaceTheSword(QuestClick click, Side side) {
        final boolean hadOne = items.take(click.player(), side.sword(), 1);
        giveTheSword(click.player(), side);
        click.open(side.masterPage(hadOne ? "-07.html" : "-06.html"));
    }

    private void takeThePieces(QuestTalk talk, Side side) {
        items.takeAll(talk.player(), side.sword(), side.piece());
        talk.open(side.masterPage("-08.html"));
    }

    private void beginTheSecondHunt(QuestClick click, Side side) {
        click.progress().advanceTo(side.huntAgain());
        casting.strikeEach(List.of(click.player()), side.blessing());
        giveTheSword(click.player(), side);
        click.open(side.masterPage("-09.html"));
    }

    private void giveTheSword(Player player, Side side) {
        items.give(player, side.sword(), new Elementals(side.attribute(), POWER_OF_THE_SWORD));
    }

    private void reward(QuestClick click, int ore, String page) {
        items.give(click.player(), ore, 2);
        quests.rewardExperience(click.player(), 202160, 20375);
        click.progress().finish();
        click.open(page);
    }
}
