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
package app.l2nx.highfive.scripts.quests.Q00250_WatchWhatYouEat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Watch What You Eat (250)
 * @author Gnacik
 * @version 2010-08-05 Based on Freya PTS
 */
@RequiredArgsConstructor
public final class Q00250_WatchWhatYouEat implements Script {
    // NPCs
    private static final int SALLY = 32743;

    // Items
    private static final int FANTASY_MUSHROOM_SPORES = 15493;
    private static final int STICKY_MUSHROOM_SPORES = 15494;
    private static final int ENERGY_PLANT_LEAF = 15495;

    // Monsters and what each of them gives
    private static final Map<Integer, Integer> PLANTS =
            Map.of(18864, FANTASY_MUSHROOM_SPORES, 18865, STICKY_MUSHROOM_SPORES, 18868, ENERGY_PLANT_LEAF);

    // Misc
    private static final int MIN_LEVEL = 82;

    private static final int GATHER_THE_PLANTS = 1;
    private static final int BRING_THE_PLANTS = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 250).items(FANTASY_MUSHROOM_SPORES, STICKY_MUSHROOM_SPORES, ENERGY_PLANT_LEAF);

        quest.start(SALLY)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32743-00.htm")
                .offer("32743-01.htm")
                .pages("32743-02.htm")
                .accept("32743-03.htm");
        quest.talk(SALLY).atStep(GATHER_THE_PLANTS).open("32743-04.htm");
        quest.talk(SALLY).atStep(BRING_THE_PLANTS).run(this::analyze);
        quest.talkAfterwards(SALLY).open("32743-done.htm");
        quest.link(SALLY, "32743-end.htm").atStep(BRING_THE_PLANTS).run(this::reward);

        // What Sally tells about the plants is open to everybody.
        on.requirePage("32743-23.html");
        on.npc(SALLY)
                .firstTalk("32743-20.html")
                .pages(
                        "32743-07.htm",
                        "32743-08.htm",
                        "32743-09.htm",
                        "32743-20.html",
                        "32743-21.html",
                        "32743-24.html",
                        "32743-25.html",
                        "32743-26.html",
                        "32743-27.html")
                .link("32743-22.html", this::tellAboutThePlants);

        PLANTS.forEach((monster, plant) ->
                quest.kill(monster).atStep(GATHER_THE_PLANTS).byKiller().run(kill -> gather(kill, plant)));
    }

    private void tellAboutThePlants(Click click) {
        final boolean completed = quests.of(click.player(), getClass()).isCompleted();
        click.open(completed ? "32743-23.html" : "32743-22.html");
    }

    private void gather(QuestKill kill, int plant) {
        final Player player = kill.player();
        if (items.has(player, plant)) {
            return;
        }

        items.give(player, plant, 1);
        if (hasAllPlants(player)) {
            kill.progress().advanceTo(BRING_THE_PLANTS);
        } else {
            quests.playFound(player);
        }
    }

    private boolean hasAllPlants(Player player) {
        return items.hasAll(player, FANTASY_MUSHROOM_SPORES, STICKY_MUSHROOM_SPORES, ENERGY_PLANT_LEAF);
    }

    private void analyze(QuestTalk talk) {
        final Player player = talk.player();
        if (hasAllPlants(player)) {
            items.takeAll(player, FANTASY_MUSHROOM_SPORES, STICKY_MUSHROOM_SPORES, ENERGY_PLANT_LEAF);
            talk.open("32743-05.htm");
        } else {
            talk.open("32743-06.htm");
        }
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        items.rewardAdena(player, 135661);
        quests.rewardExperience(player, 698334, 76369);
        click.progress().finish();
        click.open("32743-end.htm");
    }
}
