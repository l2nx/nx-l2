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
package app.l2nx.highfive.scripts.quests.Q00108_JumbleTumbleDiamondFuss;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Jumble, Tumble, Diamond Fuss (108)
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00108_JumbleTumbleDiamondFuss implements Script {
    // NPCs
    private static final int COLLECTOR_GOUPH = 30523;
    private static final int TRADER_REEP = 30516;
    private static final int CARRIER_TOROCCO = 30555;
    private static final int MINER_MARON = 30529;
    private static final int BLACKSMITH_BRUNON = 30526;
    private static final int WAREHOUSE_KEEPER_MURDOC = 30521;
    private static final int WAREHOUSE_KEEPER_AIRY = 30522;

    // Monsters
    private static final int GOBLIN_BRIGAND_LEADER = 20323;
    private static final int GOBLIN_BRIGAND_LIEUTENANT = 20324;
    private static final int BLADE_BAT = 20480;
    private static final Map<Integer, Double> GEM_CHANCES =
            Map.of(GOBLIN_BRIGAND_LEADER, 0.8, GOBLIN_BRIGAND_LIEUTENANT, 0.6);

    // Items
    private static final int LESSER_HEALING_POTION = 1060;
    private static final int SILVERSMITH_HAMMER = 1511;
    private static final int GOUPHS_CONTRACT = 1559;
    private static final int REEPS_CONTRACT = 1560;
    private static final int ELVEN_WINE = 1561;
    private static final int BRUNONS_DICE = 1562;
    private static final int BRUNONS_CONTRACT = 1563;
    private static final int AQUAMARINE = 1564;
    private static final int CHRYSOBERYL = 1565;
    private static final int GEM_BOX = 1566;
    private static final int COAL_PIECE = 1567;
    private static final int BRUNONS_LETTER = 1568;
    private static final int BERRY_TART = 1569;
    private static final int BAT_DIAGRAM = 1570;
    private static final int STAR_DIAMOND = 1571;
    private static final int SOULSHOTS_FOR_BEGINNERS = 5789;
    private static final int SPIRITSHOTS_FOR_BEGINNERS = 5790;
    private static final int[] ECHO_CRYSTALS = {
        4412, // Theme of Battle
        4413, // Theme of Love
        4414, // Theme of Solitude
        4415, // Theme of Feast
        4416 // Theme of Celebration
    };

    // Misc
    private static final int MIN_LEVEL = 10;
    private static final int ROOKIE_UNDER_LEVEL = 25;
    private static final int GEMS_NEEDED = 10;
    private static final double DIAMOND_CHANCE = 0.2;
    private static final int GUIDE_ERRAND = 100000;

    private static final int ASK_REEP = 1;
    private static final int FIND_TOROCCO = 2;
    private static final int FIND_MARON = 3;
    private static final int SEE_BRUNON = 4;
    private static final int HUNT_THE_GEMS = 5;
    private static final int BRING_THE_GEMS = 6;
    private static final int DELIVER_THE_GEM_BOX = 7;
    private static final int ASK_ABOUT_THE_COAL = 8;
    private static final int SEE_MURDOC = 9;
    private static final int SEE_AIRY = 10;
    private static final int HUNT_THE_BAT = 11;
    private static final int BRING_THE_DIAMOND = 12;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 108)
                .items(
                        GOUPHS_CONTRACT,
                        REEPS_CONTRACT,
                        ELVEN_WINE,
                        BRUNONS_DICE,
                        BRUNONS_CONTRACT,
                        AQUAMARINE,
                        CHRYSOBERYL,
                        GEM_BOX,
                        COAL_PIECE,
                        BRUNONS_LETTER,
                        BERRY_TART,
                        BAT_DIAGRAM,
                        STAR_DIAMOND);

        registerGouph(quest);
        registerDelivery(quest);
        registerBrunon(quest);
        registerWarehouse(quest);

        quest.giveAgain(items, COLLECTOR_GOUPH, GOUPHS_CONTRACT, ASK_REEP);
        quest.giveAgain(items, TRADER_REEP, REEPS_CONTRACT, FIND_TOROCCO);
        quest.giveAgain(items, CARRIER_TOROCCO, ELVEN_WINE, FIND_MARON);
        quest.giveAgain(items, MINER_MARON, BRUNONS_DICE, SEE_BRUNON);
        quest.giveAgain(items, BLACKSMITH_BRUNON, GEM_BOX, DELIVER_THE_GEM_BOX);
        quest.giveAgain(items, COLLECTOR_GOUPH, COAL_PIECE, ASK_ABOUT_THE_COAL);
        quest.giveAgain(items, BLACKSMITH_BRUNON, BRUNONS_LETTER, SEE_MURDOC);
        quest.giveAgain(items, WAREHOUSE_KEEPER_MURDOC, BERRY_TART, SEE_AIRY);

        // Also at the next step: who has lost a find since then makes it again.
        quest.kill(GOBLIN_BRIGAND_LEADER, GOBLIN_BRIGAND_LIEUTENANT)
                .atStep(HUNT_THE_GEMS, BRING_THE_GEMS)
                .byKiller()
                .run(this::findTheGems);
        quest.kill(BLADE_BAT).atStep(HUNT_THE_BAT, BRING_THE_DIAMOND).byKiller().run(this::findTheDiamond);
    }

    private void registerGouph(QuestRegistration quest) {
        quest.start(COLLECTOR_GOUPH)
                .requires(player -> player.getRace() == Race.DWARF, "30523-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30523-02.htm")
                .offer("30523-03.htm")
                .accept("30523-04.htm", this::begin);
        quest.talk(COLLECTOR_GOUPH).atStep(ASK_REEP).open("30523-05.html");
        quest.talk(COLLECTOR_GOUPH)
                .atStep(FIND_TOROCCO, FIND_MARON, SEE_BRUNON, HUNT_THE_GEMS, BRING_THE_GEMS)
                .open("30523-06.html");
        quest.talk(COLLECTOR_GOUPH)
                .atStep(DELIVER_THE_GEM_BOX)
                .run(talk -> swap(talk, GEM_BOX, COAL_PIECE, ASK_ABOUT_THE_COAL, "30523-07.html"));
        quest.talk(COLLECTOR_GOUPH)
                .atStep(ASK_ABOUT_THE_COAL, SEE_MURDOC, SEE_AIRY, HUNT_THE_BAT)
                .open("30523-08.html");
        quest.talk(COLLECTOR_GOUPH).atStep(BRING_THE_DIAMOND).run(this::reward);
    }

    /** The way of the diamond: the trader, the carrier and the miner. */
    private void registerDelivery(QuestRegistration quest) {
        quest.talk(TRADER_REEP)
                .atStep(ASK_REEP)
                .run(talk -> swap(talk, GOUPHS_CONTRACT, REEPS_CONTRACT, FIND_TOROCCO, "30516-01.html"));
        quest.talk(TRADER_REEP)
                .atStep(
                        FIND_TOROCCO,
                        FIND_MARON,
                        SEE_BRUNON,
                        HUNT_THE_GEMS,
                        BRING_THE_GEMS,
                        DELIVER_THE_GEM_BOX,
                        ASK_ABOUT_THE_COAL,
                        SEE_MURDOC,
                        SEE_AIRY,
                        HUNT_THE_BAT,
                        BRING_THE_DIAMOND)
                .open("30516-02.html");

        quest.talk(CARRIER_TOROCCO).atStep(FIND_TOROCCO).open("30555-01.html");
        quest.talk(CARRIER_TOROCCO).atStep(FIND_MARON).open("30555-03.html");
        quest.talk(CARRIER_TOROCCO).atStep(DELIVER_THE_GEM_BOX).open("30555-04.html");
        quest.talk(CARRIER_TOROCCO)
                .atStep(
                        ASK_REEP,
                        SEE_BRUNON,
                        HUNT_THE_GEMS,
                        BRING_THE_GEMS,
                        ASK_ABOUT_THE_COAL,
                        SEE_MURDOC,
                        SEE_AIRY,
                        HUNT_THE_BAT,
                        BRING_THE_DIAMOND)
                .open("30555-05.html");
        quest.link(CARRIER_TOROCCO, "30555-02.html").atStep(FIND_TOROCCO).run(this::takeTheWine);

        quest.talk(MINER_MARON)
                .atStep(FIND_MARON)
                .run(talk -> swap(talk, ELVEN_WINE, BRUNONS_DICE, SEE_BRUNON, "30529-01.html"));
        quest.talk(MINER_MARON).atStep(SEE_BRUNON).open("30529-02.html");
        quest.talk(MINER_MARON)
                .atStep(
                        HUNT_THE_GEMS,
                        BRING_THE_GEMS,
                        DELIVER_THE_GEM_BOX,
                        ASK_ABOUT_THE_COAL,
                        SEE_MURDOC,
                        SEE_AIRY,
                        HUNT_THE_BAT,
                        BRING_THE_DIAMOND)
                .open("30529-03.html");
    }

    private void registerBrunon(QuestRegistration quest) {
        quest.talk(BLACKSMITH_BRUNON).atStep(SEE_BRUNON).open("30526-01.html");
        quest.talk(BLACKSMITH_BRUNON).atStep(HUNT_THE_GEMS).open("30526-03.html");
        quest.talk(BLACKSMITH_BRUNON).atStep(BRING_THE_GEMS).run(this::takeTheGems);
        quest.talk(BLACKSMITH_BRUNON).atStep(DELIVER_THE_GEM_BOX).open("30526-05.html");
        quest.talk(BLACKSMITH_BRUNON)
                .atStep(ASK_ABOUT_THE_COAL)
                .run(talk -> swap(talk, COAL_PIECE, BRUNONS_LETTER, SEE_MURDOC, "30526-06.html"));
        quest.talk(BLACKSMITH_BRUNON).atStep(SEE_MURDOC).open("30526-07.html");
        quest.talk(BLACKSMITH_BRUNON)
                .atStep(SEE_AIRY, HUNT_THE_BAT, BRING_THE_DIAMOND)
                .open("30526-08.html");
        quest.link(BLACKSMITH_BRUNON, "30526-02.html").atStep(SEE_BRUNON).run(this::takeTheDice);
    }

    private void registerWarehouse(QuestRegistration quest) {
        quest.talk(WAREHOUSE_KEEPER_MURDOC)
                .atStep(SEE_MURDOC)
                .run(talk -> swap(talk, BRUNONS_LETTER, BERRY_TART, SEE_AIRY, "30521-01.html"));
        quest.talk(WAREHOUSE_KEEPER_MURDOC).atStep(SEE_AIRY).open("30521-02.html");
        quest.talk(WAREHOUSE_KEEPER_MURDOC)
                .atStep(HUNT_THE_BAT, BRING_THE_DIAMOND)
                .open("30521-03.html");

        quest.talk(WAREHOUSE_KEEPER_AIRY)
                .atStep(SEE_AIRY)
                .run(talk -> swap(talk, BERRY_TART, BAT_DIAGRAM, HUNT_THE_BAT, "30522-01.html"));
        quest.talk(WAREHOUSE_KEEPER_AIRY).atStep(HUNT_THE_BAT).open("30522-02.html");
        quest.talk(WAREHOUSE_KEEPER_AIRY).atStep(BRING_THE_DIAMOND).open("30522-03.html");
        quest.talk(WAREHOUSE_KEEPER_AIRY)
                .atStep(
                        ASK_REEP,
                        FIND_TOROCCO,
                        FIND_MARON,
                        SEE_BRUNON,
                        HUNT_THE_GEMS,
                        BRING_THE_GEMS,
                        DELIVER_THE_GEM_BOX,
                        ASK_ABOUT_THE_COAL,
                        SEE_MURDOC)
                .open("30522-04.html");
    }

    /** A thing that one NPC takes from the player, who gets another one for it and goes on. */
    private void swap(QuestTalk talk, int taken, int given, int step, String page) {
        final Player player = talk.player();
        if (!items.take(player, taken, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(player, given, 1);
        talk.progress().advanceTo(step);
        talk.open(page);
    }

    private void begin(QuestClick click) {
        items.give(click.player(), GOUPHS_CONTRACT, 1);
        click.open("30523-04.htm");
    }

    private void takeTheWine(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, REEPS_CONTRACT, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(player, ELVEN_WINE, 1);
        click.progress().advanceTo(FIND_MARON);
        click.open("30555-02.html");
    }

    private void takeTheDice(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, BRUNONS_DICE, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(player, BRUNONS_CONTRACT, 1);
        click.progress().advanceTo(HUNT_THE_GEMS);
        click.open("30526-02.html");
    }

    private void findTheGems(QuestKill kill) {
        final Player player = kill.player();
        if (hasAllGems(player)) {
            return;
        }

        final double chance = GEM_CHANCES.get(kill.npc().getId());
        // Both say whether that kind is full now: the sound of a found item only when one of the two is.
        final boolean aquamarines = items.collect(player, kill.npc(), AQUAMARINE, 1, 1, GEMS_NEEDED, chance, false);
        final boolean chrysoberyls = items.collect(player, kill.npc(), CHRYSOBERYL, 1, 1, GEMS_NEEDED, chance, false);
        if (aquamarines && chrysoberyls) {
            kill.progress().advanceTo(BRING_THE_GEMS);
        } else if (aquamarines || chrysoberyls) {
            quests.playFound(player);
        }
    }

    private boolean hasAllGems(Player player) {
        return (items.count(player, AQUAMARINE) >= GEMS_NEEDED) && (items.count(player, CHRYSOBERYL) >= GEMS_NEEDED);
    }

    private void takeTheGems(QuestTalk talk) {
        final Player player = talk.player();
        if (!hasAllGems(player)) {
            talk.open("30526-03.html");
            return;
        }

        items.takeAll(player, BRUNONS_CONTRACT, AQUAMARINE, CHRYSOBERYL);
        items.give(player, GEM_BOX, 1);
        talk.progress().advanceTo(DELIVER_THE_GEM_BOX);
        talk.open("30526-04.html");
    }

    private void findTheDiamond(QuestKill kill) {
        final Player player = kill.player();
        if (!items.has(player, STAR_DIAMOND) && items.collect(player, kill.npc(), STAR_DIAMOND, 1, 1, DIAMOND_CHANCE)) {
            items.takeAll(player, BAT_DIAGRAM);
            kill.progress().advanceQuietlyTo(BRING_THE_DIAMOND);
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, STAR_DIAMOND)) {
            talk.open("30523-08.html");
            return;
        }

        if (player.getLevel() < ROOKIE_UNDER_LEVEL) {
            if (player.isMageClass()) {
                items.give(player, SPIRITSHOTS_FOR_BEGINNERS, 3000);
                player.tell(new SoundPlayed("tutorial_voice_027"));
            } else {
                items.give(player, SOULSHOTS_FOR_BEGINNERS, 7000);
                player.tell(new SoundPlayed("tutorial_voice_026"));
            }
        }
        NewbieGuide.finishErrand(
                player,
                GUIDE_ERRAND,
                NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        quests.rewardExperience(player, 34565, 2962);
        items.rewardAdena(player, 14666);
        items.give(player, LESSER_HEALING_POTION, 100);
        for (int crystal : ECHO_CRYSTALS) {
            items.give(player, crystal, 10);
        }
        items.give(player, SILVERSMITH_HAMMER, 1);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30523-09.html");
    }
}
