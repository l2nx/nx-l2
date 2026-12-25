/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** One near viewer is allowed; the shown player has two, one beside it and one far away. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CrowdReplicationTest {
    private static final Duration REFRESH = Duration.ofSeconds(2);

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final Crowd crowd = mock(Crowd.class);
    private final List<List<Player>> choices = new ArrayList<>();
    private final Player shown = player(1, 0);
    private final Player near = player(2, 10);
    private final Player far = player(3, 2_000);
    private final List<String> sent = new ArrayList<>();
    private Crowd current;
    private long nanos;
    private long nanosPerLook;
    private int changedByChoice;

    @BeforeEach
    void aCrowdSeesThePlayer(Loop world) {
        when(crowd.isSeenBy(near)).thenReturn(true);
        when(crowd.isSeenBy(far)).thenReturn(true);
        doAnswer(call -> {
                    final List<Player> choice = new ArrayList<>();
                    call.<Iterable<Player>>getArgument(0).forEach(choice::add);
                    choices.add(choice);
                    return changedByChoice;
                })
                .when(crowd)
                .choose(any());
        when(shown.viewerCount()).thenReturn(2);
        when(shown.getStatus()).thenReturn(mock(PlayerStatus.class));
        when(shown.crowd()).thenAnswer(_ -> current);
        when(shown.becomeCrowd()).thenAnswer(_ -> current = crowd);
        doAnswer(_ -> current = null).when(shown).endCrowd();
        doAnswer(call -> {
                    List.of(near, far).forEach(call.<Consumer<Player>>getArgument(0));
                    return null;
                })
                .when(shown)
                .forEachViewer(any());
        final CrowdProperties properties =
                CrowdProperties.builder().nearViewers(1).nearRefresh(REFRESH).build();
        WorldLoopExtension.runInPass(() -> {
            List.of(shown, near, far).forEach(World::addObject);
            new CrowdReplication(properties, new ReplicationMetrics(meters), () -> nanos += nanosPerLook, this::sent)
                    .install(world);
        });
    }

    @AfterEach
    void leaveTheWorld() {
        WorldLoopExtension.runInPass(() -> List.of(shown, near, far).forEach(World::removeObject));
    }

    @Test
    void choose_shouldCountWhomItChanges_andTheChoicesThatChangeNobody() {
        changedByChoice = 7;
        WorldLoopExtension.passAfter(CrowdReplication.ROUND);
        WorldLoopExtension.passAfter(REFRESH);
        changedByChoice = 0;
        WorldLoopExtension.passAfter(REFRESH);

        assertThat(meters.get("l2nx.replication.crowd.changed").summary().count())
                .isEqualTo(1);
        assertThat(meters.get("l2nx.replication.crowd.changed").summary().totalAmount())
                .isEqualTo(7);
        assertThat(meters.get("l2nx.replication.crowd.same").counter().count()).isEqualTo(1);
        assertThat(meters.get("l2nx.replication.crowd.players").summary().max()).isEqualTo(1);
    }

    @Test
    void choose_shouldShowThePlayerWholeToTheNearest_andAgainAfterTheRefresh() {
        WorldLoopExtension.passAfter(CrowdReplication.ROUND);
        WorldLoopExtension.passAfter(REFRESH);
        assertThat(choices).containsExactly(List.of(near));

        WorldLoopExtension.passAfter(REFRESH);

        assertThat(choices).containsExactly(List.of(near), List.of(near));
    }

    @Test
    void choose_shouldSendTheAppearance_onlyToAChosenViewerThatIsBehind() {
        when(crowd.isBehind(any())).thenReturn(true);

        WorldLoopExtension.passAfter(CrowdReplication.ROUND);
        WorldLoopExtension.passAfter(REFRESH);

        assertThat(sent).containsExactly("1 to [2]");
    }

    /** From then on everybody gets every change, so nobody may stay behind. */
    @Test
    void serve_shouldBringEveryViewerUpToDate_whenTheCrowdIsOver() {
        WorldLoopExtension.passAfter(CrowdReplication.ROUND);
        WorldLoopExtension.passAfter(REFRESH);
        when(crowd.isBehind(far)).thenReturn(true);
        when(shown.viewerCount()).thenReturn(1);

        WorldLoopExtension.passAfter(REFRESH);

        assertThat(current).isNull();
        assertThat(sent).containsExactly("1 to [3]");
    }

    @Test
    void look_shouldLeaveAPlayerAlone_whenNoMoreSeeItThanMayBeNear() {
        when(shown.viewerCount()).thenReturn(1);

        WorldLoopExtension.passAfter(CrowdReplication.ROUND);
        WorldLoopExtension.passAfter(REFRESH);

        verify(shown, never()).becomeCrowd();
    }

    @Test
    void serve_shouldPrepareNoCrowd_whenItIsGoneBeforeTheTurn_andPrepareTheNextOne() {
        WorldLoopExtension.passAfter(CrowdReplication.ROUND);
        when(shown.viewerCount()).thenReturn(1);
        WorldLoopExtension.passAfter(REFRESH);
        verify(shown, never()).becomeCrowd();

        when(shown.viewerCount()).thenReturn(2);
        WorldLoopExtension.passAfter(CrowdReplication.ROUND);
        WorldLoopExtension.passAfter(REFRESH);

        verify(shown).becomeCrowd();
        assertThat(choices).containsExactly(List.of(near));
    }

    /** Its owner is a viewer of the summon, though not of itself. */
    @Test
    void choose_shouldShowTheSummonWholeToItsOwnerAndItsVictim_andToWhoeverSeesTheOwnerWhole() {
        final Player victim = player(4, 2_000);
        // Its client is closing: it stands among the victims for some passes more.
        final Player leaving = player(5, 2_000);
        final Summon summon = mock(Summon.class);
        final Crowd ofTheSummon = mock(Crowd.class);
        final List<Player> chosen = new ArrayList<>();
        when(shown.hasSummon()).thenReturn(true);
        when(shown.getSummon()).thenReturn(summon);
        when(summon.viewerCount()).thenReturn(3);
        doAnswer(_ -> {
                    when(summon.crowd()).thenReturn(ofTheSummon);
                    return ofTheSummon;
                })
                .when(summon)
                .becomeCrowd();
        when(ofTheSummon.isSeenBy(any())).thenAnswer(call -> call.getArgument(0) != leaving);
        doAnswer(call -> {
                    List.of(victim, leaving).forEach(call.<Consumer<Player>>getArgument(1));
                    return null;
                })
                .when(ofTheSummon)
                .forEachVictimSince(anyLong(), any());
        doAnswer(call -> {
                    chosen.clear();
                    call.<Iterable<Player>>getArgument(0).forEach(chosen::add);
                    return null;
                })
                .when(ofTheSummon)
                .choose(any());

        WorldLoopExtension.passAfter(CrowdReplication.ROUND);
        WorldLoopExtension.passAfter(REFRESH);

        assertThat(chosen).containsExactlyInAnyOrder(shown, near, victim);
    }

    /** A crowd that forms or breaks up at once: thousands are due together, and nobody's HP may wait for them. */
    @Test
    void choose_shouldLeaveTheRestToTheNextPass_whenTheBudgetIsUsedUp(Loop world) {
        final Player second = player(5, 20);
        final Crowd ofTheSecond = mock(Crowd.class);
        when(second.viewerCount()).thenReturn(2);
        when(second.getStatus()).thenReturn(mock(PlayerStatus.class));
        doAnswer(_ -> {
                    when(second.crowd()).thenReturn(ofTheSecond);
                    return ofTheSecond;
                })
                .when(second)
                .becomeCrowd();
        WorldLoopExtension.runInPass(() -> World.addObject(second));
        WorldLoopExtension.passAfter(CrowdReplication.ROUND);
        nanosPerLook = Duration.ofMillis(1).toNanos();

        // Both are due by now, 1 and 5 ms after they were found.
        WorldLoopExtension.passAfter(Duration.ofMillis(5));
        assertThat(choices).hasSize(1);
        verify(second, never()).becomeCrowd();

        WorldLoopExtension.passAfter(Duration.ofMillis(1));
        verify(ofTheSecond).choose(any());
        WorldLoopExtension.runInPass(() -> World.removeObject(second));
    }

    private void sent(Creature creature, Collection<Player> behind) {
        sent.add(creature.getObjectId() + " to "
                + behind.stream().map(Player::getObjectId).toList());
    }

    private static Player player(int objectId, int x) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.isPlayer()).thenReturn(true);
        when(player.controller()).thenReturn(player);
        when(player.getX()).thenReturn(x);
        WorldTestObjects.numberView(player, objectId);
        return player;
    }
}
