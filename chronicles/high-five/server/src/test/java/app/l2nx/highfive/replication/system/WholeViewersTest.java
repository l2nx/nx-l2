/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** One near viewer is allowed, and it stands beside the shown player; the others are far away. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WholeViewersTest {
    private static final int FAR = 2_000;
    private static final long NOW = 100_000;

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final Player shown = player(0);
    private final Player near = player(10);
    private final Player far = player(FAR);
    private final WholeViewers viewers = new WholeViewers(shown);
    private final Set<Player> inView = new HashSet<>(Set.of(near, far));
    private Set<Creature> selecting = Set.of();

    @BeforeEach
    void nobodySelectsTheShownPlayer() {
        final PlayerStatus status = mock(PlayerStatus.class);
        doAnswer(call -> {
                    selecting.forEach(call.<Consumer<Creature>>getArgument(0));
                    return null;
                })
                .when(status)
                .forEachStatusListener(any());
        when(shown.getStatus()).thenReturn(status);
    }

    @Test
    void choose_shouldLeaveOutAFarViewer_whenNothingLinksThem() {
        assertThat(chosen(NOW)).containsExactly(near);
    }

    @Test
    void choose_shouldAddWhoSelectedThePlayer() {
        selecting = Set.of(far);

        assertThat(chosen(NOW)).containsExactlyInAnyOrder(near, far);
    }

    @Test
    void choose_shouldAddTheParty() {
        final Party party = mock(Party.class);
        when(party.getMembers()).thenReturn(List.of(shown, far));
        when(shown.getParty()).thenReturn(party);

        assertThat(chosen(NOW)).containsExactlyInAnyOrder(near, far);
    }

    @Test
    void choose_shouldAddTheVictim_forTheTimeOfTheCombatStance() {
        WorldLoopExtension.runInPass(() -> viewers.attacked(far, NOW));

        assertThat(chosen(NOW + AttackStanceTaskManager.COMBAT_TIME)).containsExactlyInAnyOrder(near, far);
        assertThat(chosen(NOW + AttackStanceTaskManager.COMBAT_TIME + 1)).containsExactly(near);
    }

    @Test
    void choose_shouldCountTheTimeOfTheCombatStanceFromTheLastAttack() {
        WorldLoopExtension.runInPass(() -> {
            viewers.attacked(far, NOW);
            viewers.attacked(far, NOW + 10_000);
        });

        assertThat(chosen(NOW + 10_000 + AttackStanceTaskManager.COMBAT_TIME)).containsExactlyInAnyOrder(near, far);
    }

    @Test
    void choose_shouldAddAGameMaster() {
        when(far.isGM()).thenReturn(true);

        assertThat(chosen(NOW)).containsExactlyInAnyOrder(near, far);
    }

    @Test
    void choose_shouldAddAnObserver() {
        when(far.inObserverMode()).thenReturn(true);

        assertThat(chosen(NOW)).containsExactlyInAnyOrder(near, far);
    }

    @Test
    void choose_shouldLeaveOutAnotherPartyOfTheCommandChannel() {
        final CommandChannel channel = mock(CommandChannel.class);
        when(channel.getMembers()).thenReturn(List.of(shown, far));
        final Party own = mock(Party.class);
        when(own.getMembers()).thenReturn(List.of(shown));
        when(own.getCommandChannel()).thenReturn(channel);
        final Party other = mock(Party.class);
        when(other.getCommandChannel()).thenReturn(channel);
        when(shown.getParty()).thenReturn(own);
        when(far.getParty()).thenReturn(other);

        assertThat(chosen(NOW)).containsExactly(near);
    }

    @Test
    void choose_shouldLeaveOutTheClanAndTheAlliance() {
        final Clan clan = mock(Clan.class);
        for (Player player : List.of(shown, far)) {
            when(player.getClan()).thenReturn(clan);
            when(player.getClanId()).thenReturn(1);
            when(player.getAllyId()).thenReturn(2);
        }

        assertThat(chosen(NOW)).containsExactly(near);
    }

    @Test
    void choose_shouldLeaveOutWhoeverDoesNotHaveThePlayerInView() {
        inView.remove(far);
        when(far.isGM()).thenReturn(true);
        selecting = Set.of(far);

        assertThat(chosen(NOW)).containsExactly(near);
    }

    private Set<Player> chosen(long now) {
        final Set<Player> chosen = new LinkedHashSet<>();
        WorldLoopExtension.runInPass(() -> {
            final CrowdGrid grid = new CrowdGrid();
            final Crowd crowd = mock(Crowd.class);
            when(crowd.isSeenBy(any())).thenAnswer(call -> inView.contains(call.<Player>getArgument(0)));
            grid.refill(List.of(shown, near, far));
            viewers.choose(crowd, grid, 1, now, chosen);
        });
        return chosen;
    }

    private Player player(int x) {
        final Player player = mock(Player.class);
        when(player.getX()).thenReturn(x);
        return player;
    }
}
