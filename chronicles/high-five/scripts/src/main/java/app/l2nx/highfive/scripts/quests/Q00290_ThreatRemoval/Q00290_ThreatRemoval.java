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
package app.l2nx.highfive.scripts.quests.Q00290_ThreatRemoval;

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
import app.l2nx.highfive.scripts.quests.Q00251_NoSecrets.Q00251_NoSecrets;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Threat Removal (290)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00290_ThreatRemoval implements Script {
    // NPC
    private static final int PINAPS = 30201;

    // Items
    private static final int ENCHANT_WEAPON_S = 959;
    private static final int ENCHANT_ARMOR_S = 960;
    private static final int FIRE_CRYSTAL = 9552;
    private static final int SEL_MAHUM_ID_TAG = 15714;

    // Chances in a thousand, by the monster
    private static final Map<Integer, Integer> MONSTERS = Map.of(
            22775, 932, // Sel Mahum Drill Sergeant
            22776, 397, // Sel Mahum Training Officer
            22777, 932, // Sel Mahum Drill Sergeant
            22778, 932, // Sel Mahum Drill Sergeant
            22780, 363, // Sel Mahum Recruit
            22781, 483, // Sel Mahum Soldier
            22782, 363, // Sel Mahum Recruit
            22783, 352, // Sel Mahum Soldier
            22784, 363, // Sel Mahum Recruit
            22785, 169); // Sel Mahum Soldier

    // Rewards, each entry as likely as the others
    private static final List<ItemHolder> REWARDS = List.of(
            Items.item(ENCHANT_WEAPON_S, 1),
            Items.item(ENCHANT_ARMOR_S, 1),
            Items.item(ENCHANT_ARMOR_S, 1),
            Items.item(ENCHANT_ARMOR_S, 1),
            Items.item(ENCHANT_ARMOR_S, 2),
            Items.item(ENCHANT_ARMOR_S, 2),
            Items.item(ENCHANT_ARMOR_S, 3),
            Items.item(FIRE_CRYSTAL, 1),
            Items.item(FIRE_CRYSTAL, 1),
            Items.item(FIRE_CRYSTAL, 2));

    // Misc
    private static final int MIN_LEVEL = 82;
    private static final int PRICE = 400;
    private static final int NO_LIMIT = 0;

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 290).items(SEL_MAHUM_ID_TAG);

        quest.start(PINAPS)
                .requires(this::mayStart, "30201-03.html")
                .offer("30201-01.htm")
                .accept("30201-02.html");
        quest.talk(PINAPS).atStep(HUNT).run(this::greet);
        quest.link(PINAPS, "30201-06.html").atStep(HUNT).run(this::reward);
        quest.link(PINAPS, "30201-07.html").atStep(HUNT).open();
        quest.link(PINAPS, "exit").atStep(HUNT).run(this::askToStay);
        quest.link(PINAPS, "30201-10.html").atStep(HUNT).run(click -> quit(click, "30201-10.html"));

        MONSTERS.forEach((monster, chance) ->
                quest.kill(monster).atStep(HUNT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private boolean mayStart(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q00251_NoSecrets.class).isCompleted();
    }

    private void collect(QuestKill kill, int chance) {
        items.collect(kill.player(), kill.npc(), SEL_MAHUM_ID_TAG, 1, NO_LIMIT, chance / 1000.0);
    }

    private void greet(QuestTalk talk) {
        talk.open(items.count(talk.player(), SEL_MAHUM_ID_TAG) < PRICE ? "30201-04.html" : "30201-05.html");
    }

    private void reward(QuestClick click) {
        if (!items.take(click.player(), SEL_MAHUM_ID_TAG, PRICE)) {
            return;
        }

        final ItemHolder reward = REWARDS.get(ClockBridge.random().nextInt(REWARDS.size()));
        items.reward(click.player(), reward.getId(), reward.getCount());
        click.open("30201-06.html");
    }

    private void askToStay(QuestClick click) {
        if (items.has(click.player(), SEL_MAHUM_ID_TAG)) {
            click.open("30201-08.html");
        } else {
            quit(click, "30201-09.html");
        }
    }

    private void quit(QuestClick click, String page) {
        click.progress().finishRepeatable();
        click.open(page);
    }
}
