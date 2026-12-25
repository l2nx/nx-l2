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
package app.l2nx.highfive.scripts.quests.Q00254_LegendaryTales;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Legendary Tales (254)
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00254_LegendaryTales implements Script {
    // NPC
    private static final int GILMORE = 30754;

    // Items
    private static final int LARGE_DRAGON_SKULL = 17249;
    private static final int[] VESPER_WEAPONS = {
        13467, // Vesper Thrower
        13466, // Vesper Singer
        13465, // Vesper Caster
        13464, // Vesper Retributer
        13463, // Vesper Avenger
        13457, // Vesper Cutter
        13458, // Vesper Slasher
        13459, // Vesper Buster
        13460, // Vesper Sharper
        13461, // Vesper Fighter
        13462 // Vesper Stormer
    };

    // Misc
    private static final int MIN_LEVEL = 80;

    private static final int DEFEAT_THE_DRAGONS = 1;
    private static final int RETURN_TO_GILMORE = 2;

    /** The {@link Dragon#mark} of each one that fell. */
    private static final QuestCounter SLAIN_DRAGONS = QuestCounter.named("slainDragons");

    private static final int SKULLS = Dragon.values().length;

    private final Quests quests;
    private final Items items;

    @RequiredArgsConstructor
    private enum Dragon {
        EMERALD_HORN(25718, "30754-22.html", "30754-16.html"),
        DUST_RIDER(25719, "30754-23.html", "30754-17.html"),
        BLEEDING_FLY(25720, "30754-24.html", "30754-18.html"),
        BLACK_DAGGER_WING(25721, "30754-25.html", "30754-19.html"),
        SHADOW_SUMMONER(25722, "30754-26.html", "30754-16.html"),
        SPIKE_SLASHER(25723, "30754-27.html", "30754-17.html"),
        MUSCLE_BOMBER(25724, "30754-28.html", "30754-18.html");

        private final int npcId;
        private final String skullFound;
        private final String skullMissing;

        private int mark() {
            return 1 << ordinal();
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 254).items(LARGE_DRAGON_SKULL);

        quest.start(GILMORE)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30754-00.htm")
                .offer("30754-01.htm")
                .pages("30754-02.html", "30754-03.html", "30754-04.htm")
                .accept("30754-05.html");
        quest.talk(GILMORE)
                .atStep(DEFEAT_THE_DRAGONS)
                .run(talk ->
                        talk.open(items.has(talk.player(), LARGE_DRAGON_SKULL) ? "30754-14.htm" : "30754-06.html"));
        quest.talk(GILMORE)
                .atStep(RETURN_TO_GILMORE)
                .run(talk -> talk.open(hasAllSkulls(talk.player()) ? "30754-07.html" : "30754-12.htm"));
        quest.talkAfterwards(GILMORE).open("30754-29.html");

        quest.link(GILMORE, "30754-15.html", "30754-20.html", "30754-21.html")
                .atAnyStep()
                .open();
        quest.link(GILMORE, "30754-08.html").atStep(RETURN_TO_GILMORE).open();
        for (int weapon : VESPER_WEAPONS) {
            quest.link(GILMORE, Integer.toString(weapon))
                    .atStep(RETURN_TO_GILMORE)
                    .run(click -> reward(click, weapon));
        }

        for (Dragon dragon : Dragon.values()) {
            quest.link(GILMORE, Integer.toString(dragon.npcId))
                    .atAnyStep()
                    .run(click ->
                            click.open(hasSlain(click.progress(), dragon) ? dragon.skullFound : dragon.skullMissing));
            // Also at the next step: who has lost a skull since then takes another one.
            quest.kill(dragon.npcId)
                    .atStep(DEFEAT_THE_DRAGONS, RETURN_TO_GILMORE)
                    .byEveryMember()
                    .run(kill -> takeTheSkull(kill, dragon));
        }
    }

    private boolean hasAllSkulls(Player player) {
        return items.count(player, LARGE_DRAGON_SKULL) >= SKULLS;
    }

    private static boolean hasSlain(QuestProgress progress, Dragon dragon) {
        return (progress.get(SLAIN_DRAGONS) & dragon.mark()) != 0;
    }

    /** A skull for each kind of dragon; all look the same, so any dragon makes up for a lost one. */
    private void takeTheSkull(QuestKill kill, Dragon dragon) {
        final int slain = kill.progress().get(SLAIN_DRAGONS) | dragon.mark();
        final int kinds = Integer.bitCount(slain);
        kill.progress().set(SLAIN_DRAGONS, slain);
        if (items.count(kill.player(), LARGE_DRAGON_SKULL) >= kinds) {
            return;
        }

        items.give(kill.player(), LARGE_DRAGON_SKULL, 1);
        if (kill.progress().isAtStep(DEFEAT_THE_DRAGONS) && (kinds == SKULLS)) {
            kill.progress().advanceTo(RETURN_TO_GILMORE);
        } else {
            quests.playFound(kill.player());
        }
    }

    private void reward(QuestClick click, int weapon) {
        if (!hasAllSkulls(click.player())) {
            click.openNothingHere();
            return;
        }

        items.reward(click.player(), weapon, 1);
        click.progress().finish();
        click.open("30754-09.html");
    }
}
