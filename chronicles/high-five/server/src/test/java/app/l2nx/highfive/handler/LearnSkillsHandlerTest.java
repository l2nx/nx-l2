/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Folk;
import app.l2nx.highfive.html.DialogAction.LearnSkills;
import app.l2nx.highfive.html.view.HtmlDialogShown;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig.ALT_GAME_SKILL_LEARN")
@ResourceLock(WorldLoopExtension.LOCK)
class LearnSkillsHandlerTest {
    private final Player player = mock(Player.class);
    private final Folk teacher = mock(Folk.class);
    private final boolean anyClass = PlayerConfig.ALT_GAME_SKILL_LEARN;

    @BeforeEach
    void playADuelist() {
        when(player.getPlayerClass()).thenReturn(PlayerClass.DUELIST);
    }

    @AfterEach
    void restore() {
        PlayerConfig.ALT_GAME_SKILL_LEARN = anyClass;
    }

    @ParameterizedTest(name = "any class allowed {0}: {1}")
    @CsvSource({"false, DUELIST", "true, ARCHMAGE"})
    void follow_shouldListThePickedClass_onlyWhenTheServerAllowsAnyClass(boolean allowed, PlayerClass expected) {
        PlayerConfig.ALT_GAME_SKILL_LEARN = allowed;
        try (MockedStatic<Folk> lists = mockStatic(Folk.class)) {
            new LearnSkillsHandler().follow(player, teacher, new LearnSkills(PlayerClass.ARCHMAGE), null);

            lists.verify(() -> Folk.showSkillList(player, teacher, expected));
        }
    }

    @Test
    void follow_shouldOfferTheClasses_whenThePlayerPickedNone() {
        PlayerConfig.ALT_GAME_SKILL_LEARN = true;
        when(teacher.getObjectId()).thenReturn(7);
        when(teacher.getClassesToTeach()).thenReturn(List.of(PlayerClass.DUELIST, PlayerClass.ARCHMAGE));
        final SkillTreeData skills = mock(SkillTreeData.class);
        when(skills.getAvailableSkills(player, PlayerClass.DUELIST, false, false))
                .thenReturn(List.of(mock(SkillLearn.class)));
        final ClientPort port = mock(ClientPort.class);
        when(player.getPort()).thenReturn(port);
        final ArgumentCaptor<HtmlDialogShown> page = ArgumentCaptor.forClass(HtmlDialogShown.class);
        try (MockedStatic<SkillTreeData> trees = mockStatic(SkillTreeData.class);
                MockedStatic<Folk> lists = mockStatic(Folk.class)) {
            trees.when(SkillTreeData::getInstance).thenReturn(skills);

            WorldLoopExtension.runInPass(
                    () -> new LearnSkillsHandler().follow(player, teacher, new LearnSkills(null), null));

            lists.verify(() -> Folk.showSkillList(any(), any(), any()), never());
        }

        verify(port).emit(page.capture());
        assertThat(page.getValue().html())
                .contains("bypass -h npc_7_SkillList " + PlayerClass.DUELIST.getId() + "\"")
                .doesNotContain("SkillList " + PlayerClass.ARCHMAGE.getId() + "\"");
    }
}
