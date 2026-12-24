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
package app.l2nx.highfive.scripts.quests.Q00660_AidingTheFloranVillage;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Aiding the Floran Village (660)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00660_AidingTheFloranVillage implements Script {
    // NPC
    private static final int ALEX = 30291;
    private static final int MARIA = 30608;

    // Items
    private static final int SCROLL_ENCHANT_WEAPON_D_GRADE = 955;
    private static final int SCROLL_ENCHANT_ARMOR_D_GRADE = 956;
    private static final int WATCHING_EYES = 8074;
    private static final int ROUGHLY_HEWN_ROCK_GOLEM_SHARD = 8075;
    private static final int DELU_LIZARDMANS_SCALE = 8076;
    private static final int[] PROOFS = {WATCHING_EYES, ROUGHLY_HEWN_ROCK_GOLEM_SHARD, DELU_LIZARDMANS_SCALE};

    // Monsters
    private static final int DELU_LIZARDMAN_COMMANDER = 21107;
    private static final Map<Integer, Drop> DROPS = Map.of(
            21102, new Drop(WATCHING_EYES, 0.5), // Watchman of the Plains
            21106, new Drop(WATCHING_EYES, 0.63), // Cursed Seer
            21103, new Drop(ROUGHLY_HEWN_ROCK_GOLEM_SHARD, 0.52), // Roughly Hewn Rock Golem
            20781, new Drop(DELU_LIZARDMANS_SCALE, 0.65), // Delu Lizardman Shaman
            21104, new Drop(DELU_LIZARDMANS_SCALE, 0.65), // Delu Lizardman Supplier
            21105, new Drop(DELU_LIZARDMANS_SCALE, 0.75)); // Delu Lizardman Special Agent

    // Misc
    private static final int MIN_LEVEL = 30;
    private static final int NO_LIMIT = 0;
    private static final int LOTS_OF_THE_KILLER = 2;
    private static final int ADENA_FOR_A_PROOF = 100;
    private static final int PERCENT_OF_TWO_SCALES = 33;

    private static final int MEET_ALEX = 1;
    private static final int HUNT = 2;

    private static final Donation FOR_TIMOTHY = Donation.builder()
            .proofs(100)
            .chance(48.0 / 99)
            .gifts(List.of(new Gift(SCROLL_ENCHANT_ARMOR_D_GRADE, 13000L)))
            .consolation(1000)
            .tooFewPage("30291-11.html")
            .giftPage("30291-12.html")
            .consolationPage("30291-13.html")
            .build();
    private static final Donation FOR_MARIA = Donation.builder()
            .proofs(200)
            .chance(0.5)
            .gifts(List.of(
                    new Gift(SCROLL_ENCHANT_ARMOR_D_GRADE, 20000L), new Gift(SCROLL_ENCHANT_WEAPON_D_GRADE, null)))
            .consolation(2000)
            .tooFewPage("30291-15.html")
            .giftPage("30291-16.html")
            .consolationPage("30291-17.html")
            .build();
    private static final Donation FOR_THE_CHIEF = Donation.builder()
            .proofs(500)
            .chance(0.5)
            .gifts(List.of(new Gift(SCROLL_ENCHANT_WEAPON_D_GRADE, 45000L)))
            .consolation(5000)
            .tooFewPage("30291-19.html")
            .giftPage("30291-20.html")
            .consolationPage("30291-21.html")
            .build();

    @Builder(toBuilder = true)
    private record Drop(int item, double chance) {}

    /** @param adena on top of the scroll, {@code null} for none */
    @Builder(toBuilder = true)
    private record Gift(int scroll, Long adena) {}

    /**
     * What the player may give proofs for.
     *
     * @param chance of one of the gifts, as a part of 1
     * @param gifts one of them, each as likely
     * @param consolation adena for who gets no gift
     */
    @Builder(toBuilder = true)
    private record Donation(
            int proofs,
            double chance,
            List<Gift> gifts,
            long consolation,
            String tooFewPage,
            String giftPage,
            String consolationPage) {}

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 660).items(PROOFS);

        quest.start(MARIA)
                .offer(player -> isExperienced(player) ? "30608-01.htm" : "30608-04.html")
                .pages("30608-02.htm", "30608-03.html")
                .requires(click -> isExperienced(click.player()), "30608-06a.htm")
                .accept("30608-06.htm");
        quest.start(ALEX)
                .requires(Q00660_AidingTheFloranVillage::isExperienced, "30291-02.htm")
                .offer("30291-01.htm")
                .accept("30291-03.htm", click -> {
                    click.progress().advanceQuietlyTo(HUNT);
                    click.open("30291-03.htm");
                });
        quest.talk(MARIA).atAnyStep().open("30608-05.html");
        quest.talk(ALEX).atStep(MEET_ALEX).run(this::meetAlex);
        quest.talk(ALEX).atStep(HUNT).open("30291-05.html");

        quest.link(ALEX, "30291-07.html", "30291-09.html", "30291-10.html", "30291-14.html", "30291-18.html")
                .atStep(HUNT)
                .open();
        quest.link(ALEX, "30291-06.html").atStep(HUNT).run(this::sell);
        quest.link(ALEX, FOR_TIMOTHY.giftPage()).atStep(HUNT).run(click -> donate(click, FOR_TIMOTHY));
        quest.link(ALEX, FOR_MARIA.giftPage()).atStep(HUNT).run(click -> donate(click, FOR_MARIA));
        quest.link(ALEX, FOR_THE_CHIEF.giftPage()).atStep(HUNT).run(click -> donate(click, FOR_THE_CHIEF));
        quest.link(ALEX, "30291-08a.html").atStep(HUNT).run(click -> {
            click.progress().finishRepeatable();
            click.open("30291-08a.html");
        });
        quest.link(ALEX, "30291-22.html").atStep(HUNT).run(this::sellAndLeave);

        DROPS.forEach((monster, drop) -> quest.kill(monster)
                .atStep(HUNT)
                .byRandomMemberWithKillerLots(LOTS_OF_THE_KILLER)
                .run(kill -> items.collect(kill.player(), kill.npc(), drop.item(), 1, NO_LIMIT, drop.chance())));
        quest.kill(DELU_LIZARDMAN_COMMANDER)
                .atStep(HUNT)
                .byRandomMemberWithKillerLots(LOTS_OF_THE_KILLER)
                .run(this::collectScales);
    }

    private static boolean isExperienced(Player player) {
        return player.getLevel() >= MIN_LEVEL;
    }

    private void meetAlex(QuestTalk talk) {
        talk.progress().advanceTo(HUNT);
        talk.open("30291-04.html");
    }

    private void collectScales(QuestKill kill) {
        final int scales = ClockBridge.random().nextInt(100) < PERCENT_OF_TWO_SCALES ? 2 : 1;
        if (items.collect(kill.player(), kill.npc(), DELU_LIZARDMANS_SCALE, scales, scales, NO_LIMIT, 1, false)) {
            quests.playMilestone(kill.player());
        }
    }

    private void sell(QuestClick click) {
        final Player player = click.player();
        final long proofs = countProofs(player);
        if (proofs == 0) {
            click.open("30291-08.html");
            return;
        }

        items.rewardAdena(player, proofs * ADENA_FOR_A_PROOF);
        items.takeAll(player, PROOFS);
        click.open("30291-06.html");
    }

    private void sellAndLeave(QuestClick click) {
        final long proofs = countProofs(click.player());
        if (proofs > 0) {
            items.rewardAdena(click.player(), proofs * ADENA_FOR_A_PROOF);
        }
        click.progress().finishRepeatable();
        click.open(proofs > 0 ? "30291-22.html" : "30291-23.html");
    }

    private void donate(QuestClick click, Donation donation) {
        final Player player = click.player();
        if (!takeProofs(player, donation.proofs())) {
            click.open(donation.tooFewPage());
            return;
        }

        final RandomGenerator random = ClockBridge.random();
        if (random.nextDouble() >= donation.chance()) {
            items.rewardAdena(player, donation.consolation());
            click.open(donation.consolationPage());
            return;
        }

        final Gift gift = donation.gifts().get(random.nextInt(donation.gifts().size()));
        items.give(player, gift.scroll(), 1);
        if (gift.adena() != null) {
            items.rewardAdena(player, gift.adena());
        }
        click.open(donation.giftPage());
    }

    private long countProofs(Player player) {
        long proofs = 0;
        for (int proof : PROOFS) {
            proofs += items.count(player, proof);
        }
        return proofs;
    }

    /**
     * Of any kind, in the order of the list.
     *
     * @return {@code false} when the player has fewer; nothing is taken then
     */
    private boolean takeProofs(Player player, long needed) {
        final List<ItemHolder> taken = new ArrayList<>();
        long missing = needed;
        for (int proof : PROOFS) {
            final long part = Math.min(items.count(player, proof), missing);
            if (part > 0) {
                taken.add(Items.item(proof, part));
                missing -= part;
            }
        }
        return (missing == 0) && items.take(player, taken);
    }
}
