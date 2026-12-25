/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.type;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneForm;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.pvp.PvpFlag.Keeper;
import app.l2nx.highfive.pvp.PvpFlagWatch;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FlagPvPZoneTest {
    private static final int A_MINUTE = 60_000;
    private static final int OVER = -1_000;
    private static final Keeper PENALTY = Keeper.skill(6_040);

    private final Player player = mock(Player.class);
    private final FlagPvPZone zone = WorldLoopExtension.callInPass(() -> new FlagPvPZone(1));

    /** The time is that of a blow before the zone, which itself has none. */
    @Test
    void flag_shouldStayInTheZone_whenTheTimeOfABlowIsOver() {
        WorldLoopExtension.runInPass(() -> {
            PvpFlag.raiseFor(player, Duration.ofMillis(OVER));
            zone.onEnter(player);
            PvpFlagWatch.getInstance().run();
        });

        assertThat(flag()).isOne();
    }

    @Test
    void flag_shouldEndWithTheZone_whenNoBlowWasDealt() {
        WorldLoopExtension.runInPass(() -> {
            zone.onEnter(player);
            zone.onExit(player);
        });

        assertThat(flag()).isZero();
    }

    /** A walk through the zone washes nobody clean, not for a second. */
    @Test
    void flag_shouldOutliveTheZone_whileTheTimeOfABlowRuns() {
        WorldLoopExtension.runInPass(() -> {
            PvpFlag.raiseFor(player, Duration.ofMillis(A_MINUTE));
            zone.onEnter(player);
            zone.onExit(player);
        });

        assertThat(flag()).isOne();
    }

    @ParameterizedTest(name = "the zone lets go first: {0}")
    @ValueSource(booleans = {true, false})
    void flag_shouldStayUntilTheLastKeeperLetsGo(boolean zoneFirst) {
        final Runnable leave = () -> zone.onExit(player);
        final Runnable serve = () -> PvpFlag.release(player, PENALTY);
        WorldLoopExtension.runInPass(() -> {
            zone.onEnter(player);
            PvpFlag.hold(player, PENALTY);
            (zoneFirst ? leave : serve).run();
        });
        assertThat(flag()).isOne();

        WorldLoopExtension.runInPass(zoneFirst ? serve : leave);
        assertThat(flag()).isZero();
    }

    @Test
    void flag_shouldStay_whereTwoZonesOverlap() {
        WorldLoopExtension.runInPass(() -> {
            final FlagPvPZone other = new FlagPvPZone(2);
            zone.onEnter(player);
            other.onEnter(player);
            zone.onExit(player);
        });

        assertThat(flag()).isOne();
    }

    /** The end of an effect comes also when its beginning was left out, as for somebody who was dead. */
    @Test
    void flag_shouldStayInTheZone_whenAPenaltyEndsThatNeverBegan() {
        WorldLoopExtension.runInPass(() -> {
            zone.onEnter(player);
            PvpFlag.release(player, PENALTY);
        });

        assertThat(flag()).isOne();
    }

    /** A teleport takes the player out of its zones as {@code removeCharacter} does. */
    @Test
    void flag_shouldEnd_whenAPlayerIsTeleportedOutOfTheZone() {
        enter();
        assertThat(flag()).isOne();

        WorldLoopExtension.runInPass(() -> zone.removeCharacter(player));
        assertThat(flag()).isZero();
    }

    /** The dead have none there, and whoever rises has it again. */
    @Test
    void flag_shouldComeBack_whenThePlayerRisesInTheZone() {
        enter();
        WorldLoopExtension.runInPass(() -> zone.onDieInside(player));
        assertThat(flag()).isZero();

        WorldLoopExtension.runInPass(() -> zone.onReviveInside(player));
        assertThat(flag()).isOne();
    }

    /** The zone lets go of them twice, at the death and at the teleport, and a penalty must not pay for the second time. */
    @Test
    void flag_shouldStayForThePenalty_whenThePlayerDiesInTheZoneAndIsTeleported() {
        enter();
        WorldLoopExtension.runInPass(() -> {
            PvpFlag.hold(player, PENALTY);
            zone.onDieInside(player);
            zone.removeCharacter(player);
        });
        assertThat(flag()).isOne();

        WorldLoopExtension.runInPass(() -> PvpFlag.release(player, PENALTY));
        assertThat(flag()).isZero();
    }

    private void enter() {
        final ZoneForm everywhere = mock(ZoneForm.class);
        when(everywhere.isInsideZone(anyInt(), anyInt(), anyInt())).thenReturn(true);
        WorldLoopExtension.runInPass(() -> {
            zone.setZone(everywhere);
            zone.revalidateInZone(player);
        });
    }

    private int flag() {
        return WorldLoopExtension.callInPass(() -> (int) PvpFlag.of(player));
    }
}
