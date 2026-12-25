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
package app.l2nx.highfive.scripts.quests.Q00905_RefinedDragonBlood;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Refined Dragon Blood (905)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00905_RefinedDragonBlood implements Script {
    // NPCs
    private static final int[] SEPARATED_SOULS = {32864, 32865, 32866, 32867, 32868, 32869, 32870, 32891};

    // Items
    private static final int UNREFINED_RED_DRAGON_BLOOD = 21913;
    private static final int UNREFINED_BLUE_DRAGON_BLOOD = 21914;
    private static final int REFINED_RED_DRAGON_BLOOD = 21903;
    private static final int REFINED_BLUE_DRAGON_BLOOD = 21904;

    // Monsters
    private static final Map<Integer, Integer> BLOOD_OF = Map.ofEntries(
            Map.entry(22844, UNREFINED_BLUE_DRAGON_BLOOD), // Dragon Knight
            Map.entry(22845, UNREFINED_BLUE_DRAGON_BLOOD), // Dragon Knight
            Map.entry(22846, UNREFINED_BLUE_DRAGON_BLOOD), // Elite Dragon Knight
            Map.entry(22847, UNREFINED_BLUE_DRAGON_BLOOD), // Dragon Knight Warrior
            Map.entry(22848, UNREFINED_RED_DRAGON_BLOOD), // Drake Leader
            Map.entry(22849, UNREFINED_RED_DRAGON_BLOOD), // Drake Warrior
            Map.entry(22850, UNREFINED_RED_DRAGON_BLOOD), // Drake Scout
            Map.entry(22851, UNREFINED_RED_DRAGON_BLOOD), // Drake Mage
            Map.entry(22852, UNREFINED_BLUE_DRAGON_BLOOD), // Dragon Guard
            Map.entry(22853, UNREFINED_BLUE_DRAGON_BLOOD)); // Dragon Mage

    // Misc
    private static final int MIN_LEVEL = 83;
    private static final int BLOOD_NEEDED = 10;

    private static final int COLLECT_BLOOD = 1;
    private static final int RETURN = 2;

    /** Set once the player has been told that the refining takes time. */
    private static final QuestCounter REFINING = QuestCounter.named("refining");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 905).items(UNREFINED_RED_DRAGON_BLOOD, UNREFINED_BLUE_DRAGON_BLOOD);

        for (int soul : SEPARATED_SOULS) {
            quest.start(soul)
                    .daily("32864-03.html")
                    .requires(player -> player.getLevel() >= MIN_LEVEL, "32864-02.html")
                    .offer("32864-01.htm")
                    .pages("32864-04.htm")
                    .accept("32864-05.htm");
            quest.talk(soul).atStep(COLLECT_BLOOD).open("32864-06.html");
            quest.talk(soul).atStep(RETURN).run(this::refine);
            quest.link(soul, "32864-09.html", "32864-10.html").atStep(RETURN).open();
            quest.link(soul, "32864-11.html")
                    .atStep(RETURN)
                    .run(click -> reward(click, REFINED_RED_DRAGON_BLOOD, "32864-11.html"));
            quest.link(soul, "32864-12.html")
                    .atStep(RETURN)
                    .run(click -> reward(click, REFINED_BLUE_DRAGON_BLOOD, "32864-12.html"));
        }

        quest.kill(BLOOD_OF.keySet().stream().mapToInt(Integer::intValue).toArray())
                .atStep(COLLECT_BLOOD)
                .byEveryMember()
                .run(this::collectBlood);
    }

    private void refine(QuestTalk talk) {
        if (talk.progress().get(REFINING) == 0) {
            talk.progress().set(REFINING, 1);
            talk.open("32864-07.html");
        } else {
            talk.open("32864-08.html");
        }
    }

    private void collectBlood(QuestKill kill) {
        final int blood = BLOOD_OF.get(kill.npc().getId());
        if (items.collectUntil(kill.player(), kill.npc(), blood, 1, BLOOD_NEEDED, 1, this::hasBothBloods)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private boolean hasBothBloods(Player player) {
        return (items.count(player, UNREFINED_RED_DRAGON_BLOOD) >= BLOOD_NEEDED)
                && (items.count(player, UNREFINED_BLUE_DRAGON_BLOOD) >= BLOOD_NEEDED);
    }

    private void reward(QuestClick click, int refinedBlood, String page) {
        if (click.player().getLevel() < MIN_LEVEL) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), refinedBlood, 1);
        quests.playFound(click.player());
        click.progress().finish();
        click.open(page);
    }
}
