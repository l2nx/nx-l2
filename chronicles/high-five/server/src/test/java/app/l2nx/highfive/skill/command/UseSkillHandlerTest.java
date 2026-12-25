/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.karma.KarmaSettings;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.skill.CastPoint;
import app.l2nx.highfive.world.casting.PressedSkills;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.KARMA")
class UseSkillHandlerTest {
    private static final int SKILL_ID = 1419;

    private final Player player = mock(Player.class);
    private final Skill skill = mock(Skill.class);
    private MockedStatic<Geo> geo;

    @BeforeEach
    void setUp() {
        when(player.getKnownSkill(SKILL_ID)).thenReturn(skill);
        when(skill.getTargetType()).thenReturn(TargetType.GROUND);
        geo = mockStatic(Geo.class);
    }

    @AfterEach
    void tearDown() {
        geo.close();
    }

    @Test
    void handle_shouldLeaveThePointOfTheCastUnderWay() {
        when(player.isCastingNow()).thenReturn(true);

        send(100, 200, 0);

        verify(player).useMagic(skill, false, false);
        assertThat(WorldLoopExtension.<Location>callInPass(() -> PressedSkills.point(player)))
                .isNull();
    }

    @Test
    void handle_shouldRefuseAPointOffTheMap() {
        send(100, 200, 2_000_000_000);

        verify(player, never()).useMagic(any(), anyBoolean(), anyBoolean());
    }

    @Test
    void handle_shouldRefuseASkillThatIsNotCastOnTheGround() {
        when(skill.getTargetType()).thenReturn(TargetType.ONE);

        send(100, 200, 0);

        verify(player, never()).useMagic(any(), anyBoolean(), anyBoolean());
    }

    @Test
    void handle_shouldRefuseASkillOfTheClass_whenThePlayerIsTransformed() {
        WorldLoopExtension.runInPass(() -> Shapes.set(player, mock(Transform.class)));

        send(100, 200, 0);

        verify(player, never()).useMagic(any(), anyBoolean(), anyBoolean());
    }

    @Test
    void handle_shouldStopTheWalk_forABuffOfOneself() {
        final CreatureAI ai = mock(CreatureAI.class);
        when(player.getAI()).thenReturn(ai);
        when(skill.isContinuous()).thenReturn(true);
        when(skill.getTargetType()).thenReturn(TargetType.SELF);

        WorldLoopExtension.runInPass(
                () -> new UseSkillHandler().handle(player, new UseSkill(SKILL_ID, null, false, false)));

        verify(ai).setIntentionMoveTo(player.getLocation());
        verify(player).useMagic(skill, false, false);
    }

    @Test
    void handle_shouldRefuseASkillThePlayerHasNot() {
        WorldLoopExtension.runInPass(() -> new UseSkillHandler().handle(player, new UseSkill(7, null, false, false)));

        verify(player).tell(ActionCancelled.INSTANCE);
        verify(player, never()).useMagic(any(), anyBoolean(), anyBoolean());
    }

    @Test
    void handle_shouldAnswerARiderWhoPressesAToggle() {
        when(skill.isToggle()).thenReturn(true);
        when(player.isMounted()).thenReturn(true);

        WorldLoopExtension.runInPass(
                () -> new UseSkillHandler().handle(player, new UseSkill(SKILL_ID, null, false, false)));

        verify(player).tell(ActionCancelled.INSTANCE);
        verify(player, never()).useMagic(any(), anyBoolean(), anyBoolean());
    }

    @Test
    void handle_shouldAnswerAPlayerWithKarmaWhoMayNotTeleport() {
        final ChangedSetting<KarmaSettings> allowed = ChangedSetting.of(GameSettings.KARMA, "teleports=false");
        try {
            WorldLoopExtension.runInPass(() -> Karma.set(player, 1));
            when(skill.hasEffectType(EffectType.TELEPORT)).thenReturn(true);

            WorldLoopExtension.runInPass(
                    () -> new UseSkillHandler().handle(player, new UseSkill(SKILL_ID, null, false, false)));
        } finally {
            allowed.close();
        }

        verify(player).tell(ActionCancelled.INSTANCE);
        verify(player, never()).useMagic(any(), anyBoolean(), anyBoolean());
    }

    private void send(int x, int y, int z) {
        WorldLoopExtension.runInPass(() ->
                new UseSkillHandler().handle(player, new UseSkill(SKILL_ID, new CastPoint(x, y, z), false, false)));
    }
}
