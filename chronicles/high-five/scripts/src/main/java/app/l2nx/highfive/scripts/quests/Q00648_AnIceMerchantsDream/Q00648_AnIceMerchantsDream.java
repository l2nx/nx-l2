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
package app.l2nx.highfive.scripts.quests.Q00648_AnIceMerchantsDream;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00115_TheOtherSideOfTruth.Q00115_TheOtherSideOfTruth;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * An Ice Merchant's Dream (648)
 * @author netvirus, Adry_85
 */
@RequiredArgsConstructor
public final class Q00648_AnIceMerchantsDream implements Script {
    // NPCs
    private static final int RAFFORTY = 32020;
    private static final int ICE_SHELF = 32023;

    // Items
    private static final int SILVER_HEMOCYTE = 8057;
    private static final int SILVER_ICE_CRYSTAL = 8077;
    private static final int BLACK_ICE_CRYSTAL = 8078;

    // Misc
    private static final int MIN_LEVEL = 53;
    private static final int NO_LIMIT = 0;
    private static final int PRICE_OF_SILVER = 300;
    private static final int PRICE_OF_BLACK = 1200;
    private static final int ONE_WORK_SUCCEEDS_IN = 4;

    /** By the monster. */
    private static final Map<Integer, Double> CHANCES_OF_A_CRYSTAL = Map.ofEntries(
            Map.entry(22080, 0.285), // Massive Maze Bandersnatch
            Map.entry(22081, 0.443), // Lost Watcher
            Map.entry(22082, 0.51), // Elder Lost Watcher
            Map.entry(22083, 0.477), // Baby Panthera
            Map.entry(22084, 0.477), // Panthera
            Map.entry(22085, 0.42), // Lost Gargoyle
            Map.entry(22086, 0.49), // Lost Gargoyle Youngling
            Map.entry(22087, 0.787), // Pronghorn Spirit
            Map.entry(22088, 0.48), // Pronghorn
            Map.entry(22089, 0.55), // Ice Tarantula
            Map.entry(22090, 0.57), // Frost Tarantula
            Map.entry(22091, 0.623), // Lost Iron Golem
            Map.entry(22092, 0.623), // Frost Iron Golem
            Map.entry(22093, 0.91), // Lost Buffalo
            Map.entry(22094, 0.553), // Frost Buffalo
            Map.entry(22095, 0.593), // Ursus Cub
            Map.entry(22096, 0.593), // Ursus
            Map.entry(22097, 0.693), // Lost Yeti
            Map.entry(22098, 0.717)); // Frost Yeti

    /** By the monster; the others have none. */
    private static final Map<Integer, Double> CHANCES_OF_HEMOCYTES = Map.ofEntries(
            Map.entry(22080, 0.048), // Massive Maze Bandersnatch
            Map.entry(22083, 0.049), // Baby Panthera
            Map.entry(22084, 0.049), // Panthera
            Map.entry(22085, 0.043), // Lost Gargoyle
            Map.entry(22086, 0.05), // Lost Gargoyle Youngling
            Map.entry(22087, 0.081), // Pronghorn Spirit
            Map.entry(22088, 0.049), // Pronghorn
            Map.entry(22089, 0.056), // Ice Tarantula
            Map.entry(22090, 0.058), // Frost Tarantula
            Map.entry(22093, 0.093), // Lost Buffalo
            Map.entry(22094, 0.057), // Frost Buffalo
            Map.entry(22095, 0.061), // Ursus Cub
            Map.entry(22096, 0.061), // Ursus
            Map.entry(22097, 0.071), // Lost Yeti
            Map.entry(22098, 0.074)); // Frost Yeti

    private static final int COLLECT_CRYSTALS = 1;
    private static final int SAVE_HEMOCYTES = 2;

    /** 1 while a crystal lies on the shelf half finished. */
    private static final QuestCounter IN_WORK = QuestCounter.named("crystalInWork");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 648).items(SILVER_HEMOCYTE, SILVER_ICE_CRYSTAL, BLACK_ICE_CRYSTAL);

        registerRafforty(quest);
        registerShelf(quest);

        final int[] monsters = CHANCES_OF_A_CRYSTAL.keySet().stream()
                .mapToInt(Integer::intValue)
                .toArray();
        quest.kill(monsters)
                .atStep(COLLECT_CRYSTALS, SAVE_HEMOCYTES)
                .byRandomMember()
                .run(this::collect);
    }

    private void registerRafforty(QuestRegistration quest) {
        quest.start(RAFFORTY)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32020-01.htm")
                .offer(player -> knowsTheTruth(player) ? "32020-02.htm" : "32020-03.htm")
                .accept("ACCEPT", this::begin);
        quest.talk(RAFFORTY).atStep(COLLECT_CRYSTALS, SAVE_HEMOCYTES).run(this::greet);
        quest.link(RAFFORTY, "32020-06.html", "32020-07.html", "32020-08.html", "32020-09.html")
                .atStep(COLLECT_CRYSTALS, SAVE_HEMOCYTES)
                .open();
        quest.link(RAFFORTY, "ASK")
                .atStep(COLLECT_CRYSTALS, SAVE_HEMOCYTES)
                .run(click -> click.open(isSearchingForTheTruth(click.player()) ? "32020-14.html" : "32020-15.html"));
        quest.link(RAFFORTY, "LATER")
                .atStep(COLLECT_CRYSTALS, SAVE_HEMOCYTES)
                .run(click -> click.open(isSearchingForTheTruth(click.player()) ? "32020-19.html" : "32020-20.html"));
        quest.link(RAFFORTY, "REWARD").atStep(COLLECT_CRYSTALS, SAVE_HEMOCYTES).run(this::buyTheCrystals);
        quest.link(RAFFORTY, "QUIT").atStep(COLLECT_CRYSTALS, SAVE_HEMOCYTES).run(click -> {
            if (isSearchingForTheTruth(click.player())) {
                click.progress().finishRepeatable();
                click.open("32020-21.html");
            } else {
                click.open("32020-22.html");
            }
        });
        quest.link(RAFFORTY, "32020-23.html")
                .atStep(COLLECT_CRYSTALS, SAVE_HEMOCYTES)
                .run(click -> {
                    click.progress().finishRepeatable();
                    click.open("32020-23.html");
                });
    }

    private void registerShelf(QuestRegistration quest) {
        quest.start(ICE_SHELF).closed("32023-01.html");
        quest.talk(ICE_SHELF).atStep(COLLECT_CRYSTALS, SAVE_HEMOCYTES).run(talk -> {
            if (talk.progress().get(IN_WORK) == 1) {
                talk.open("32023-09.html");
            } else {
                talk.open(items.has(talk.player(), SILVER_ICE_CRYSTAL) ? "32023-03.html" : "32023-02.html");
            }
        });
        quest.link(ICE_SHELF, "32023-04.html")
                .atStep(COLLECT_CRYSTALS, SAVE_HEMOCYTES)
                .run(click -> {
                    if (items.has(click.player(), SILVER_ICE_CRYSTAL)) {
                        click.open("32023-04.html");
                    } else {
                        click.openNothingHere();
                    }
                });
        quest.link(ICE_SHELF, "32023-05.html")
                .atStep(COLLECT_CRYSTALS, SAVE_HEMOCYTES)
                .run(click -> trim(click, "32023-05.html"));
        quest.link(ICE_SHELF, "32023-06.html")
                .atStep(COLLECT_CRYSTALS, SAVE_HEMOCYTES)
                .run(click -> trim(click, "32023-06.html"));
        // Whichever tools the player takes, one work in four succeeds.
        quest.link(ICE_SHELF, "REPLY4", "REPLY5")
                .atStep(COLLECT_CRYSTALS, SAVE_HEMOCYTES)
                .run(this::finishTheWork);
    }

    private void begin(QuestClick click) {
        if (knowsTheTruth(click.player())) {
            click.progress().advanceQuietlyTo(SAVE_HEMOCYTES);
            click.open("32020-05.htm");
        } else {
            click.open("32020-04.htm");
        }
    }

    private void greet(QuestTalk talk) {
        final Player player = talk.player();
        final boolean hasCrystals = items.has(player, SILVER_ICE_CRYSTAL) || items.has(player, BLACK_ICE_CRYSTAL);
        if (!knowsTheTruth(player)) {
            talk.open(hasCrystals ? "32020-12.html" : "32020-10.html");
            return;
        }

        if (talk.progress().isAtStep(COLLECT_CRYSTALS)) {
            talk.progress().advanceTo(SAVE_HEMOCYTES);
        }
        talk.open(hasCrystals ? "32020-13.html" : "32020-11.html");
    }

    private void buyTheCrystals(QuestClick click) {
        final Player player = click.player();
        final long price = (items.count(player, SILVER_ICE_CRYSTAL) * PRICE_OF_SILVER)
                + (items.count(player, BLACK_ICE_CRYSTAL) * PRICE_OF_BLACK);
        if (price == 0) {
            click.open("32020-18.html");
            return;
        }

        items.rewardAdena(player, price);
        items.takeAll(player, SILVER_ICE_CRYSTAL, BLACK_ICE_CRYSTAL);
        click.open(isSearchingForTheTruth(player) ? "32020-16.html" : "32020-17.html");
    }

    /** The page may be clicked twice: one crystal for one work. */
    private void trim(QuestClick click, String page) {
        if (click.progress().get(IN_WORK) == 0) {
            if (!items.take(click.player(), SILVER_ICE_CRYSTAL, 1)) {
                click.openNothingHere();
                return;
            }
            click.progress().set(IN_WORK, 1);
            click.player().tell(QuestSound.ITEMSOUND_BROKEN_KEY.getEvent());
        }
        click.open(page);
    }

    private void finishTheWork(QuestClick click) {
        if (click.progress().get(IN_WORK) == 0) {
            click.openNothingHere();
            return;
        }

        click.progress().set(IN_WORK, 0);
        if (ClockBridge.random().nextInt(ONE_WORK_SUCCEEDS_IN) == 0) {
            items.give(click.player(), BLACK_ICE_CRYSTAL, 1);
            click.player().tell(QuestSound.ITEMSOUND_ENCHANT_SUCCESS.getEvent());
            click.open("32023-07.html");
        } else {
            click.player().tell(QuestSound.ITEMSOUND_ENCHANT_FAILED.getEvent());
            click.open("32023-08.html");
        }
    }

    private void collect(QuestKill kill) {
        final Player player = kill.player();
        final Npc monster = kill.npc();
        items.collect(player, monster, SILVER_ICE_CRYSTAL, 1, NO_LIMIT, CHANCES_OF_A_CRYSTAL.get(monster.getId()));
        final Double hemocytes = CHANCES_OF_HEMOCYTES.get(monster.getId());
        if ((hemocytes != null) && kill.progress().isAtStep(SAVE_HEMOCYTES) && knowsTheTruth(player)) {
            items.collect(player, monster, SILVER_HEMOCYTE, 1, NO_LIMIT, hemocytes);
        }
    }

    private boolean knowsTheTruth(Player player) {
        return quests.of(player, Q00115_TheOtherSideOfTruth.class).isCompleted();
    }

    /** In the middle of that quest; who has never begun it hears the same as who has finished it. */
    private boolean isSearchingForTheTruth(Player player) {
        return quests.of(player, Q00115_TheOtherSideOfTruth.class).isStarted();
    }
}
