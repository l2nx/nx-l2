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
package app.l2nx.highfive.scripts.quests.Q00369_CollectorOfJewels;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Collector of Jewels (369)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00369_CollectorOfJewels implements Script {
    // NPC
    private static final int NELL = 30376;

    // Items
    private static final int FLARE_SHARD = 5882;
    private static final int FREEZING_SHARD = 5883;

    // Misc
    private static final int MIN_LEVEL = 25;
    private static final int FIRST_BATCH = 50;
    private static final int SECOND_BATCH = 200;

    /** What a monster drops. */
    @Builder(toBuilder = true)
    private record Drop(int item, int count, double chance) {}

    // Mobs
    private static final Map<Integer, Drop> DROPS = Map.of(
            20609, flare(0.75, 1), // salamander_lakin
            20612, flare(0.91, 1), // salamander_rowin
            20749, flare(1, 2), // death_fire
            20616, freezing(0.81, 1), // undine_lakin
            20619, freezing(0.87, 1), // undine_rowin
            20747, freezing(1, 2)); // roxide

    private static final int COLLECT = 1;
    private static final int RETURN = 2;
    private static final int COLLECT_MORE = 3;
    private static final int RETURN_MORE = 4;

    /** The first batch is paid at its return step, which stays until the player agrees to go on. */
    private static final QuestCounter FIRST_BATCH_PAID = QuestCounter.named("firstBatchPaid");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 369).items(FLARE_SHARD, FREEZING_SHARD);

        quest.start(NELL)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30376-03.html")
                .offer("30376-01.htm")
                .accept("30376-02.htm");
        quest.talk(NELL).atStep(COLLECT, RETURN).run(this::firstReward);
        quest.talk(NELL).atStep(COLLECT_MORE, RETURN_MORE).run(this::secondReward);
        quest.link(NELL, "30376-05.html").atAnyStep().open();
        quest.link(NELL, "30376-06.html").atStep(RETURN).run(click -> {
            if (isFirstBatchPaid(click.progress())) {
                click.progress().advanceTo(COLLECT_MORE);
                click.open("30376-06.html");
            }
        });
        quest.link(NELL, "30376-07.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("30376-07.html");
        });

        DROPS.forEach((monster, drop) -> quest.kill(monster)
                .atAnyStep()
                .byRandomMember(player -> wants(player, drop.item()))
                .run(kill -> collect(kill, drop)));
    }

    private static Drop flare(double chance, int count) {
        return Drop.builder().item(FLARE_SHARD).count(count).chance(chance).build();
    }

    private static Drop freezing(double chance, int count) {
        return Drop.builder().item(FREEZING_SHARD).count(count).chance(chance).build();
    }

    private static boolean isFirstBatchPaid(QuestProgress progress) {
        return progress.get(FIRST_BATCH_PAID) > 0;
    }

    private static int batchOf(QuestProgress progress) {
        return progress.isAtStep(COLLECT_MORE, RETURN_MORE) ? SECOND_BATCH : FIRST_BATCH;
    }

    private boolean wants(Player player, int shard) {
        final QuestProgress progress = quests.of(player, getClass());
        final boolean paid = progress.isAtStep(COLLECT, RETURN) && isFirstBatchPaid(progress);
        return !paid && (items.count(player, shard) < batchOf(progress));
    }

    private long shards(Player player) {
        return items.count(player, FLARE_SHARD) + items.count(player, FREEZING_SHARD);
    }

    private void collect(QuestKill kill, Drop drop) {
        final int batch = batchOf(kill.progress());
        if (items.collect(kill.player(), kill.npc(), drop.item(), drop.count(), batch, drop.chance())
                && (shards(kill.player()) >= (batch * 2))) {
            kill.progress().advanceQuietlyTo(batch == FIRST_BATCH ? RETURN : RETURN_MORE);
        }
    }

    private void firstReward(QuestTalk talk) {
        if (isFirstBatchPaid(talk.progress())) {
            talk.open("30376-09.html");
        } else if (shards(talk.player()) < (FIRST_BATCH * 2)) {
            talk.open("30376-08.html");
        } else {
            items.rewardAdena(talk.player(), 31810);
            items.takeAll(talk.player(), FLARE_SHARD, FREEZING_SHARD);
            talk.progress().set(FIRST_BATCH_PAID, 1);
            talk.open("30376-04.html");
        }
    }

    private void secondReward(QuestTalk talk) {
        if (shards(talk.player()) < (SECOND_BATCH * 2)) {
            talk.open("30376-11.html");
            return;
        }

        items.rewardAdena(talk.player(), 84415);
        talk.progress().finishRepeatable();
        talk.open("30376-10.html");
    }
}
