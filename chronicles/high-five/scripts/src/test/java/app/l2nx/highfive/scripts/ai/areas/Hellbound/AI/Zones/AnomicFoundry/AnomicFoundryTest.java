/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.AnomicFoundry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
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
class AnomicFoundryTest {
    private static final int LESSER_EVIL = 22_398;
    private static final int GREATER_EVIL = 22_399;
    private static final Duration LONG = Duration.ofHours(1);

    private final Hellbound hellbound = mock(Hellbound.class);
    private final Spawns spawns = mock(Spawns.class);
    private final List<Attackable> evils = new ArrayList<>();
    private ScriptPlay play;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new AnomicFoundry(
                hellbound, mock(Movements.class), mock(NpcAi.class), spawns, mock(Speech.class), ScriptPlay.timers()));
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Attackable evil = play.npc(call.getArgument(0));
            Lives.begin(evil);
            evils.add(evil);
            return evil;
        });
        play.start();
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void evils_shouldBeginToCome_whenHellboundGrowsLater() {
        pass(LONG);
        assertThat(evils).isEmpty();

        when(hellbound.level()).thenReturn(10);
        pass(LONG);
        assertThat(evils).isNotEmpty();
    }

    @Test
    void entrances_shouldHoldFiveEach_andFillAgain() {
        when(hellbound.level()).thenReturn(10);
        pass(LONG.multipliedBy(5));
        assertThat(evils)
                .hasSize(15)
                .allSatisfy(evil -> assertThat(evil.getId()).isEqualTo(LESSER_EVIL));

        play.die(evils.getFirst());
        pass(LONG.multipliedBy(5));
        assertThat(evils).hasSize(16);
    }

    @Test
    void evil_shouldGoDownFromTheEntranceToTheHeart() {
        when(hellbound.level()).thenReturn(10);
        while (evils.isEmpty()) {
            play.pass(Duration.ofSeconds(10));
        }
        when(hellbound.level()).thenReturn(1);

        play.teleport(evils.getFirst());
        assertThat(evils).as("one goes on in the hall").hasSize(2);
        play.pass(Duration.ofMillis(100));
        verify(spawns).despawn(evils.getFirst());

        play.teleport(evils.get(1));
        pass(LONG);
        assertThat(evils).hasSize(3);
        assertThat(evils.getLast().getId()).isEqualTo(GREATER_EVIL);
    }

    @Test
    void heart_shouldHoldTen_whoWalkRoundAndRoundInIt() {
        when(hellbound.level()).thenReturn(10);
        while (evils.isEmpty()) {
            play.pass(Duration.ofSeconds(10));
        }
        when(hellbound.level()).thenReturn(1);

        int inTheHeart = 0;
        for (int round = 0; round < 15; round++) {
            // An evil of the hall goes down each time, and everybody in the heart ends a round.
            sendOneToTheHall();
            play.teleport(evils.getLast());
            pass(LONG);
            evils.stream().filter(evil -> evil.getId() == GREATER_EVIL).forEach(play::teleport);
            inTheHeart = (int) evils.stream()
                    .filter(evil -> evil.getId() == GREATER_EVIL)
                    .count();
        }

        assertThat(inTheHeart).isEqualTo(10);
    }

    @Test
    void heart_shouldGetOne_whenTwoLeaveTheHallTogether() {
        when(hellbound.level()).thenReturn(10);
        while (evils.size() < 2) {
            play.pass(Duration.ofSeconds(10));
        }
        when(hellbound.level()).thenReturn(1);
        final List<Attackable> first = List.copyOf(evils);
        first.forEach(play::teleport);
        List.copyOf(evils.subList(first.size(), evils.size())).forEach(play::teleport);

        pass(LONG);

        assertThat(evils).filteredOn(evil -> evil.getId() == GREATER_EVIL).hasSize(1);
    }

    private void sendOneToTheHall() {
        when(hellbound.level()).thenReturn(10);
        final int before = evils.size();
        while (evils.size() == before) {
            play.pass(Duration.ofSeconds(10));
        }
        when(hellbound.level()).thenReturn(1);
        play.teleport(evils.getLast());
    }

    private void pass(Duration time) {
        for (Duration left = time; left.isPositive(); left = left.minusSeconds(10)) {
            play.pass(Duration.ofSeconds(10));
        }
    }
}
