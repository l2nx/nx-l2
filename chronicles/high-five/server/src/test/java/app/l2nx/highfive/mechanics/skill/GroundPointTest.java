/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.tasks.creature.QueuedMagicUseTask;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mechanics.skill.holders.SkillUseHolder;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.casting.PressedSkills;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class GroundPointTest {
    private static final int SKILL_ID = 1419;
    private static final int CAST_RANGE = 900;
    private static final int COLLISION = 9;

    private final Location point = new Location(100, 200, 0);
    private final Player player = mock(Player.class);
    private final Skill skill = mock(Skill.class);

    @BeforeEach
    void skill() {
        when(skill.getId()).thenReturn(SKILL_ID);
        when(skill.getTargetType()).thenReturn(TargetType.GROUND);
    }

    @Nested
    class Cast {
        @Test
        void cast_shouldSetThePointBeforeTheSkillIsUsed() {
            final Location[] whenUsed = new Location[1];
            when(player.useMagic(skill, true, false)).thenAnswer(_ -> {
                whenUsed[0] = PressedSkills.point(player);
                return true;
            });

            WorldLoopExtension.runInPass(() -> GroundPoint.cast(player, skill, point, true, false));

            assertThat(whenUsed[0]).isEqualTo(point);
            assertThat(aim()).isEqualTo(point);
        }

        @Test
        void cast_shouldKeepThePointOfTheCastBefore_whenTheSkillIsRefused() {
            final Location before = new Location(1, 2, 3);

            WorldLoopExtension.runInPass(() -> {
                PressedSkills.aimAt(player, before);
                GroundPoint.cast(player, skill, point, false, false);
            });

            verify(player).useMagic(skill, false, false);
            assertThat(aim()).isEqualTo(before);
        }

        @Test
        void cast_shouldKeepThePointWithTheQueuedSkill_untilItsTurnComes() {
            when(player.isCastingNow()).thenReturn(true);
            usesWhatItIsTold();
            WorldLoopExtension.runInPass(() -> GroundPoint.cast(player, skill, point, false, true));
            assertThat(aim()).as("of the cast under way").isNull();

            when(player.isCastingNow()).thenReturn(false);
            doReturn(true).when(player).useMagic(skill, false, true);
            WorldLoopExtension.runInPass(() -> new QueuedMagicUseTask(player, PressedSkills.next(player)).run());

            assertThat(aim()).isEqualTo(point);
        }

        @Test
        void cast_shouldNotTouchAnotherSkillInTheQueue() {
            final Skill other = mock(Skill.class);
            when(other.getId()).thenReturn(1);
            when(player.isCastingNow()).thenReturn(true);
            usesWhatItIsTold();
            when(player.isSkillDisabled(skill)).thenReturn(true);

            final SkillUseHolder queued = WorldLoopExtension.callInPass(() -> {
                player.useMagic(other, false, false);
                GroundPoint.cast(player, skill, point, false, false);
                return PressedSkills.next(player);
            });

            assertThat(queued.getSkillId()).isEqualTo(1);
            assertThat(queued.getPoint()).isNull();
        }

        private void usesWhatItIsTold() {
            when(player.useMagic(any(), anyBoolean(), anyBoolean()))
                    .thenAnswer(call ->
                            PressedSkills.use(player, call.getArgument(0), call.getArgument(1), call.getArgument(2)));
        }

        private Location aim() {
            return WorldLoopExtension.callInPass(() -> PressedSkills.point(player));
        }
    }

    @Nested
    class OnTheMap {
        @Test
        void onTheMap_shouldPutThePointOnTheGround() {
            try (MockedStatic<Geo> geo = mockStatic(Geo.class)) {
                geo.when(() -> Geo.height(100, 200, 15_000)).thenReturn(-3_000);

                final Location actual = GroundPoint.onTheMap(100, 200, 15_000);

                assertThat(List.of(actual.getX(), actual.getY(), actual.getZ())).containsExactly(100, 200, -3_000);
            }
        }

        @ParameterizedTest
        @CsvSource({
            "2000000000, 200, 0",
            "-2000000000, 200, 0",
            "100, 2000000000, 0",
            "100, -2000000000, 0",
            "100, 200, 2000000000",
            "100, 200, -2000000000"
        })
        void onTheMap_shouldBeNull_whenThePointIsOffTheMap(int x, int y, int z) {
            assertThat(GroundPoint.onTheMap(x, y, z)).isNull();
        }
    }

    @Nested
    class IsInReach {
        @ParameterizedTest(name = "in range {0}, in sight {1}: {2}")
        @CsvSource({"true, true, true", "false, true, false", "true, false, false"})
        void isInReach_shouldAskForTheRangeAndTheSight(boolean inRange, boolean inSight, boolean expected) {
            final PlayerTemplate template = mock(PlayerTemplate.class);
            when(template.getCollisionRadius()).thenReturn(COLLISION);
            when(player.getTemplate()).thenReturn(template);
            when(player.getMagicalAttackRange(skill)).thenReturn(CAST_RANGE);
            when(player.isInsideRadius2D(point, CAST_RANGE + COLLISION)).thenReturn(inRange);

            try (MockedStatic<Geo> geo = mockStatic(Geo.class)) {
                geo.when(() -> Geo.canSee(player, point)).thenReturn(inSight);

                final boolean actual = WorldLoopExtension.callInPass(() -> {
                    PressedSkills.aimAt(player, point);
                    return GroundPoint.isInReach(player, skill);
                });

                assertThat(actual).isEqualTo(expected);
            }
        }

        @Test
        void isInReach_shouldBeFalse_withoutAPoint() {
            final boolean actual = WorldLoopExtension.callInPass(() -> GroundPoint.isInReach(player, skill));

            assertThat(actual).isFalse();
        }

        @Test
        void isInReach_shouldBeTrue_whenTheSkillIsNotCastOnTheGroundOrTheCasterIsNoPlayer() {
            assertThat(GroundPoint.isInReach(mock(Creature.class), skill)).isTrue();

            when(skill.getTargetType()).thenReturn(TargetType.ONE);
            assertThat(GroundPoint.isInReach(player, skill)).isTrue();
        }
    }
}
