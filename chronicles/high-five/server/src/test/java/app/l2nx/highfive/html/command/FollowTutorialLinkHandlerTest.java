/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.TutorialLinkFollowed;
import app.l2nx.highfive.html.UntypedLinks;
import app.l2nx.highfive.html.view.TutorialClosed;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FollowTutorialLinkHandlerTest {
    private static final String BYPASS = "Script ClassMaster setnoble";
    private static final String LINK = "link tutorial_page_7";
    private static final String PAGE =
            "<a action=\"bypass -h " + BYPASS + "\">Noble</a><a action=\"" + LINK + "\">Next</a>";

    private final Player player = mock(Player.class);
    private final FloodProtectors flood = mock(FloodProtectors.class);
    private final ClientPort port = mock(ClientPort.class);
    private final UntypedLinks untyped = mock(UntypedLinks.class);
    private final FollowTutorialLinkHandler handler = new FollowTutorialLinkHandler(untyped);
    private final MockedStatic<DomainEvents> facts = mockStatic(DomainEvents.class);

    @BeforeEach
    void playerInTheWorld() {
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(flood);
        when(flood.admits(PacketLimit.FOLLOW_LINK)).thenReturn(true);
        when(player.getClient()).thenReturn(client);
        when(player.getPort()).thenReturn(port);
    }

    @AfterEach
    void close() {
        facts.close();
    }

    @ParameterizedTest
    @ValueSource(strings = {BYPASS, LINK})
    void handle_shouldTellTheScripts_whenTheTutorialPageOfferedIt(String link) {
        show(HtmlDialog.tutorial(PAGE));

        follow(link);

        verify(untyped).followTutorial(player, link);
        facts.verify(() -> DomainEvents.publish(new TutorialLinkFollowed(player, link)));
    }

    @ParameterizedTest
    @ValueSource(strings = {BYPASS, LINK})
    void handle_shouldDoNothing_whenOnlyAnNpcDialogOfferedTheLink(String link) {
        show(new HtmlDialog(7, PAGE));

        follow(link);

        verify(untyped, never()).followTutorial(any(), any());
        facts.verifyNoInteractions();
    }

    @ParameterizedTest
    @ValueSource(strings = {BYPASS, LINK})
    void handle_shouldDoNothing_whenTheClientFloods(String link) {
        when(flood.admits(PacketLimit.FOLLOW_LINK)).thenReturn(false);
        show(HtmlDialog.tutorial(PAGE));

        follow(link);

        verify(untyped, never()).followTutorial(any(), any());
        facts.verifyNoInteractions();
    }

    @Test
    void handle_shouldOnlyCloseTheWindow_whenItsButtonIsClicked() {
        follow("link close");

        verify(port).emit(TutorialClosed.INSTANCE);
        verify(untyped, never()).followTutorial(any(), any());
        facts.verifyNoInteractions();
    }

    private void show(HtmlDialog dialog) {
        WorldLoopExtension.runInPass(() -> DialogWindows.show(player, dialog));
    }

    private void follow(String link) {
        WorldLoopExtension.runInPass(() -> handler.handle(player, new FollowTutorialLink(link)));
    }
}
