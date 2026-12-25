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
package app.l2nx.highfive.scripts.quests.Q00422_RepentYourSins;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Repent Your Sins (422)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00422_RepentYourSins implements Script {
    // NPCs
    private static final int BLACKSMITH_PUSHKIN = 30300;
    private static final int PIOTUR = 30597;
    private static final int ELDER_CASIAN = 30612;
    private static final int KATARI = 30668;
    private static final int MAGISTER_JOAN = 30718;
    private static final int BLACK_JUDGE = 30981;

    // Items
    private static final int RATMAN_SCAVENGERS_SKULL = 4326;
    private static final int TUREK_WAR_HOUNDS_TAIL = 4327;
    private static final int TYRANT_KINGPINS_HEART = 4328;
    private static final int TRISALIM_TARANTULAS_VENOM_SAC = 4329;
    private static final int MANUAL_OF_MANACLES = 4331;
    /** As Pushkin makes them. */
    private static final int FORGED_MANACLES = 4330;
    /** They call the sin eater and have its level. */
    private static final int MANACLES_OF_THE_SIN_EATER = 4425;
    /** What is left of them when the sin eater is gone; the player keeps it. */
    private static final int MANACLES_OF_PENITENT = 4426;

    // Materials
    private static final int SILVER_NUGGET = 1873;
    private static final int ADAMANTITE_NUGGET = 1877;
    private static final int COKES = 1879;
    private static final int STEEL = 1880;
    private static final int BLACKSMITHS_FRAME = 1892;
    private static final List<ItemHolder> MATERIALS = List.of(
            Items.item(SILVER_NUGGET, 10),
            Items.item(ADAMANTITE_NUGGET, 2),
            Items.item(COKES, 10),
            Items.item(STEEL, 5),
            Items.item(BLACKSMITHS_FRAME, 1));

    // Monsters
    private static final int SCAVENGER_WERERAT = 20039;
    private static final int TYRANT_KINGPIN = 20193;
    private static final int TUREK_WAR_HOUND = 20494;
    private static final int TRISALIM_TARANTULA = 20561;

    /** By level: the first one that is not too easy for the player. */
    private static final List<Errand> ERRANDS = List.of(
            Errand.builder()
                    .helped(KATARI)
                    .highestLevel(20)
                    .step(2)
                    .monster(SCAVENGER_WERERAT)
                    .trophy(RATMAN_SCAVENGERS_SKULL)
                    .count(10)
                    .page("30981-03.htm")
                    .build(),
            Errand.builder()
                    .helped(PIOTUR)
                    .highestLevel(30)
                    .step(3)
                    .monster(TUREK_WAR_HOUND)
                    .trophy(TUREK_WAR_HOUNDS_TAIL)
                    .count(10)
                    .page("30981-04.htm")
                    .build(),
            Errand.builder()
                    .helped(ELDER_CASIAN)
                    .highestLevel(40)
                    .step(4)
                    .monster(TYRANT_KINGPIN)
                    .trophy(TYRANT_KINGPINS_HEART)
                    .count(1)
                    .page("30981-05.htm")
                    .build(),
            Errand.builder()
                    .helped(MAGISTER_JOAN)
                    .highestLevel(Integer.MAX_VALUE)
                    .step(5)
                    .monster(TRISALIM_TARANTULA)
                    .trophy(TRISALIM_TARANTULAS_VENOM_SAC)
                    .count(3)
                    .page("30981-06.htm")
                    .build());

    private static final int HAVE_THE_MANACLES_MADE = 14;
    private static final int BRING_THE_MANACLES = 15;
    private static final int RAISE_THE_SIN_EATER = 16;

    /** From the end of the first errand on; the others are {@link #AND_LATER}. */
    private static final int ERRAND_IS_DONE = 10;

    private static final int[] AND_LATER = {11, 12, 13, HAVE_THE_MANACLES_MADE, BRING_THE_MANACLES, RAISE_THE_SIN_EATER
    };

    /** The NPC whom the player was sent to help. */
    private static final QuestCounter HELPED = QuestCounter.named("helped");
    /** That of the player when they were given the sin eater, which has to outgrow it. */
    private static final QuestCounter LEVEL = QuestCounter.named("level");

    private final Quests quests;
    private final Items items;

    /**
     * What the Black Judge asks for first.
     *
     * @param step to go there; the hunt is four steps later, and the way back to the judge another four
     * @param page the answer of the judge to the yes
     */
    @Builder(toBuilder = true)
    private record Errand(int helped, int highestLevel, int step, int monster, int trophy, int count, String page) {
        private int hunt() {
            return step + 4;
        }

        private int done() {
            return step + 8;
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 422)
                .items(
                        RATMAN_SCAVENGERS_SKULL,
                        TUREK_WAR_HOUNDS_TAIL,
                        TYRANT_KINGPINS_HEART,
                        TRISALIM_TARANTULAS_VENOM_SAC,
                        FORGED_MANACLES,
                        MANUAL_OF_MANACLES,
                        MANACLES_OF_THE_SIN_EATER);

        quest.start(BLACK_JUDGE)
                .requires(player -> Kills.murders(player) > 0, "30981-01.htm")
                .offer("30981-02.htm")
                .accept("ACCEPT", Q00422_RepentYourSins::begin);
        for (Errand errand : ERRANDS) {
            quest.talk(BLACK_JUDGE).atStep(errand.step(), errand.hunt()).open("30981-07.html");
            registerErrand(quest, errand);
        }

        quest.talk(BLACK_JUDGE).atStep(ERRAND_IS_DONE, AND_LATER).run(this::judge);
        quest.talk(BLACKSMITH_PUSHKIN).atStep(ERRAND_IS_DONE, AND_LATER).run(this::talkToPushkin);
        quest.giveAgain(items, BLACKSMITH_PUSHKIN, FORGED_MANACLES, BRING_THE_MANACLES);

        quest.link(BLACK_JUDGE, "30981-11.html")
                .atStep(ERRAND_IS_DONE, AND_LATER)
                .run(this::putInManacles);
        quest.link(BLACK_JUDGE, "30981-14.html", "30981-17.html")
                .atStep(ERRAND_IS_DONE, AND_LATER)
                .open();
        quest.link(BLACK_JUDGE, "30981-15t.html")
                .atStep(ERRAND_IS_DONE, AND_LATER)
                .run(this::release);
        quest.link(BLACK_JUDGE, "30981-18.html")
                .atStep(ERRAND_IS_DONE, AND_LATER)
                .run(this::quit);
    }

    private void registerErrand(QuestRegistration quest, Errand errand) {
        final int helped = errand.helped();
        final String thanks = helped + "-04.html";
        quest.talk(helped).atStep(errand.step()).run(talk -> {
            talk.progress().advanceTo(errand.hunt());
            talk.open(helped + "-01.html");
        });
        quest.talk(helped).atStep(errand.hunt()).run(talk -> {
            if (items.count(talk.player(), errand.trophy()) < errand.count()) {
                talk.open(helped + "-02.html");
                return;
            }

            items.takeAll(talk.player(), errand.trophy());
            talk.progress().advanceTo(errand.done());
            talk.open(helped + "-03.html");
        });
        quest.talk(helped).atStep(errand.done()).open(thanks);
        quest.talk(helped)
                .atStep(HAVE_THE_MANACLES_MADE, BRING_THE_MANACLES, RAISE_THE_SIN_EATER)
                .run(talk -> {
                    if (talk.progress().get(HELPED) == helped) {
                        talk.open(thanks);
                    } else {
                        talk.openNothingHere();
                    }
                });

        quest.kill(errand.monster())
                .atStep(errand.hunt())
                .byKiller()
                .run(kill -> items.collect(kill.player(), kill.npc(), errand.trophy(), 1, errand.count()));
    }

    private static void begin(QuestClick click) {
        final Errand errand = ERRANDS.stream()
                .filter(any -> click.player().getLevel() <= any.highestLevel())
                .findFirst()
                .orElseThrow();
        click.progress().set(HELPED, errand.helped());
        click.progress().advanceQuietlyTo(errand.step());
        click.open(errand.page());
    }

    private void judge(QuestTalk talk) {
        final Player player = talk.player();
        final Item manacles = items.find(player, MANACLES_OF_THE_SIN_EATER);
        if (manacles != null) {
            talk.open(hasGrown(manacles, talk.progress()) ? "30981-13.html" : "30981-12.html");
        } else if (items.has(player, MANACLES_OF_PENITENT)) {
            talk.open("30981-16t.html");
        } else if (items.has(player, FORGED_MANACLES)) {
            talk.open("30981-10.html");
        } else if (items.has(player, MANUAL_OF_MANACLES) || talk.progress().isAtStep(BRING_THE_MANACLES)) {
            talk.open("30981-09.html");
        } else {
            items.give(player, MANUAL_OF_MANACLES, 1);
            talk.progress().advanceTo(HAVE_THE_MANACLES_MADE);
            talk.open("30981-08.html");
        }
    }

    private static boolean hasGrown(Item manacles, QuestProgress progress) {
        return manacles.getEnchantLevel() > progress.get(LEVEL);
    }

    private void talkToPushkin(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, FORGED_MANACLES)
                || items.has(player, MANACLES_OF_THE_SIN_EATER)
                || items.has(player, MANACLES_OF_PENITENT)) {
            talk.open("30300-03.html");
        } else if (!items.has(player, MANUAL_OF_MANACLES)) {
            talk.openNothingHere();
        } else if (items.take(player, MATERIALS)) {
            items.takeAll(player, MANUAL_OF_MANACLES);
            items.give(player, FORGED_MANACLES, 1);
            talk.progress().advanceTo(BRING_THE_MANACLES);
            talk.open("30300-01.html");
        } else {
            talk.open("30300-02.html");
        }
    }

    private void putInManacles(QuestClick click) {
        final Player player = click.player();
        if (items.has(player, MANACLES_OF_THE_SIN_EATER)) {
            click.openNothingHere();
            return;
        }
        final boolean hasForged = items.take(player, FORGED_MANACLES, 1);
        final boolean hasOld = items.take(player, MANACLES_OF_PENITENT, 1);
        if (!hasForged && !hasOld) {
            click.openNothingHere();
            return;
        }

        click.progress().set(LEVEL, player.getLevel());
        items.give(player, MANACLES_OF_THE_SIN_EATER, 1);
        click.progress().advanceQuietlyTo(RAISE_THE_SIN_EATER);
        click.open("30981-11.html");
    }

    private void release(QuestClick click) {
        final Player player = click.player();
        final Item manacles = items.find(player, MANACLES_OF_THE_SIN_EATER);
        if ((manacles == null) || !hasGrown(manacles, click.progress())) {
            click.openNothingHere();
            return;
        }
        if (player.hasSummon()) {
            click.open("30981-15t.html");
            return;
        }

        // What the player has learned meanwhile does not count for the sin eater.
        final int gained =
                manacles.getEnchantLevel() - Math.max(click.progress().get(LEVEL), player.getLevel());
        final int mostForgiven = Math.max(1, gained);
        final int forgiven = ClockBridge.random().nextInt(mostForgiven) + 1;
        final int murders = Kills.murders(player);
        items.take(player, manacles);
        items.give(player, MANACLES_OF_PENITENT, 1);
        if (murders <= forgiven) {
            Kills.setMurders(player, 0);
            click.progress().finishRepeatable();
            click.open("30981-15.html");
        } else {
            Kills.setMurders(player, murders - forgiven);
            click.open("30981-16.html");
        }
    }

    private void quit(QuestClick click) {
        // From an older page: the sin eater would lose its manacles.
        if (items.has(click.player(), MANACLES_OF_THE_SIN_EATER)) {
            click.openNothingHere();
            return;
        }

        click.progress().finishRepeatable();
        click.open("30981-18.html");
    }
}
