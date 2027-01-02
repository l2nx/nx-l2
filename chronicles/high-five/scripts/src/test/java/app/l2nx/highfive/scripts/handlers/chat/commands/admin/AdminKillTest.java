/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.TerritoryWard;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminKillTest {
    private final Player admin = mock(Player.class);
    private final TerritoryWard ward = mock(TerritoryWard.class);

    private static Stream<Arguments> commands() {
        return Stream.of(true, false)
                .flatMap(hurt -> Stream.of(
                        Arguments.of("admin_kill", new AdminKill(), hurt),
                        Arguments.of("admin_kill_menu", new AdminMenu(), hurt)));
    }

    @ParameterizedTest(name = "{0}, the target lets itself be hurt: {2}")
    @MethodSource("commands")
    void kill_shouldStrike_orTellThatTheTargetRefusesTheBlow(
            String command, IAdminCommandHandler handler, boolean hurt) {
        when(ward.isCreature()).thenReturn(true);
        when(ward.asCreature()).thenReturn(ward);
        when(ward.canBeHurtBy(admin, false, null)).thenReturn(hurt);
        when(admin.getTarget()).thenReturn(ward);

        try (MockedStatic<AdminHtml> _ = mockStatic(AdminHtml.class)) {
            WorldLoopExtension.runInPass(() -> handler.onCommand(command, admin));
        }

        verify(ward, times(hurt ? 1 : 0)).reduceCurrentHp(anyDouble(), eq(admin), any());
        verify(admin, times(hurt ? 0 : 1)).sendSysMessage("You cannot hurt this target.");
    }

    @Test
    void killOfTheMenu_shouldNameTheMissingTarget_andShowTheMenuAgain() {
        try (MockedStatic<AdminHtml> pages = mockStatic(AdminHtml.class)) {
            WorldLoopExtension.runInPass(() -> new AdminMenu().onCommand("admin_kill_menu", admin));

            pages.verify(() -> AdminHtml.showAdminHtml(admin, "main_menu.htm"));
        }

        verify(admin).tell(MessageKey.INVALID_TARGET);
    }
}
