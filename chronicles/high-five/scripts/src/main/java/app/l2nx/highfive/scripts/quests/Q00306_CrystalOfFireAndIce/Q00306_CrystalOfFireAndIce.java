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
package app.l2nx.highfive.scripts.quests.Q00306_CrystalOfFireAndIce;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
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
 * Crystals of Fire and Ice (306)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00306_CrystalOfFireAndIce implements Script {
    // NPC
    private static final int KATERINA = 30004;

    // Items
    private static final int FLAME_SHARD = 1020;
    private static final int ICE_SHARD = 1021;

    // Misc
    private static final int MIN_LEVEL = 17;
    private static final int NO_LIMIT = 0;
    private static final int SHARDS_FOR_BONUS = 10;

    // Monsters
    private static final int UNDINE_NOBLE = 20115;
    private static final Shard UNDINE_NOBLE_SHARD = new Shard(ICE_SHARD, 1000.0 / 950);
    private static final Map<Integer, Shard> SHARED_MONSTERS = Map.of(
            20109, new Shard(FLAME_SHARD, 1000.0 / 925), // Salamander
            20110, new Shard(ICE_SHARD, 1000.0 / 900), // Undine
            20112, new Shard(FLAME_SHARD, 1000.0 / 900), // Salamander Elder
            20113, new Shard(ICE_SHARD, 1000.0 / 925), // Undine Elder
            20114, new Shard(FLAME_SHARD, 1000.0 / 925)); // Salamander Noble

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 306).items(FLAME_SHARD, ICE_SHARD);

        quest.start(KATERINA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30004-02.htm")
                .offer("30004-03.htm")
                .accept("30004-04.htm");
        quest.talk(KATERINA).atStep(HUNT).run(this::reward);
        quest.link(KATERINA, "30004-08.html").atStep(HUNT).run(this::quit);
        quest.link(KATERINA, "30004-09.html").atStep(HUNT).open();

        SHARED_MONSTERS.forEach((monster, shard) ->
                quest.kill(monster).atStep(HUNT).byRandomMember().run(kill -> collect(kill, shard)));
        // The Undine Noble gives its shard to the killer only.
        quest.kill(UNDINE_NOBLE).atStep(HUNT).byKiller().run(kill -> collect(kill, UNDINE_NOBLE_SHARD));
    }

    private void collect(QuestKill kill, Shard shard) {
        items.collect(kill.player(), kill.npc(), shard.itemId(), 1, NO_LIMIT, shard.chance());
    }

    private void reward(QuestTalk talk) {
        final long flame = items.count(talk.player(), FLAME_SHARD);
        final long ice = items.count(talk.player(), ICE_SHARD);
        if ((flame + ice) == 0) {
            talk.open("30004-05.html");
            return;
        }

        final int bonus = (flame + ice) >= SHARDS_FOR_BONUS ? 5000 : 0;
        items.rewardAdena(talk.player(), (flame * 40) + (ice * 40) + bonus);
        items.takeAll(talk.player(), FLAME_SHARD, ICE_SHARD);
        talk.open("30004-07.html");
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("30004-08.html");
    }

    @Builder(toBuilder = true)
    private record Shard(int itemId, double chance) {}
}
