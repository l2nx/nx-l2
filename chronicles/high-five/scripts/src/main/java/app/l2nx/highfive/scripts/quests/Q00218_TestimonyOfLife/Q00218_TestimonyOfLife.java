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
package app.l2nx.highfive.scripts.quests.Q00218_TestimonyOfLife;

import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Testimony Of Life (218)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00218_TestimonyOfLife implements Script {
    // NPCs
    private static final int HIERARCH_ASTERIOS = 30154;
    private static final int BLACKSMITH_PUSHKIN = 30300;
    private static final int THALIA = 30371;
    private static final int PRIEST_ADONIUS = 30375;
    private static final int ARKENIA = 30419;
    private static final int MASTER_CARDIEN = 30460;
    private static final int ISAEL_SILVERSHADOW = 30655;

    // Items
    private static final int TALINS_SPEAR = 3026;
    private static final int CARDIENS_LETTER = 3141;
    private static final int CAMOMILE_CHARM = 3142;
    private static final int HIERARCHS_LETTER = 3143;
    private static final int MOONFLOWER_CHARM = 3144;
    private static final int GRAIL_DIAGRAM = 3145;
    private static final int THALIAS_1ST_LETTER = 3146;
    private static final int THALIAS_2ND_LETTER = 3147;
    private static final int THALIAS_INSTRUCTIONS = 3148;
    private static final int PUSHKINS_LIST = 3149;
    private static final int PURE_MITHRIL_CUP = 3150;
    private static final int ARKENIAS_CONTRACT = 3151;
    private static final int ARKENIAS_INSTRUCTIONS = 3152;
    private static final int ADONIUS_LIST = 3153;
    private static final int ANDARIEL_SCRIPTURE_COPY = 3154;
    private static final int STARDUST = 3155;
    private static final int ISAELS_INSTRUCTIONS = 3156;
    private static final int ISAELS_LETTER = 3157;
    private static final int GRAIL_OF_PURITY = 3158;
    private static final int TEARS_OF_UNICORN = 3159;
    private static final int WATER_OF_LIFE = 3160;
    private static final int PURE_MITHRIL_ORE = 3161;
    private static final int ANT_SOLDIER_ACID = 3162;
    private static final int WYRMS_TALON = 3163;
    private static final int SPIDER_ICHOR = 3164;
    private static final int HARPYS_DOWN = 3165;
    private static final int TALINS_SPEAR_BLADE = 3166;
    private static final int TALINS_SPEAR_SHAFT = 3167;
    private static final int TALINS_RUBY = 3168;
    private static final int TALINS_AQUAMARINE = 3169;
    private static final int TALINS_AMETHYST = 3170;
    private static final int TALINS_PERIDOT = 3171;
    /** In the order in which the lizardmen lose them. */
    private static final int[] PIECES_OF_THE_SPEAR = {
        TALINS_SPEAR_BLADE, TALINS_SPEAR_SHAFT, TALINS_RUBY, TALINS_AQUAMARINE, TALINS_AMETHYST, TALINS_PERIDOT
    };

    // Reward
    private static final int MARK_OF_LIFE = 3140;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int ANT_RECRUIT = 20082;
    private static final int ANT_PATROL = 20084;
    private static final int ANT_GUARD = 20086;
    private static final int ANT_SOLDIER = 20087;
    private static final int ANT_WARRIOR_CAPTAIN = 20088;
    private static final int HARPY = 20145;
    private static final int WYRM = 20176;
    private static final int MARSH_SPIDER = 20233;
    private static final int GUARDIAN_BASILISK = 20550;
    private static final int LETO_LIZARDMAN_SHAMAN = 20581;
    private static final int LETO_LIZARDMAN_OVERLORD = 20582;

    // Quest Monster
    private static final int UNICORN_OF_EVA = 27077;

    // Misc
    private static final int MIN_LEVEL = 37;
    private static final int ORES = 10;
    private static final int ACIDS = 20;
    private static final int TALONS = 20;
    private static final int ICHORS = 20;
    private static final int DOWNS = 20;

    private static final int MEET_ASTERIOS = 1;
    private static final int MEET_THALIA = 2;
    private static final int MEET_PUSHKIN = 3;
    private static final int HUNT_FOR_THE_CUP = 4;
    private static final int BRING_THE_MATERIALS = 5;
    private static final int BRING_THE_CUP = 6;
    private static final int MEET_ARKENIA = 7;
    private static final int MEET_ADONIUS = 8;
    private static final int HUNT_FOR_THE_COPY = 9;
    private static final int FETCH_THE_COPY = 10;
    private static final int BRING_THE_COPY = 11;
    private static final int BRING_THE_STARDUST = 12;
    // Nobody is set to 13 and 16.
    private static final int MEET_ISAEL = 14;
    private static final int HUNT_FOR_THE_SPEAR = 15;
    private static final int BRING_THE_PIECES = 16;
    private static final int BRING_THE_SPEAR = 17;
    private static final int KILL_THE_UNICORN = 18;
    private static final int BRING_THE_TEARS = 19;
    private static final int BRING_THE_WATER = 20;
    private static final int RETURN = 21;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 218)
                .items(
                        TALINS_SPEAR,
                        CARDIENS_LETTER,
                        CAMOMILE_CHARM,
                        HIERARCHS_LETTER,
                        MOONFLOWER_CHARM,
                        GRAIL_DIAGRAM,
                        THALIAS_1ST_LETTER,
                        THALIAS_2ND_LETTER,
                        THALIAS_INSTRUCTIONS,
                        PUSHKINS_LIST,
                        PURE_MITHRIL_CUP,
                        ARKENIAS_CONTRACT,
                        ARKENIAS_INSTRUCTIONS,
                        ADONIUS_LIST,
                        ANDARIEL_SCRIPTURE_COPY,
                        STARDUST,
                        ISAELS_INSTRUCTIONS,
                        ISAELS_LETTER,
                        GRAIL_OF_PURITY,
                        TEARS_OF_UNICORN,
                        WATER_OF_LIFE,
                        PURE_MITHRIL_ORE,
                        ANT_SOLDIER_ACID,
                        WYRMS_TALON,
                        SPIDER_ICHOR,
                        HARPYS_DOWN,
                        TALINS_SPEAR_BLADE,
                        TALINS_SPEAR_SHAFT,
                        TALINS_RUBY,
                        TALINS_AQUAMARINE,
                        TALINS_AMETHYST,
                        TALINS_PERIDOT);

        registerCardien(quest);
        registerAsterios(quest);
        registerThalia(quest);
        registerPushkin(quest);
        registerArkenia(quest);
        registerAdonius(quest);
        registerIsael(quest);
        registerTheHunt(quest);
    }

    private void registerCardien(QuestRegistration quest) {
        quest.start(MASTER_CARDIEN)
                .requires(player -> player.getRace() == Race.ELF, "30460-01.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30460-02.html")
                .requires(player -> player.isInCategory(CategoryType.ELF_2ND_GROUP), "30460-01a.html")
                .offer("30460-03.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(MASTER_CARDIEN).atStep(MEET_ASTERIOS).open("30460-05.html");
        quest.giveAgain(items, MASTER_CARDIEN, CARDIENS_LETTER, MEET_ASTERIOS);
        quest.talk(MASTER_CARDIEN)
                .atStep(
                        MEET_THALIA,
                        MEET_PUSHKIN,
                        HUNT_FOR_THE_CUP,
                        BRING_THE_MATERIALS,
                        BRING_THE_CUP,
                        MEET_ARKENIA,
                        MEET_ADONIUS,
                        HUNT_FOR_THE_COPY,
                        FETCH_THE_COPY,
                        BRING_THE_COPY,
                        BRING_THE_STARDUST,
                        MEET_ISAEL,
                        HUNT_FOR_THE_SPEAR,
                        BRING_THE_PIECES,
                        BRING_THE_SPEAR,
                        KILL_THE_UNICORN,
                        BRING_THE_TEARS,
                        BRING_THE_WATER)
                .open("30460-06.html");
        quest.talk(MASTER_CARDIEN).atStep(RETURN).run(this::reward);
    }

    private void registerAsterios(QuestRegistration quest) {
        quest.talk(HIERARCH_ASTERIOS).atStep(MEET_ASTERIOS).open("30154-01.html");
        quest.link(
                        HIERARCH_ASTERIOS,
                        "30154-02.html",
                        "30154-03.html",
                        "30154-04.html",
                        "30154-05.html",
                        "30154-06.html")
                .atStep(MEET_ASTERIOS)
                .open();
        quest.link(HIERARCH_ASTERIOS, "30154-07.html").atStep(MEET_ASTERIOS).run(this::promiseToFindTheWater);
        quest.talk(HIERARCH_ASTERIOS)
                .atStep(
                        MEET_THALIA,
                        MEET_PUSHKIN,
                        HUNT_FOR_THE_CUP,
                        BRING_THE_MATERIALS,
                        BRING_THE_CUP,
                        MEET_ARKENIA,
                        MEET_ADONIUS,
                        HUNT_FOR_THE_COPY,
                        FETCH_THE_COPY,
                        BRING_THE_COPY,
                        BRING_THE_STARDUST,
                        MEET_ISAEL,
                        HUNT_FOR_THE_SPEAR,
                        BRING_THE_PIECES,
                        BRING_THE_SPEAR,
                        KILL_THE_UNICORN,
                        BRING_THE_TEARS)
                .open("30154-08.html");
        quest.talk(HIERARCH_ASTERIOS).atStep(BRING_THE_WATER).run(this::bringTheWater);
        quest.talk(HIERARCH_ASTERIOS).atStep(RETURN).open("30154-10.html");
        quest.giveAgain(items, HIERARCH_ASTERIOS, HIERARCHS_LETTER, MEET_THALIA);
        quest.giveAgain(items, HIERARCH_ASTERIOS, CAMOMILE_CHARM, RETURN);
    }

    private void registerThalia(QuestRegistration quest) {
        quest.talk(THALIA).atStep(MEET_THALIA).open("30371-01.html");
        quest.link(THALIA, "30371-02.html").atStep(MEET_THALIA).open();
        quest.link(THALIA, "30371-03.html").atStep(MEET_THALIA).run(this::askForTheGrail);
        quest.talk(THALIA).atStep(MEET_PUSHKIN).open("30371-04.html");
        quest.talk(THALIA).atStep(HUNT_FOR_THE_CUP, BRING_THE_MATERIALS).open("30371-05.html");
        quest.talk(THALIA).atStep(BRING_THE_CUP).run(this::bringTheCup);
        quest.talk(THALIA).atStep(MEET_ARKENIA).open("30371-07.html");
        quest.talk(THALIA)
                .atStep(MEET_ADONIUS, HUNT_FOR_THE_COPY, FETCH_THE_COPY, BRING_THE_COPY)
                .open("30371-08.html");
        quest.talk(THALIA).atStep(BRING_THE_STARDUST).open("30371-09.html");
        quest.link(THALIA, "30371-11.html").atStep(BRING_THE_STARDUST).run(this::bringTheStardust);
        quest.talk(THALIA).atStep(MEET_ISAEL).open("30371-14.html");
        quest.talk(THALIA).atStep(HUNT_FOR_THE_SPEAR, BRING_THE_PIECES).open("30371-15.html");
        quest.talk(THALIA).atStep(BRING_THE_SPEAR).run(this::bringTheSpear);
        quest.talk(THALIA).atStep(KILL_THE_UNICORN).open("30371-17.html");
        quest.talk(THALIA).atStep(BRING_THE_TEARS).run(this::bringTheTears);
        quest.talk(THALIA).atStep(BRING_THE_WATER).open("30371-19.html");
        quest.giveAgain(items, THALIA, GRAIL_DIAGRAM, MEET_PUSHKIN);
        quest.giveAgain(items, THALIA, THALIAS_1ST_LETTER, MEET_ARKENIA);
        quest.giveAgain(items, THALIA, THALIAS_2ND_LETTER, MEET_ISAEL);
        quest.giveAgain(items, THALIA, GRAIL_OF_PURITY, KILL_THE_UNICORN);
        quest.giveAgain(items, THALIA, WATER_OF_LIFE, BRING_THE_WATER);
    }

    private void registerPushkin(QuestRegistration quest) {
        quest.talk(BLACKSMITH_PUSHKIN).atStep(MEET_PUSHKIN).open("30300-01.html");
        quest.link(BLACKSMITH_PUSHKIN, "30300-02.html", "30300-03.html", "30300-04.html", "30300-05.html")
                .atStep(MEET_PUSHKIN)
                .open();
        quest.link(BLACKSMITH_PUSHKIN, "30300-06.html").atStep(MEET_PUSHKIN).run(this::showTheDiagram);
        quest.talk(BLACKSMITH_PUSHKIN)
                .atStep(HUNT_FOR_THE_CUP, BRING_THE_MATERIALS)
                .run(talk -> talk.open(hasTheMaterials(talk.player()) ? "30300-08.html" : "30300-07.html"));
        quest.link(BLACKSMITH_PUSHKIN, "30300-07a.html", "30300-09.html")
                .atStep(HUNT_FOR_THE_CUP, BRING_THE_MATERIALS)
                .open();
        quest.link(BLACKSMITH_PUSHKIN, "30300-10.html")
                .atStep(HUNT_FOR_THE_CUP, BRING_THE_MATERIALS)
                .run(this::waitForTheCup);
        quest.talk(BLACKSMITH_PUSHKIN).atStep(BRING_THE_CUP).open("30300-11.html");
        quest.giveAgain(items, BLACKSMITH_PUSHKIN, PURE_MITHRIL_CUP, BRING_THE_CUP);
        quest.talk(BLACKSMITH_PUSHKIN)
                .atStep(
                        MEET_THALIA,
                        MEET_ARKENIA,
                        MEET_ADONIUS,
                        HUNT_FOR_THE_COPY,
                        FETCH_THE_COPY,
                        BRING_THE_COPY,
                        BRING_THE_STARDUST,
                        MEET_ISAEL,
                        HUNT_FOR_THE_SPEAR,
                        BRING_THE_PIECES,
                        BRING_THE_SPEAR,
                        KILL_THE_UNICORN,
                        BRING_THE_TEARS,
                        BRING_THE_WATER)
                .open("30300-12.html");
    }

    private void registerArkenia(QuestRegistration quest) {
        quest.talk(ARKENIA).atStep(MEET_ARKENIA).open("30419-01.html");
        quest.link(ARKENIA, "30419-02.html", "30419-03.html")
                .atStep(MEET_ARKENIA)
                .open();
        quest.link(ARKENIA, "30419-04.html").atStep(MEET_ARKENIA).run(this::makeAContract);
        quest.talk(ARKENIA)
                .atStep(MEET_ADONIUS, HUNT_FOR_THE_COPY, FETCH_THE_COPY)
                .open("30419-05.html");
        quest.talk(ARKENIA).atStep(BRING_THE_COPY).run(this::bringTheCopy);
        quest.talk(ARKENIA).atStep(BRING_THE_STARDUST).open("30419-07.html");
        quest.giveAgain(items, ARKENIA, ARKENIAS_INSTRUCTIONS, MEET_ADONIUS);
        quest.giveAgain(items, ARKENIA, STARDUST, BRING_THE_STARDUST);
        quest.talk(ARKENIA)
                .atStep(
                        MEET_THALIA,
                        MEET_PUSHKIN,
                        HUNT_FOR_THE_CUP,
                        BRING_THE_MATERIALS,
                        BRING_THE_CUP,
                        MEET_ISAEL,
                        HUNT_FOR_THE_SPEAR,
                        BRING_THE_PIECES,
                        BRING_THE_SPEAR,
                        KILL_THE_UNICORN,
                        BRING_THE_TEARS,
                        BRING_THE_WATER)
                .open("30419-08.html");
    }

    private void registerAdonius(QuestRegistration quest) {
        quest.talk(PRIEST_ADONIUS).atStep(MEET_ADONIUS).open("30375-01.html");
        quest.link(PRIEST_ADONIUS, "30375-02.html").atStep(MEET_ADONIUS).run(this::promiseToHelpWithTheCopies);
        quest.talk(PRIEST_ADONIUS).atStep(HUNT_FOR_THE_COPY, FETCH_THE_COPY).run(this::helpWithTheCopies);
        quest.talk(PRIEST_ADONIUS).atStep(BRING_THE_COPY).open("30375-05.html");
        quest.giveAgain(items, PRIEST_ADONIUS, ANDARIEL_SCRIPTURE_COPY, BRING_THE_COPY);
        quest.talk(PRIEST_ADONIUS)
                .atStep(
                        MEET_THALIA,
                        MEET_PUSHKIN,
                        HUNT_FOR_THE_CUP,
                        BRING_THE_MATERIALS,
                        BRING_THE_CUP,
                        MEET_ARKENIA,
                        BRING_THE_STARDUST,
                        MEET_ISAEL,
                        HUNT_FOR_THE_SPEAR,
                        BRING_THE_PIECES,
                        BRING_THE_SPEAR,
                        KILL_THE_UNICORN,
                        BRING_THE_TEARS,
                        BRING_THE_WATER)
                .open("30375-06.html");
    }

    private void registerIsael(QuestRegistration quest) {
        quest.talk(ISAEL_SILVERSHADOW).atStep(MEET_ISAEL).open("30655-01.html");
        quest.link(ISAEL_SILVERSHADOW, "30655-02.html").atStep(MEET_ISAEL).run(this::promiseToFindTheSpear);
        quest.talk(ISAEL_SILVERSHADOW)
                .atStep(HUNT_FOR_THE_SPEAR, BRING_THE_PIECES)
                .run(this::bringThePieces);
        quest.talk(ISAEL_SILVERSHADOW).atStep(BRING_THE_SPEAR).run(talk -> askForTheSpear(talk, "30655-05.html"));
        quest.giveAgain(items, ISAEL_SILVERSHADOW, ISAELS_LETTER, BRING_THE_SPEAR);
        quest.talk(ISAEL_SILVERSHADOW).atStep(KILL_THE_UNICORN).run(talk -> askForTheSpear(talk, "30655-06.html"));
        quest.talk(ISAEL_SILVERSHADOW).atStep(BRING_THE_TEARS, BRING_THE_WATER).open("30655-06.html");
    }

    /** Trophies the player has destroyed can be hunted for again, so each hunt goes on until they are handed over. */
    private void registerTheHunt(QuestRegistration quest) {
        quest.kill(ANT_RECRUIT, ANT_PATROL, ANT_GUARD, ANT_SOLDIER, ANT_WARRIOR_CAPTAIN)
                .atStep(HUNT_FOR_THE_CUP, BRING_THE_MATERIALS)
                .byKiller()
                .run(kill -> collectAMaterial(kill, ANT_SOLDIER_ACID, 2, ACIDS));
        quest.kill(WYRM)
                .atStep(HUNT_FOR_THE_CUP, BRING_THE_MATERIALS)
                .byKiller()
                .run(kill -> collectAMaterial(kill, WYRMS_TALON, 4, TALONS));
        quest.kill(GUARDIAN_BASILISK)
                .atStep(HUNT_FOR_THE_CUP, BRING_THE_MATERIALS)
                .byKiller()
                .run(kill -> collectAMaterial(kill, PURE_MITHRIL_ORE, 2, ORES));

        quest.kill(HARPY)
                .atStep(HUNT_FOR_THE_COPY, FETCH_THE_COPY)
                .byKiller()
                .run(kill -> collectForTheCopies(kill, HARPYS_DOWN, 4, DOWNS));
        quest.kill(MARSH_SPIDER)
                .atStep(HUNT_FOR_THE_COPY, FETCH_THE_COPY)
                .byKiller()
                .run(kill -> collectForTheCopies(kill, SPIDER_ICHOR, 4, ICHORS));

        quest.kill(LETO_LIZARDMAN_SHAMAN, LETO_LIZARDMAN_OVERLORD)
                .atStep(HUNT_FOR_THE_SPEAR, BRING_THE_PIECES)
                .byKiller()
                .run(this::findAPiece);
        quest.kill(UNICORN_OF_EVA).atStep(KILL_THE_UNICORN).byKiller().run(this::collectTheTears);
        quest.kill(UNICORN_OF_EVA).atStep(BRING_THE_TEARS).byKiller().run(this::replaceTheTears);
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        items.give(player, CARDIENS_LETTER, 1);
        quests.playMilestone(player);
        if (SecondClassDiamonds.areDueTo(player)) {
            SecondClassDiamonds.given(player);
            items.give(player, DIMENSIONAL_DIAMOND, 102);
            click.open("30460-04a.htm");
        } else {
            click.open("30460-04.htm");
        }
    }

    private void promiseToFindTheWater(QuestClick click) {
        if (items.take(click.player(), CARDIENS_LETTER, 1)) {
            items.give(click.player(), HIERARCHS_LETTER, 1);
            items.give(click.player(), MOONFLOWER_CHARM, 1);
            click.progress().advanceTo(MEET_THALIA);
            click.open("30154-07.html");
        }
    }

    private void askForTheGrail(QuestClick click) {
        if (items.take(click.player(), HIERARCHS_LETTER, 1)) {
            items.give(click.player(), GRAIL_DIAGRAM, 1);
            click.progress().advanceTo(MEET_PUSHKIN);
            click.open("30371-03.html");
        }
    }

    private void showTheDiagram(QuestClick click) {
        if (items.take(click.player(), GRAIL_DIAGRAM, 1)) {
            items.give(click.player(), PUSHKINS_LIST, 1);
            click.progress().advanceTo(HUNT_FOR_THE_CUP);
            click.open("30300-06.html");
        }
    }

    private void collectAMaterial(QuestKill kill, int material, int count, int limit) {
        if (items.collect(kill.player(), kill.npc(), material, count, limit) && hasTheMaterials(kill.player())) {
            kill.progress().advanceQuietlyTo(BRING_THE_MATERIALS);
        }
    }

    private void waitForTheCup(QuestClick click) {
        final Player player = click.player();
        if (hasTheMaterials(player)) {
            items.takeAll(player, PUSHKINS_LIST, PURE_MITHRIL_ORE, ANT_SOLDIER_ACID, WYRMS_TALON);
            items.give(player, PURE_MITHRIL_CUP, 1);
            click.progress().advanceTo(BRING_THE_CUP);
            click.open("30300-10.html");
        }
    }

    private void bringTheCup(QuestTalk talk) {
        if (!items.take(talk.player(), PURE_MITHRIL_CUP, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), THALIAS_1ST_LETTER, 1);
        talk.progress().advanceTo(MEET_ARKENIA);
        talk.open("30371-06.html");
    }

    private void makeAContract(QuestClick click) {
        if (items.take(click.player(), THALIAS_1ST_LETTER, 1)) {
            items.give(click.player(), ARKENIAS_CONTRACT, 1);
            items.give(click.player(), ARKENIAS_INSTRUCTIONS, 1);
            click.progress().advanceTo(MEET_ADONIUS);
            click.open("30419-04.html");
        }
    }

    private void promiseToHelpWithTheCopies(QuestClick click) {
        if (items.take(click.player(), ARKENIAS_INSTRUCTIONS, 1)) {
            items.give(click.player(), ADONIUS_LIST, 1);
            click.progress().advanceTo(HUNT_FOR_THE_COPY);
            click.open("30375-02.html");
        }
    }

    private void collectForTheCopies(QuestKill kill, int trophy, int count, int limit) {
        if (items.collect(kill.player(), kill.npc(), trophy, count, limit) && hasAllForTheCopies(kill.player())) {
            kill.progress().advanceQuietlyTo(FETCH_THE_COPY);
        }
    }

    private void helpWithTheCopies(QuestTalk talk) {
        final Player player = talk.player();
        if (!hasAllForTheCopies(player)) {
            talk.open("30375-03.html");
            return;
        }

        items.takeAll(player, ADONIUS_LIST, SPIDER_ICHOR, HARPYS_DOWN);
        items.give(player, ANDARIEL_SCRIPTURE_COPY, 1);
        talk.progress().advanceTo(BRING_THE_COPY);
        talk.open("30375-04.html");
    }

    private void bringTheCopy(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, ANDARIEL_SCRIPTURE_COPY, 1)) {
            talk.openNothingHere();
            return;
        }

        items.takeAll(player, ARKENIAS_CONTRACT);
        items.give(player, STARDUST, 1);
        talk.progress().advanceTo(BRING_THE_STARDUST);
        talk.open("30419-06.html");
    }

    private void bringTheStardust(QuestClick click) {
        if (items.take(click.player(), STARDUST, 1)) {
            items.give(click.player(), THALIAS_2ND_LETTER, 1);
            click.progress().advanceTo(MEET_ISAEL);
            click.open("30371-11.html");
        }
    }

    private void promiseToFindTheSpear(QuestClick click) {
        if (items.take(click.player(), THALIAS_2ND_LETTER, 1)) {
            items.give(click.player(), ISAELS_INSTRUCTIONS, 1);
            click.progress().advanceTo(HUNT_FOR_THE_SPEAR);
            click.open("30655-02.html");
        }
    }

    private void findAPiece(QuestKill kill) {
        final Player player = kill.player();
        Arrays.stream(PIECES_OF_THE_SPEAR)
                .filter(piece -> !items.has(player, piece))
                .findFirst()
                .ifPresent(piece -> {
                    items.give(player, piece, 1);
                    quests.playMilestone(player);
                    if (items.hasAll(player, PIECES_OF_THE_SPEAR)) {
                        kill.progress().advanceQuietlyTo(BRING_THE_PIECES);
                    }
                });
    }

    private void bringThePieces(QuestTalk talk) {
        final Player player = talk.player();
        if (!takeOneOfEach(player, PIECES_OF_THE_SPEAR)) {
            talk.open("30655-03.html");
            return;
        }

        items.takeAll(player, ISAELS_INSTRUCTIONS);
        items.give(player, TALINS_SPEAR, 1);
        items.give(player, ISAELS_LETTER, 1);
        talk.progress().advanceTo(BRING_THE_SPEAR);
        talk.open("30655-04.html");
    }

    /** The spear can go to another character of the player, so it is not given again but put together anew. */
    private void askForTheSpear(QuestTalk talk, String page) {
        final Player player = talk.player();
        if (items.owns(player, TALINS_SPEAR)) {
            talk.open(page);
            return;
        }

        items.takeAll(player, ISAELS_LETTER, GRAIL_OF_PURITY);
        items.give(player, ISAELS_INSTRUCTIONS, 1);
        talk.progress().advanceTo(HUNT_FOR_THE_SPEAR);
        talk.open("30655-03.html");
    }

    private void bringTheSpear(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, TALINS_SPEAR) || !items.take(player, ISAELS_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(player, GRAIL_OF_PURITY, 1);
        talk.progress().advanceTo(KILL_THE_UNICORN);
        talk.open("30371-16.html");
    }

    private void collectTheTears(QuestKill kill) {
        if ((kill.npc().getKillingBlowWeapon() == TALINS_SPEAR)
                && takeOneOfEach(kill.player(), TALINS_SPEAR, GRAIL_OF_PURITY)) {
            items.give(kill.player(), TEARS_OF_UNICORN, 1);
            kill.progress().advanceTo(BRING_THE_TEARS);
        }
    }

    /** The spear and the grail are gone with the first tears. */
    private void replaceTheTears(QuestKill kill) {
        if (!items.has(kill.player(), TEARS_OF_UNICORN)) {
            items.give(kill.player(), TEARS_OF_UNICORN, 1);
            quests.playMilestone(kill.player());
        }
    }

    private void bringTheTears(QuestTalk talk) {
        if (!items.take(talk.player(), TEARS_OF_UNICORN, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), WATER_OF_LIFE, 1);
        talk.progress().advanceTo(BRING_THE_WATER);
        talk.open("30371-18.html");
    }

    private void bringTheWater(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, WATER_OF_LIFE, 1)) {
            talk.open("30154-08.html");
            return;
        }

        items.takeAll(player, MOONFLOWER_CHARM);
        items.give(player, CAMOMILE_CHARM, 1);
        talk.progress().advanceTo(RETURN);
        talk.open("30154-09.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, CAMOMILE_CHARM)) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(player, 342_288);
        items.give(player, MARK_OF_LIFE, 1);
        quests.rewardExperience(player, 1_886_832, 125_918);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30460-07.html");
    }

    private boolean hasTheMaterials(Player player) {
        return (items.count(player, PURE_MITHRIL_ORE) >= ORES)
                && (items.count(player, ANT_SOLDIER_ACID) >= ACIDS)
                && (items.count(player, WYRMS_TALON) >= TALONS);
    }

    private boolean hasAllForTheCopies(Player player) {
        return (items.count(player, SPIDER_ICHOR) >= ICHORS) && (items.count(player, HARPYS_DOWN) >= DOWNS);
    }

    /** @return {@code false} when one is missing; nothing is taken then */
    private boolean takeOneOfEach(Player player, int... itemIds) {
        final List<ItemHolder> price =
                Arrays.stream(itemIds).mapToObj(itemId -> Items.item(itemId, 1)).toList();
        return items.take(player, price);
    }
}
