/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00259_RequestFromTheFarmOwner;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00259_RequestFromTheFarmOwnerTest {
    private static final int MARIUS = 30405;
    private static final int GIANT_SPIDER = 20103;
    private static final int SPIDER_SKIN = 1495;
    private static final int WOODEN_ARROW = 17;

    private final Quests quests = new Quests();

    /** His pages promise fifty. */
    @Test
    void marius_shouldGiveFiftyArrows_forTenSkins() {
        final Bag bag = new Bag().with(SPIDER_SKIN, 10);
        try (ScriptPlay play = new ScriptPlay(new Q00259_RequestFromTheFarmOwner(quests, bag))) {
            final Player player = play.player();
            play.startQuest(player, "Q00259_RequestFromTheFarmOwner", 1);

            play.click(player, MARIUS, "30405-05.html");

            assertThat(bag.content()).isEqualTo(Map.of(WOODEN_ARROW, 50L));
        }
    }

    @Test
    void spider_shouldLeaveNothing_toWhoHasOnlyTalked() {
        final Bag bag = new Bag();
        try (ScriptPlay play = new ScriptPlay(new Q00259_RequestFromTheFarmOwner(quests, bag))) {
            final Player player = play.player();
            play.talk(player, MARIUS);

            play.kill(player, GIANT_SPIDER);

            assertThat(bag.content()).isEmpty();
        }
    }
}
