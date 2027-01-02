/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00635_IntoTheDimensionalRift;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.PlayerPlay;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.sevensigns.RiftEntered;
import app.l2nx.highfive.sevensigns.RiftLeft;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00635_IntoTheDimensionalRiftTest {
    private static final String NAME = "Q00635_IntoTheDimensionalRift";

    private final Q00635_IntoTheDimensionalRift script = new Q00635_IntoTheDimensionalRift(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(script);
        player = play.player();
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void quest_shouldBegin_whenThePlayerComesIn() {
        play.happens(new RiftEntered(player));

        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        verify(player).tell(new SoundPlayed("ItemSound.quest_accept"));
    }

    @Test
    void quest_shouldGoOn_whenWhoIsOnItComesInAgain() {
        play.happens(new RiftEntered(player));
        clearInvocations(player);

        play.happens(new RiftEntered(player));

        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        verify(player, never()).tell(any(ViewEvent.class));
    }

    /** They may begin it again with the next visit. */
    @Test
    void quest_shouldBeForgotten_whenThePlayerGoesOut() {
        play.happens(new RiftEntered(player));

        play.happens(new RiftLeft(player));

        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> QuestLog.has(player, NAME)))
                .isFalse();
        verify(player).tell(new SoundPlayed("ItemSound.quest_finish"));
    }

    /** Nobody enters the game inside the rift: also who was in it when the server stopped stands in the waiting room. */
    @Test
    void quest_shouldBeForgotten_whenThePlayerEntersTheGame() {
        play.happens(new RiftEntered(player));

        new PlayerPlay(play, script).enter(player);

        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> QuestLog.has(player, NAME)))
                .isFalse();
    }

    @Test
    void wayOut_shouldTellNothing_toWhoHasGivenTheQuestUp() {
        play.happens(new RiftLeft(player));

        verify(player, never()).tell(any(ViewEvent.class));
    }
}
