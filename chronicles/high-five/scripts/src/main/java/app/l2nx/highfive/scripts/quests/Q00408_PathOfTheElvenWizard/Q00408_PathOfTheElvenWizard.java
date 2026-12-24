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
package app.l2nx.highfive.scripts.quests.Q00408_PathOfTheElvenWizard;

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
import java.util.Arrays;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Elven Wizard (408)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00408_PathOfTheElvenWizard implements Script {
    // NPCs
    private static final int ROSSELA = 30414;
    private static final int GREENIS = 30157;
    private static final int THALIA = 30371;
    private static final int NORTHWIND = 30423;

    // Items
    private static final int ROSELLAS_LETTER = 1218;
    private static final int RED_DOWN = 1219;
    private static final int MAGICAL_POWERS_RUBY = 1220;
    private static final int PURE_AQUAMARINE = 1221;
    private static final int APPETIZING_APPLE = 1222;
    private static final int GOLD_LEAVES = 1223;
    private static final int IMMORTAL_LOVE = 1224;
    private static final int AMETHYST = 1225;
    private static final int NOBILITY_AMETHYST = 1226;
    private static final int FERTILITY_PERIDOT = 1229;
    private static final int GREENISS_CHARM = 1272;
    private static final int SAP_OF_THE_MOTHER_TREE = 1273;
    private static final int LUCKY_POTPOURRI = 1274;

    // Reward
    private static final int ETERNITY_DIAMOND = 1230;

    // Monsters
    private static final int DRYAD_ELDER = 20019;
    private static final int SUKAR_WERERAT_LEADER = 20047;
    private static final int PINCER_SPIDER = 20466;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int DOWNS = 5;
    private static final int LEAVES = 5;
    private static final int AMETHYSTS = 2;

    /** The quest has one step: what the player holds tells how far they are. */
    private static final int ERRANDS = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 408)
                .items(
                        ROSELLAS_LETTER,
                        RED_DOWN,
                        MAGICAL_POWERS_RUBY,
                        PURE_AQUAMARINE,
                        APPETIZING_APPLE,
                        GOLD_LEAVES,
                        IMMORTAL_LOVE,
                        AMETHYST,
                        NOBILITY_AMETHYST,
                        FERTILITY_PERIDOT,
                        GREENISS_CHARM,
                        SAP_OF_THE_MOTHER_TREE,
                        LUCKY_POTPOURRI);

        quest.start(ROSSELA)
                .offer("30414-01.htm")
                .requires(click -> click.player().getPlayerClass() != PlayerClass.ELVEN_WIZARD, "30414-02a.htm")
                .requires(click -> click.player().getPlayerClass() == PlayerClass.ELVEN_MAGE, "30414-03.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30414-04.htm")
                .requires(click -> !items.has(click.player(), ETERNITY_DIAMOND), "30414-05.htm")
                .pages("30414-02.htm")
                .accept("ACCEPT", this::begin);
        quest.talkAfterwards(ROSSELA, player -> items.has(player, ETERNITY_DIAMOND))
                .open("30414-05.htm");
        quest.talk(ROSSELA).atStep(ERRANDS).run(this::talkToRossela);
        quest.talk(GREENIS).atStep(ERRANDS).run(this::talkToGreenis);
        quest.talk(THALIA).atStep(ERRANDS).run(this::talkToThalia);
        quest.talk(NORTHWIND).atStep(ERRANDS).run(this::talkToNorthwind);

        quest.link(ROSSELA, "30414-10.html")
                .atStep(ERRANDS)
                .run(click ->
                        askForAGem(click, MAGICAL_POWERS_RUBY, ROSELLAS_LETTER, "30414-10.html", "30414-07.html"));
        quest.link(ROSSELA, "30414-12.html")
                .atStep(ERRANDS)
                .run(click -> askForAGem(click, PURE_AQUAMARINE, APPETIZING_APPLE, "30414-12.html", "30414-13.html"));
        quest.link(ROSSELA, "30414-16.html")
                .atStep(ERRANDS)
                .run(click -> askForAGem(click, NOBILITY_AMETHYST, IMMORTAL_LOVE, "30414-16.html", "30414-17.html"));
        quest.link(GREENIS, "30157-02.html")
                .atStep(ERRANDS)
                .run(click -> swapAndOpen(click, ROSELLAS_LETTER, GREENISS_CHARM, "30157-02.html"));
        quest.link(THALIA, "30371-02.html")
                .atStep(ERRANDS)
                .run(click -> swapAndOpen(click, APPETIZING_APPLE, SAP_OF_THE_MOTHER_TREE, "30371-02.html"));

        quest.kill(DRYAD_ELDER)
                .atStep(ERRANDS)
                .byKiller()
                .run(kill -> collect(kill, SAP_OF_THE_MOTHER_TREE, GOLD_LEAVES, LEAVES, 0.4));
        quest.kill(SUKAR_WERERAT_LEADER)
                .atStep(ERRANDS)
                .byKiller()
                .run(kill -> collect(kill, LUCKY_POTPOURRI, AMETHYST, AMETHYSTS, 0.4));
        quest.kill(PINCER_SPIDER)
                .atStep(ERRANDS)
                .byKiller()
                .run(kill -> collect(kill, GREENISS_CHARM, RED_DOWN, DOWNS, 0.7));
    }

    private void begin(QuestClick click) {
        giveIfMissing(click.player(), FERTILITY_PERIDOT);
        click.open("30414-06.htm");
    }

    /** Rossela sends the player for a gem they do not have yet, with a thing to carry to its keeper. */
    private void askForAGem(QuestClick click, int gem, int errand, String hasItPage, String sentPage) {
        final Player player = click.player();
        if (items.has(player, gem)) {
            click.open(hasItPage);
        } else if (items.has(player, FERTILITY_PERIDOT)) {
            giveIfMissing(player, errand);
            click.open(sentPage);
        }
    }

    private void swapAndOpen(QuestClick click, int brought, int received, String page) {
        final Player player = click.player();
        if (items.take(player, brought, 1)) {
            giveIfMissing(player, received);
        }

        click.open(page);
    }

    private void talkToRossela(QuestTalk talk) {
        final Player player = talk.player();
        final boolean onAnErrand = hasAny(
                player,
                ROSELLAS_LETTER,
                APPETIZING_APPLE,
                IMMORTAL_LOVE,
                GREENISS_CHARM,
                SAP_OF_THE_MOTHER_TREE,
                LUCKY_POTPOURRI);
        if (!onAnErrand
                && items.has(player, FERTILITY_PERIDOT)
                && !items.hasAll(player, MAGICAL_POWERS_RUBY, NOBILITY_AMETHYST, PURE_AQUAMARINE)) {
            talk.open("30414-11.html");
        } else if (items.has(player, ROSELLAS_LETTER)) {
            talk.open("30414-08.html");
        } else if (items.has(player, GREENISS_CHARM)) {
            talk.open(items.count(player, RED_DOWN) < DOWNS ? "30414-09.html" : "30414-21.html");
        } else if (items.has(player, APPETIZING_APPLE)) {
            talk.open("30414-14.html");
        } else if (items.has(player, SAP_OF_THE_MOTHER_TREE)) {
            talk.open(items.count(player, GOLD_LEAVES) < LEAVES ? "30414-15.html" : "30414-22.html");
        } else if (items.has(player, IMMORTAL_LOVE)) {
            talk.open("30414-18.html");
        } else if (items.has(player, LUCKY_POTPOURRI)) {
            talk.open(items.count(player, AMETHYST) < AMETHYSTS ? "30414-19.html" : "30414-23.html");
        } else if (items.hasAll(player, FERTILITY_PERIDOT, MAGICAL_POWERS_RUBY, NOBILITY_AMETHYST, PURE_AQUAMARINE)) {
            reward(talk);
        } else {
            talk.openNothingHere();
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 163800);
        giveIfMissing(player, ETERNITY_DIAMOND);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320534, 22532);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456128, 29230);
        } else {
            quests.rewardExperience(player, 591724, 35928);
        }
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30414-20.html");
    }

    private void talkToGreenis(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, ROSELLAS_LETTER)) {
            talk.open("30157-01.html");
        } else if (!items.has(player, GREENISS_CHARM)) {
            talk.openNothingHere();
        } else if (items.count(player, RED_DOWN) < DOWNS) {
            talk.open("30157-03.html");
        } else {
            items.takeAll(player, RED_DOWN);
            giveIfMissing(player, MAGICAL_POWERS_RUBY);
            items.take(player, GREENISS_CHARM, 1);
            talk.open("30157-04.html");
        }
    }

    private void talkToThalia(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, APPETIZING_APPLE)) {
            talk.open("30371-01.html");
        } else if (!items.has(player, SAP_OF_THE_MOTHER_TREE)) {
            talk.openNothingHere();
        } else if (items.count(player, GOLD_LEAVES) < LEAVES) {
            talk.open("30371-03.html");
        } else {
            giveIfMissing(player, PURE_AQUAMARINE);
            items.takeAll(player, GOLD_LEAVES);
            items.take(player, SAP_OF_THE_MOTHER_TREE, 1);
            talk.open("30371-04.html");
        }
    }

    private void talkToNorthwind(QuestTalk talk) {
        final Player player = talk.player();
        if (items.take(player, IMMORTAL_LOVE, 1)) {
            giveIfMissing(player, LUCKY_POTPOURRI);
            talk.open("30423-01.html");
        } else if (!items.has(player, LUCKY_POTPOURRI)) {
            talk.openNothingHere();
        } else if (items.count(player, AMETHYST) < AMETHYSTS) {
            talk.open("30423-02.html");
        } else {
            items.takeAll(player, AMETHYST);
            giveIfMissing(player, NOBILITY_AMETHYST);
            items.take(player, LUCKY_POTPOURRI, 1);
            talk.open("30423-03.html");
        }
    }

    /** @param errand the item that shows the player was sent for these trophies */
    private void collect(QuestKill kill, int errand, int trophy, int limit, double chance) {
        if (items.has(kill.player(), errand)) {
            items.collect(kill.player(), kill.npc(), trophy, 1, limit, chance);
        }
    }

    private void giveIfMissing(Player player, int item) {
        if (!items.has(player, item)) {
            items.give(player, item, 1);
        }
    }

    private boolean hasAny(Player player, int... itemIds) {
        return Arrays.stream(itemIds).anyMatch(itemId -> items.has(player, itemId));
    }
}
