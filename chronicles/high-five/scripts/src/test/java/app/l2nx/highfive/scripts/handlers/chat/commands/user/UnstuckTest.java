/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ScriptText;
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
class UnstuckTest {
    private static final int UNSTUCK = 52;
    private static final int ESCAPE_IN_FIVE_MINUTES = 2_099;

    private final Player player = mock(Player.class);
    private final Skill escape = mock(Skill.class);

    @BeforeEach
    void setUp() {
        when(player.getAccessLevel()).thenReturn(mock(AccessLevel.class));
    }

    @Test
    void onCommand_shouldBeginTheEscape() {
        final boolean actual = unstuck();

        assertThat(actual).isTrue();
        verify(player).tell(MessageKey.YOU_ARE_STUCK_YOU_WILL_BE_TRANSPORTED_TO_THE_NEAREST_VILLAGE_IN_FIVE_MINUTES);
        verify(player).doCast(escape);
    }

    @Test
    void onCommand_shouldRefuse_inJail() {
        when(player.isJailed()).thenReturn(true);

        final boolean actual = unstuck();

        assertThat(actual).isFalse();
        verify(player).tell(ScriptText.UNSTUCK_IN_JAIL);
        verify(player, never()).doCast(any());
    }

    private boolean unstuck() {
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(ESCAPE_IN_FIVE_MINUTES, 1)).thenReturn(escape);
        return WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<SkillData> data = mockStatic(SkillData.class)) {
                data.when(SkillData::getInstance).thenReturn(skills);
                return new Unstuck().onCommand(UNSTUCK, player);
            }
        });
    }
}
