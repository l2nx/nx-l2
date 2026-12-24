/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.type;

import static app.l2nx.highfive.entity.zone.ZoneTestObjects.player;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneTestObjects;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pvp.PvpFlag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SiegeZoneTest {
    private static SiegeZone zone() {
        return WorldLoopExtension.callInPass(() -> {
            final SiegeZone zone = new SiegeZone(70_501);
            zone.setZone(ZoneTestObjects.boxAroundOrigin());
            zone.setParameter("castleId", "3");
            return zone;
        });
    }

    @Nested
    class SetParameter {
        @Test
        void setParameter_shouldSetTheSiegeObjectId() {
            final SiegeZone zone = zone();

            final int actual = WorldLoopExtension.callInPass(zone::getSiegeObjectId);

            assertThat(actual).isEqualTo(3);
        }

        @Test
        void setParameter_shouldRefuseASecondSiegeObject() {
            final SiegeZone zone = zone();

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> zone.setParameter("fortId", "101")))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class BanishForeigners {
        @Test
        void banishForeigners_shouldTeleportOnlyPlayersOfOtherClans() {
            final SiegeZone zone = zone();
            final Player owner = player(268_600_001);
            final Player foreigner = player(268_600_002);
            when(owner.getClanId()).thenReturn(5);
            when(foreigner.getClanId()).thenReturn(6);

            WorldLoopExtension.runInPass(() -> {
                zone.revalidateInZone(owner);
                zone.revalidateInZone(foreigner);
                zone.banishForeigners(5);
            });

            verify(foreigner).teleToLocation(TeleportWhereType.TOWN);
            verify(owner, never()).teleToLocation(TeleportWhereType.TOWN);
        }
    }

    @Nested
    class UpdateZoneStatusForCharactersInside {
        private final SiegeZone zone = zone();
        private final Player inside = player(268_600_003);
        private int state;

        @BeforeEach
        void enter() {
            final Siegable siege = mock(Siegable.class);
            doAnswer(call -> {
                        state += call.<Boolean>getArgument(1) ? 1 : -1;
                        return true;
                    })
                    .when(inside)
                    .setInsideZone(eq(ZoneId.SIEGE), anyBoolean());
            when(inside.isInsideZone(ZoneId.SIEGE)).thenAnswer(_ -> state > 0);
            when(inside.isGM()).thenReturn(true);
            WorldLoopExtension.runInPass(() -> {
                zone.setSiegeInstance(siege);
                zone.revalidateInZone(inside);
            });
        }

        private void begin() {
            zone.setActive(true);
            zone.updateZoneStatusForCharactersInside();
        }

        @Test
        void update_shouldGiveTheStateOfASiege_andTakeItAway() {
            WorldLoopExtension.runInPass(this::begin);
            assertThat(state).isEqualTo(1);

            WorldLoopExtension.runInPass(() -> {
                zone.setActive(false);
                zone.updateZoneStatusForCharactersInside();
            });
            assertThat(state).isZero();
        }

        @Test
        void update_shouldGiveTheStateOnce_whenThePlayerHasComeBackBeforeItsTurn() {
            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    begin();
                    zone.removeCharacter(inside);
                    state = 0;
                    zone.revalidateInZone(inside);
                });
                assertThat(state).isEqualTo(1);

                others.end();
            }

            assertThat(state).isEqualTo(1);
        }

        /** Its zones let it go only when it arrives. */
        @Test
        void exit_shouldNotFlagWhoWasSentOutBeforeTheSiegeBegan() {
            when(inside.isTeleporting()).thenReturn(true);
            WorldLoopExtension.runInPass(() -> {
                begin();
                zone.removeCharacter(inside);
            });

            assertThat(state).isLessThanOrEqualTo(0);
            assertThat(WorldLoopExtension.<Byte>callInPass(() -> PvpFlag.of(inside)))
                    .isZero();
        }

        @Test
        void exit_shouldFlagWhoLeavesTheSiege() {
            WorldLoopExtension.runInPass(() -> {
                begin();
                zone.removeCharacter(inside);
            });

            assertThat(WorldLoopExtension.<Byte>callInPass(() -> PvpFlag.of(inside)))
                    .isOne();
        }
    }
}
