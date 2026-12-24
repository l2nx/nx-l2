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
package app.l2nx.highfive.scripts.quests.Q00352_HelpRoodRaiseANewPet;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Help Rood Raise A New Pet! (352)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00352_HelpRoodRaiseANewPet implements Script {
    // NPC
    private static final int ROOD = 31067;

    // Items
    private static final int LIENRIK_EGG1 = 5860;
    private static final int LIENRIK_EGG2 = 5861;

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final int NO_LIMIT = 0;

    /** One roll of 100: below the first bound a plain egg, from there to the second a red one. */
    @Builder(toBuilder = true)
    private record EggBounds(int plain, int red) {}

    private static final Map<Integer, EggBounds> MOBS = Map.of(
            20786, EggBounds.builder().plain(46).red(48).build(), // lienrik
            21644, EggBounds.builder().plain(46).red(48).build(), // lienrik_a
            21645, EggBounds.builder().plain(69).red(71).build()); // lienrik_lad_a

    private static final int COLLECT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 352).items(LIENRIK_EGG1, LIENRIK_EGG2);

        quest.start(ROOD)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31067-05.html")
                .offer("31067-01.htm")
                .pages("31067-02.htm", "31067-03.htm")
                .accept("31067-04.htm");
        quest.talk(ROOD).atStep(COLLECT).run(this::buyEggs);
        quest.link(ROOD, "31067-07.html", "31067-10.html").atAnyStep().open();
        quest.link(ROOD, "31067-08.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("31067-08.html");
        });

        MOBS.forEach((monster, bounds) ->
                quest.kill(monster).atStep(COLLECT).byKiller().run(kill -> collect(kill, bounds)));
    }

    private void collect(QuestKill kill, EggBounds bounds) {
        final int roll = ClockBridge.random().nextInt(100);
        if (roll < bounds.plain()) {
            items.collect(kill.player(), kill.npc(), LIENRIK_EGG1, 1, NO_LIMIT);
        } else if (roll < bounds.red()) {
            items.collect(kill.player(), kill.npc(), LIENRIK_EGG2, 1, NO_LIMIT);
        }
    }

    private void buyEggs(QuestTalk talk) {
        final long plain = items.count(talk.player(), LIENRIK_EGG1);
        final long red = items.count(talk.player(), LIENRIK_EGG2);
        if ((plain == 0) && (red == 0)) {
            talk.open("31067-06.html");
        } else if (plain == 0) {
            talk.openNothingHere();
        } else if (red == 0) {
            items.rewardAdena(talk.player(), (plain * 34) + (plain >= 10 ? 4000 : 2000));
            items.takeAll(talk.player(), LIENRIK_EGG1);
            talk.open("31067-09.html");
        } else {
            items.rewardAdena(talk.player(), 4000 + (plain * 34) + (red * 1025));
            items.takeAll(talk.player(), LIENRIK_EGG1, LIENRIK_EGG2);
            talk.open("31067-11.html");
        }
    }
}
