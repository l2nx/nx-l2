/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.bypass.npc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.OlympiadManager;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import java.util.ArrayList;
import java.util.List;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class OlympiadManagerLinkTest {
    // The list of the buffs is static and keeps the first skill it has read.
    private static final Skill BUFF = mock(Skill.class);

    private final OlympiadManagerLink handler = new OlympiadManagerLink();
    private final Player player = mock(Player.class);
    private final OlympiadManager host = mock(OlympiadManager.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void bind() {
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(anyInt(), anyInt())).thenReturn(BUFF);
        final HtmCache pages = mock(HtmCache.class);
        when(pages.getHtm(any(), any())).thenAnswer(call -> "<html>" + call.getArgument(1) + "</html>");
        statics.add(mockStatic(Replication.class));
        final MockedStatic<SkillData> skillBridge = mockStatic(SkillData.class);
        statics.add(skillBridge);
        skillBridge.when(SkillData::getInstance).thenReturn(skills);
        final MockedStatic<HtmCache> pageBridge = mockStatic(HtmCache.class);
        statics.add(pageBridge);
        pageBridge.when(HtmCache::getInstance).thenReturn(pages);
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
    }

    private void takeABuffWith(int left) {
        WorldLoopExtension.runInPass(() -> {
            OlympiadMatches.enterArena(player, 0, 1, left);
            handler.onCommand("olybuff 0", player, host);
        });
    }

    @Nested
    class OlyBuff {
        @ParameterizedTest(name = "one of {0}: {1}")
        @CsvSource({"5, olympiad_5buffs.htm", "1, olympiad_nobuffs.htm"})
        void olyBuff_shouldShowWhatIsLeft(int left, String page) {
            takeABuffWith(left);

            final ArgumentCaptor<HtmlDialog> shown = ArgumentCaptor.captor();
            verify(player).showHtml(shown.capture());
            assertThat(shown.getValue().getHtml()).contains(page);
            verify(BUFF).applyEffects(player, player);
        }

        @Test
        void olyBuff_shouldDoNothing_whenNoneIsLeft() {
            takeABuffWith(0);

            verify(player, never()).showHtml(any());
            verify(BUFF, never()).applyEffects(player, player);
        }
    }
}
