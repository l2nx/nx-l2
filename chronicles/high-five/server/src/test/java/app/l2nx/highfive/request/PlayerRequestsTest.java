/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.block.BlockLists;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerRequestsTest {
    private record Dance() implements PlayerRequest {}

    private record Song() implements PlayerRequest {}

    private final RequestingPlayers players = new RequestingPlayers();
    private final Player ann = players.enter("Ann");
    private final Player bob = players.enter("Bob");
    private final Player cid = players.enter("Cid");

    @AfterEach
    void leaveTheWorld() {
        players.close();
    }

    private static boolean asks(Player asking, Player asked) {
        return WorldLoopExtension.callInPass(() -> {
            return PlayerRequests.ask(asking, asked, new Dance());
        });
    }

    private List<Boolean> busy() {
        return WorldLoopExtension.callInPass(
                () -> List.of(PlayerRequests.isOpen(ann), PlayerRequests.isOpen(bob), PlayerRequests.isOpen(cid)));
    }

    @Test
    void answer_shouldNameTheAskingPlayer_andFreeBoth() {
        asks(ann, bob);
        assertThat(busy()).containsExactly(true, true, false);

        final ReceivedRequest<Dance> actual =
                WorldLoopExtension.callInPass(() -> PlayerRequests.take(bob, Dance.class, true));

        assertThat(actual).isEqualTo(new ReceivedRequest<>(ann, new Dance()));
        assertThat(busy()).containsExactly(false, false, false);
    }

    @Test
    void answer_shouldTakeNothing_whenItIsForAnotherRequest_orFromTheOneWhoAsked() {
        asks(ann, bob);

        final List<Object> actual = WorldLoopExtension.callInPass(() ->
                Arrays.asList(PlayerRequests.take(bob, Song.class, true), PlayerRequests.take(ann, Dance.class, true)));

        assertThat(actual).containsOnlyNulls();
        assertThat(busy()).containsExactly(true, true, false);
    }

    @Test
    void request_shouldEnd_whenNobodyAnswersInTime() {
        asks(ann, bob);
        WorldLoopExtension.passAfter(Duration.ofSeconds(14));
        assertThat(busy()).containsExactly(true, true, false);
        WorldLoopExtension.passAfter(Duration.ofSeconds(2));

        assertThat(busy()).containsExactly(false, false, false);
        assertThat(WorldLoopExtension.callInPass(() -> PlayerRequests.take(bob, Dance.class, true)))
                .isNull();
    }

    // The same character may come back within the time, and has not asked for anything.
    @Test
    void request_shouldEnd_whenOneOfThemLeavesTheWorld() {
        for (Player leaving : List.of(ann, bob)) {
            asks(ann, bob);
            WorldLoopExtension.runInPass(() -> new PlayerRequests().leaving(leaving));

            assertThat(busy()).containsExactly(false, false, false);
        }
    }

    @Test
    void player_shouldLearnWhoIsBusy() {
        asks(ann, bob);

        assertThat(asks(ann, cid)).isFalse();
        verify(ann).tell(MessageShown.of(MessageKey.WAITING_FOR_ANOTHER_REPLY));
        assertThat(asks(cid, bob)).isFalse();
        verify(cid)
                .tell(MessageShown.builder(MessageKey.C1_IS_ON_ANOTHER_TASK_PLEASE_TRY_AGAIN_LATER)
                        .text("Bob")
                        .build());
    }

    @Test
    void blockedPlayer_shouldBeTurnedAway_andKeepNobodyBusy() {
        WorldLoopExtension.runInPass(() -> BlockLists.restore(bob, List.of(ann.getObjectId())));

        assertThat(asks(ann, bob)).isFalse();
        assertThat(busy()).containsExactly(false, false, false);
        verify(ann)
                .tell(MessageShown.builder(MessageKey.S1_HAS_PLACED_YOU_ON_HIS_HER_IGNORE_LIST)
                        .text("Bob")
                        .build());
    }

    @Test
    void whoWasDeclined_shouldNotAskTheSamePlayerAgainAtOnce() {
        asks(ann, bob);
        WorldLoopExtension.runInPass(() -> PlayerRequests.take(bob, Dance.class, false));

        assertThat(asks(ann, bob)).isFalse();
        verify(ann)
                .tell(ServerTextShown.builder(ServerText.DECLINED_JUST_NOW)
                        .text("Bob")
                        .build());
        assertThat(busy()).containsExactly(false, false, false);

        assertThat(WorldLoopExtension.callInPass(() -> PlayerRequests.ask(ann, bob, new Song())))
                .as("for something else")
                .isFalse();

        WorldLoopExtension.passAfter(Duration.ofSeconds(11));
        assertThat(asks(ann, bob)).isTrue();
    }

    @Test
    void whoWasAccepted_shouldAskTheSamePlayerAgainAtOnce() {
        asks(ann, bob);
        WorldLoopExtension.runInPass(() -> PlayerRequests.take(bob, Dance.class, true));

        assertThat(asks(ann, bob)).isTrue();
    }

    @Test
    void whoWasDeclined_shouldAskAnotherOne_andBeAskedByTheSamePlayer() {
        asks(ann, bob);
        WorldLoopExtension.runInPass(() -> PlayerRequests.take(bob, Dance.class, false));

        assertThat(asks(ann, cid)).isTrue();
        WorldLoopExtension.runInPass(() -> PlayerRequests.take(cid, Dance.class, true));
        assertThat(asks(bob, ann)).isTrue();
    }

    @Test
    void ask_shouldOpenNoMoreQuestionsThanTheLimitAdmits_andCountOnlyThose() {
        final FloodProtectors limits = mock(FloodProtectors.class);
        final GameClient client = ann.getClient();
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(PacketLimit.QUESTION)).thenReturn(true, false);

        assertThat(asks(ann, bob)).isTrue();
        assertThat(asks(ann, cid)).isFalse();
        WorldLoopExtension.runInPass(() -> PlayerRequests.take(bob, Dance.class, true));
        assertThat(asks(ann, cid)).isFalse();

        verify(limits, times(2)).admits(PacketLimit.QUESTION);
        verify(ann).tell(ServerText.ASKING_TOO_FAST);
    }
}
