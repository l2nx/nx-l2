/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.taskmanagers.CreatureFollowTaskManager;
import app.l2nx.highfive.world.casting.PressedSkills;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerAITest {
    private static final Location CLICK = new Location(10, 20, 30);

    private final Player player = mock(Player.class);
    private MockedStatic<CreatureFollowTaskManager> follow;
    private MockedStatic<AttackStanceTaskManager> stance;
    private MockedStatic<ClockBridge> clock;
    private PlayerAI ai;

    @BeforeEach
    void setUp() {
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        follow = mockStatic(CreatureFollowTaskManager.class);
        follow.when(CreatureFollowTaskManager::getInstance).thenReturn(mock(CreatureFollowTaskManager.class));
        stance = mockStatic(AttackStanceTaskManager.class);
        stance.when(AttackStanceTaskManager::getInstance).thenReturn(mock(AttackStanceTaskManager.class));
        clock = mockStatic(ClockBridge.class);
        when(player.isPlayer()).thenReturn(true);
        when(player.controller()).thenReturn(player);
        when(player.isSpawned()).thenReturn(true);
        when(player.hasAI()).thenReturn(true);
        when(player.moveToLocation(anyInt(), anyInt(), anyInt(), anyInt())).thenReturn(true);
        ai = new PlayerAI(player);
    }

    @AfterEach
    void tearDown() {
        clock.close();
        stance.close();
        follow.close();
    }

    private void clickMoveDuringSwing() {
        when(player.isAttackingNow()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> ai.setIntentionMoveTo(CLICK));
        assertThat(ai.getNextIntention()).isEqualTo(Intention.MOVE_TO);
    }

    @Nested
    class NotifyActionCancel {
        @Test
        void notifyActionCancel_shouldReissueTheSavedMove_whenTheSwingIsOver() {
            clickMoveDuringSwing();
            when(player.isAttackingNow()).thenReturn(false);

            WorldLoopExtension.runInPass(ai::notifyActionCancel);

            verify(player).moveToLocation(10, 20, 30, 0);
            assertThat(ai.getIntention()).isEqualTo(Intention.MOVE_TO);
            assertThat(ai.getNextIntention()).isNull();
        }

        @Test
        void notifyActionCancel_shouldKeepTheMoveSavedWithoutAnAnswer_whenTheSwingStillRuns() {
            clickMoveDuringSwing();

            WorldLoopExtension.runInPass(ai::notifyActionCancel);

            verify(player, never()).moveToLocation(anyInt(), anyInt(), anyInt(), anyInt());
            verify(player, times(1)).tell(ActionCancelled.INSTANCE);
            assertThat(ai.getNextIntention()).isEqualTo(Intention.MOVE_TO);
        }

        @Test
        void notifyActionReadyToAct_shouldReplayTheMoveKeptThroughTheCancel_whenTheSwingEnds() {
            clickMoveDuringSwing();
            WorldLoopExtension.runInPass(ai::notifyActionCancel);
            when(player.isAttackingNow()).thenReturn(false);

            WorldLoopExtension.runInPass(ai::notifyActionReadyToAct);

            verify(player).moveToLocation(10, 20, 30, 0);
            assertThat(ai.getIntention()).isEqualTo(Intention.MOVE_TO);
            assertThat(ai.getNextIntention()).isNull();
        }

        @Test
        void notifyActionCancel_shouldNotReplayTheSavedMove_whenTheActorIsDead() {
            clickMoveDuringSwing();
            when(player.isAttackingNow()).thenReturn(false);
            when(player.isAlikeDead()).thenReturn(true);

            WorldLoopExtension.runInPass(ai::notifyActionCancel);

            verify(player, never()).moveToLocation(anyInt(), anyInt(), anyInt(), anyInt());
            assertThat(ai.getIntention()).isNotEqualTo(Intention.MOVE_TO);
            assertThat(ai.getNextIntention()).isNull();
        }

        @Test
        void notifyActionCancel_shouldNotReplayTheSavedMove_whenTheActorIsNotSpawned() {
            clickMoveDuringSwing();
            when(player.isAttackingNow()).thenReturn(false);
            when(player.isSpawned()).thenReturn(false);

            WorldLoopExtension.runInPass(ai::notifyActionCancel);

            verify(player, never()).moveToLocation(anyInt(), anyInt(), anyInt(), anyInt());
            assertThat(ai.getNextIntention()).isNull();
        }

        @Test
        void notifyActionCancel_shouldAnswerActionFailed_whenMovementIsDisabled() {
            clickMoveDuringSwing();
            when(player.isAttackingNow()).thenReturn(false);
            when(player.isMovementDisabled()).thenReturn(true);

            WorldLoopExtension.runInPass(ai::notifyActionCancel);

            verify(player, never()).moveToLocation(anyInt(), anyInt(), anyInt(), anyInt());
            verify(player, times(2)).tell(ActionCancelled.INSTANCE);
            assertThat(ai.getNextIntention()).isNull();
        }

        @Test
        void notifyActionCancel_shouldDropTheSavedIntention_whenItIsNotAMove() {
            ai.intention = Intention.ATTACK;
            WorldLoopExtension.runInPass(() -> ai.setIntentionCast(mock(Skill.class), null));
            assertThat(ai.getNextIntention()).isEqualTo(Intention.ATTACK);

            WorldLoopExtension.runInPass(ai::notifyActionCancel);

            assertThat(ai.getNextIntention()).isNull();
            verify(player, never()).moveToLocation(anyInt(), anyInt(), anyInt(), anyInt());
        }
    }

    /** An item skill with a cast time, beside whatever else the player does. */
    @Nested
    class SideCast {
        private final Creature target = mock(Creature.class);

        @BeforeEach
        void attackDuringASideCast() {
            when(player.isCastingSimultaneouslyNow()).thenReturn(true);
            when(player.getTemplate()).thenReturn(mock(PlayerTemplate.class));
            when(player.isInsideRadius2D(any(ILocational.class), anyInt())).thenReturn(true);
            ai.intention = Intention.ATTACK;
            ai.setAttackTarget(target);
        }

        @Test
        void notifyActionReadyToAct_shouldGoOnAttacking() {
            WorldLoopExtension.runInPass(ai::notifyActionReadyToAct);

            verify(player).doAttack(target);
        }

        @Test
        void notifyActionReadyToAct_shouldNotAttack_duringAMainCast() {
            when(player.isCastingNow()).thenReturn(true);

            WorldLoopExtension.runInPass(ai::notifyActionReadyToAct);

            verify(player, never()).doAttack(any());
        }

        @Test
        void notifyActionArrived_shouldAttackTheTargetItWalkedTo() {
            WorldLoopExtension.runInPass(ai::notifyActionArrived);

            verify(player).doAttack(target);
        }

        @Test
        void notifyActionArrived_shouldGoOnRoundTheNextCorner() {
            when(player.moveToNextRoutePoint()).thenReturn(true);

            WorldLoopExtension.runInPass(ai::notifyActionArrived);

            verify(player).moveToNextRoutePoint();
            verify(player, never()).doAttack(any());
        }
    }

    /** With a weapon that reaches 40. */
    @Nested
    class Pursuit {
        private final Creature target = mock(Creature.class);
        private int distance;

        @BeforeEach
        void runsAfterTheTarget() {
            when(player.getTemplate()).thenReturn(mock(PlayerTemplate.class));
            when(player.getPhysicalAttackRange()).thenReturn(40);
            when(player.isInsideRadius2D(any(ILocational.class), anyInt()))
                    .thenAnswer(call -> distance <= call.<Integer>getArgument(1));
            when(target.isCreature()).thenReturn(true);
            when(target.asCreature()).thenReturn(target);
            when(target.getTemplate()).thenReturn(mock(CreatureTemplate.class));
            when(CreatureFollowTaskManager.getInstance().isFollowing(player)).thenReturn(true);
            ReflectionTestUtils.setField(ai, "followTarget", target);
            ai.intention = Intention.ATTACK;
            ai.setAttackTarget(target);
        }

        @ParameterizedTest(name = "{0} away, the target runs {1}: strikes {2}")
        @CsvSource({"41,false,false", "40,false,true", "140,true,true", "141,true,false"})
        void notifyActionArrived_shouldStrikeFromAfar_onlyATargetThatRuns(int away, boolean runs, boolean strikes) {
            distance = away;
            when(target.isMoving()).thenReturn(runs);

            WorldLoopExtension.runInPass(ai::notifyActionArrived);

            verify(player, times(strikes ? 1 : 0)).doAttack(target);
        }

        /** On a pedestal, or in a cell no way leads to; somebody rooted has not tried. */
        @ParameterizedTest(name = "{0} away, rooted {1}: strikes {2}")
        @CsvSource({"140,false,true", "141,false,false", "140,true,false"})
        void notifyNoNearer_shouldStrikeFromAfar_whereNoWayLeadsOn(int away, boolean rooted, boolean strikes) {
            distance = away;
            when(player.isMovementDisabled()).thenReturn(rooted);

            WorldLoopExtension.runInPass(ai::notifyActionArrived);
            verify(player, never()).doAttack(any());

            WorldLoopExtension.runInPass(ai::notifyNoNearer);

            verify(player, times(strikes ? 1 : 0)).doAttack(target);
        }

        @Test
        void notifyActionArrived_shouldWalkUpToATarget_thatStopsHalfway() {
            distance = 200;
            when(target.isMoving()).thenReturn(true);
            WorldLoopExtension.runInPass(ai::notifyActionArrived);
            distance = 120;
            when(target.isMoving()).thenReturn(false);
            WorldLoopExtension.runInPass(ai::notifyActionArrived);
            verify(player, never()).doAttack(any());

            distance = 38;
            WorldLoopExtension.runInPass(ai::notifyActionArrived);

            verify(player).doAttack(target);
        }
    }

    /** The end of a cast is told a moment later, and the end of a swing may come before that. */
    @Test
    void notifyActionReadyToAct_shouldNotCastASecondTime_forOneIntention() {
        final Skill skill = mock(Skill.class);
        when(player.asCreature()).thenReturn(player);
        when(player.getTemplate()).thenReturn(mock(PlayerTemplate.class));
        when(player.isInsideRadius2D(any(ILocational.class), anyInt())).thenReturn(true);

        WorldLoopExtension.runInPass(() -> {
            ai.setIntentionCast(skill, player);
            ai.notifyActionReadyToAct();
        });
        verify(player).doCast(skill);

        WorldLoopExtension.runInPass(() -> ai.setIntentionCast(skill, player));
        verify(player, times(2)).doCast(skill);
    }

    /** Whom a skill on oneself asks for as the selected target is still selected when the cast begins. */
    @Test
    void thinkCast_shouldLeaveTheSelection_forASkillOnOneself() {
        final Skill skill = mock(Skill.class);
        when(skill.getTargetType()).thenReturn(TargetType.SELF);
        when(player.asCreature()).thenReturn(player);
        when(player.getTemplate()).thenReturn(mock(PlayerTemplate.class));
        when(player.isInsideRadius2D(any(ILocational.class), anyInt())).thenReturn(true);
        when(player.getTarget()).thenReturn(mock(Creature.class));

        WorldLoopExtension.runInPass(() -> ai.setIntentionCast(skill, player));

        verify(player).doCast(skill);
        verify(player, never()).setTarget(any());
    }

    /** On the way to the target the conditions may have changed; nobody would begin the cast a second time. */
    @Test
    void doCast_shouldEndTheIntention_whenTheConditionsNoLongerHold() {
        final Skill skill = mock(Skill.class);
        when(player.getAI()).thenReturn(ai);
        when(player.asCreature()).thenReturn(player);
        when(player.getTemplate()).thenReturn(mock(PlayerTemplate.class));
        when(player.isInsideRadius2D(any(ILocational.class), anyInt())).thenReturn(true);
        when(player.isOutOfControl()).thenReturn(true);
        doCallRealMethod().when(player).doCast(skill);

        WorldLoopExtension.runInPass(() -> {
            PressedSkills.use(player, skill, false, false);
            ai.setIntentionCast(skill, player);
        });

        assertThat(ai.getIntention()).isNotEqualTo(Intention.CAST);
        assertThat(ai.isAboutToCast()).isFalse();
    }
}
