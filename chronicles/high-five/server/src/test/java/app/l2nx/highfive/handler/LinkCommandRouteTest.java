/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CaptchaManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerBypass;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LinkCommandRouteTest {
    private final LinkCommandRoute route = new LinkCommandRoute();

    private final Player player = mock(Player.class);

    @ParameterizedTest(name = "{0}")
    @ValueSource(
            strings = {
                "_bbsloc;5",
                "_bbsteleport;Giran",
                "_match?class=x&page=1",
                "item_268435456_Script Q00464_Oath",
                "admin_kill"
            })
    void followBuiltByClient_shouldLeaveAnyOtherLinkToThePages(String link) {
        assertThat(route.followBuiltByClient(player, link)).isFalse();
    }

    static Stream<Arguments> buttons() {
        return Stream.concat(
                CommunityBoardHandler.TABS.stream().map(tab -> Arguments.of(tab, tab)),
                Stream.of(
                        Arguments.of("_bbslink", "_bbslink"),
                        Arguments.of("_maillist_0_1_0_", "_maillist"),
                        Arguments.of("_friendlist_0_", "_friendlist")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("buttons")
    void followBuiltByClient_shouldOpenTheBoardOfEveryButton(String sent, String board) {
        final CommunityBoardHandler boards = mock(CommunityBoardHandler.class);
        try (MockedStatic<CommunityBoardHandler> handlers = mockStatic(CommunityBoardHandler.class)) {
            handlers.when(CommunityBoardHandler::getInstance).thenReturn(boards);

            assertThat(route.followBuiltByClient(player, sent)).isTrue();
        }

        verify(boards).handleParseCommand(board, player);
    }

    @Test
    void followBuiltByClient_shouldEndTheCommand_whenItsHandlerFails() {
        final CommunityBoardHandler boards = mock(CommunityBoardHandler.class);
        doThrow(new IllegalStateException()).when(boards).handleParseCommand("_bbshome", player);
        try (MockedStatic<CommunityBoardHandler> handlers = mockStatic(CommunityBoardHandler.class)) {
            handlers.when(CommunityBoardHandler::getInstance).thenReturn(boards);

            assertThat(route.followBuiltByClient(player, "_bbshome")).isTrue();
        }
    }

    @Test
    void followBuiltByClient_shouldCountTheArenasFromZero() {
        final IBypassHandler arenas = mock(IBypassHandler.class);
        final BypassHandler registry = mock(BypassHandler.class);
        when(registry.getHandler("arenachange")).thenReturn(arenas);
        try (MockedStatic<BypassHandler> handlers = mockStatic(BypassHandler.class)) {
            handlers.when(BypassHandler::getInstance).thenReturn(registry);

            route.followBuiltByClient(player, "_olympiad?command=move_op_field&field=3");
        }

        verify(arenas).onCommand("arenachange 2", player, null);
    }

    @Test
    void followBuiltByClient_shouldTakeAnEmptyCaptchaFieldForAnAnswer() {
        final CaptchaManager captcha = mock(CaptchaManager.class);
        try (MockedStatic<CaptchaManager> managers = mockStatic(CaptchaManager.class)) {
            managers.when(CaptchaManager::getInstance).thenReturn(captcha);

            route.followBuiltByClient(player, "report_ ");
        }

        verify(captcha).answer(player, null);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"link tutorial_page_7, TL:tutorial_page_7", "Script ClassMaster 1, TC:Script ClassMaster 1"})
    void followTutorial_shouldTellTheTutorialWhatWasClicked(String link, String event) {
        final Quest scripts = mock(Quest.class);
        final QuestState tutorial = mock(QuestState.class);
        when(tutorial.getQuest()).thenReturn(scripts);
        when(player.getQuestState("Q00255_Tutorial")).thenReturn(tutorial);

        WorldLoopExtension.runInPass(() -> route.followTutorial(player, link));

        verify(scripts).notifyEvent(event, null, player);
    }

    @Test
    void followTutorial_shouldRunTheHandlerInsteadOfTheTutorial_whenOneKnowsTheCommand() {
        final IBypassHandler shop = mock(IBypassHandler.class);
        final BypassHandler registry = mock(BypassHandler.class);
        when(registry.getHandler("shop 1")).thenReturn(shop);
        try (MockedStatic<BypassHandler> handlers = mockStatic(BypassHandler.class)) {
            handlers.when(BypassHandler::getInstance).thenReturn(registry);

            WorldLoopExtension.runInPass(() -> route.followTutorial(player, "shop 1"));
        }

        verify(shop).onCommand("shop 1", player, null);
        verify(player, never()).getQuestState(any());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"Script ClassMaster 1, 1", "link tutorial_page_7, 0"})
    void followTutorial_shouldTellTheListenersOfACommandOnly(String link, int heard) {
        final EventDispatcher events = mock(EventDispatcher.class);
        when(events.hasListener(EventType.ON_PLAYER_BYPASS, player)).thenReturn(true);
        try (MockedStatic<EventDispatcher> dispatchers = mockStatic(EventDispatcher.class)) {
            dispatchers.when(EventDispatcher::getInstance).thenReturn(events);

            WorldLoopExtension.runInPass(() -> route.followTutorial(player, link));
        }

        verify(events, times(heard)).notifyEventAsync(any(OnPlayerBypass.class), eq(player));
    }
}
