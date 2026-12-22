/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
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
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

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
            when(player.useMagic(skill, true, false)).thenReturn(true);

            GroundPoint.cast(player, skill, point, true, false);

            final InOrder inOrder = inOrder(player);
            inOrder.verify(player).setCurrentSkillWorldPosition(point);
            inOrder.verify(player).useMagic(skill, true, false);
            verify(player).setCurrentSkillWorldPosition(any());
        }

        @Test
        void cast_shouldKeepThePointOfTheCastBefore_whenTheSkillIsRefused() {
            final Location before = new Location(1, 2, 3);
            when(player.getCurrentSkillWorldPosition()).thenReturn(before);

            GroundPoint.cast(player, skill, point, false, false);

            final InOrder inOrder = inOrder(player);
            inOrder.verify(player).useMagic(skill, false, false);
            inOrder.verify(player).setCurrentSkillWorldPosition(before);
        }

        @Test
        void cast_shouldLeaveThePointOfTheCastUnderWay() {
            when(player.isCastingNow()).thenReturn(true);

            GroundPoint.cast(player, skill, point, false, false);

            verify(player, never()).setCurrentSkillWorldPosition(any());
        }

        @Test
        void cast_shouldKeepThePointWithTheQueuedSkill_untilItsTurnComes() {
            final SkillUseHolder queued = new SkillUseHolder(skill, false, true);
            when(player.isCastingNow()).thenReturn(true, false);
            when(player.getQueuedSkill()).thenReturn(queued);
            GroundPoint.cast(player, skill, point, false, true);
            verify(player, never()).setCurrentSkillWorldPosition(any());

            new QueuedMagicUseTask(player, queued).run();

            verify(player).setCurrentSkillWorldPosition(point);
        }

        @Test
        void cast_shouldNotTouchAnotherSkillInTheQueue() {
            final Skill other = mock(Skill.class);
            when(other.getId()).thenReturn(1);
            final SkillUseHolder queued = new SkillUseHolder(other, false, false);
            when(player.isCastingNow()).thenReturn(true);
            when(player.getQueuedSkill()).thenReturn(queued);

            GroundPoint.cast(player, skill, point, false, false);

            assertThat(queued.getPoint()).isNull();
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
            when(player.getCurrentSkillWorldPosition()).thenReturn(point);
            when(player.isInsideRadius2D(point, CAST_RANGE + COLLISION)).thenReturn(inRange);

            try (MockedStatic<Geo> geo = mockStatic(Geo.class)) {
                geo.when(() -> Geo.canSee(player, point)).thenReturn(inSight);

                assertThat(GroundPoint.isInReach(player, skill)).isEqualTo(expected);
            }
        }

        @Test
        void isInReach_shouldBeFalse_withoutAPoint() {
            assertThat(GroundPoint.isInReach(player, skill)).isFalse();
        }

        @Test
        void isInReach_shouldBeTrue_whenTheSkillIsNotCastOnTheGroundOrTheCasterIsNoPlayer() {
            assertThat(GroundPoint.isInReach(mock(Creature.class), skill)).isTrue();

            when(skill.getTargetType()).thenReturn(TargetType.ONE);
            assertThat(GroundPoint.isInReach(player, skill)).isTrue();
        }
    }
}
