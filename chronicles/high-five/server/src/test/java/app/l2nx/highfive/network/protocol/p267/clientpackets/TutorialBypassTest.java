/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlActionScope;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.view.TutorialClosed;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The tutorial quest stands for every script behind the two packets: it hears a bypass no handler takes. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TutorialBypassTest {
    private static final String BYPASS = "Script ClassMaster setnoble";
    private static final String PAGE = "<a action=\"bypass -h " + BYPASS + "\">Noble</a>";
    private static final String LINK = "tutorial_page_7";
    private static final String LINK_PAGE = "<a action=\"link " + LINK + "\">Next</a>";

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);
    private final GameClient client = mock(GameClient.class);
    private final FloodProtectors flood = mock(FloodProtectors.class);
    private final ClientPort port = mock(ClientPort.class);
    private final Quest scripts = mock(Quest.class);

    @BeforeEach
    void playerWithTheTutorialQuest() {
        final List<?>[] caches = new List<?>[HtmlActionScope.values().length];
        Arrays.setAll(caches, _ -> new ArrayList<String>());
        install("htmlActionCaches", caches);
        install("htmlActionOriginObjectIds", new int[HtmlActionScope.values().length]);
        final QuestState tutorial = mock(QuestState.class);
        when(tutorial.getQuest()).thenReturn(scripts);
        doReturn(tutorial).when(player).getQuestState("Q00255_Tutorial");
        doReturn(port).when(player).getPort();
        doReturn(false).when(player).hasListener(any(EventType.class));
        when(flood.canUseServerBypass()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(flood);
        when(client.getPlayer()).thenReturn(player);
    }

    @Nested
    class PassCommand {
        @Test
        void run_shouldNotReachTheScripts_whenOnlyAnNpcDialogOfferedTheBypass() {
            WorldLoopExtension.runInPass(() -> {
                player.showHtml(new HtmlDialog(7, PAGE));
                pass(BYPASS);
            });

            verify(scripts, never()).notifyEvent(any(), any(), any());
        }

        @Test
        void run_shouldNotReachTheScripts_whenTheClientFloods() {
            when(flood.canUseServerBypass()).thenReturn(false);

            WorldLoopExtension.runInPass(() -> {
                player.showHtml(HtmlDialog.tutorial(PAGE));
                pass(BYPASS);
            });

            verify(scripts, never()).notifyEvent(any(), any(), any());
        }

        @Test
        void run_shouldReachTheScripts_whenTheTutorialPageOfferedTheBypass() {
            WorldLoopExtension.runInPass(() -> {
                player.showHtml(HtmlDialog.tutorial(PAGE));
                pass(BYPASS);
            });

            verify(scripts).notifyEvent("TC:" + BYPASS, null, player);
        }
    }

    @Nested
    class Link {
        @Test
        void run_shouldNotReachTheScripts_whenOnlyAnNpcDialogOfferedTheLink() {
            WorldLoopExtension.runInPass(() -> {
                player.showHtml(new HtmlDialog(7, LINK_PAGE));
                link(LINK);
            });

            verify(scripts, never()).notifyEvent(any(), any(), any());
        }

        @Test
        void run_shouldNotReachTheScripts_whenTheClientFloods() {
            when(flood.canUseServerBypass()).thenReturn(false);

            WorldLoopExtension.runInPass(() -> {
                player.showHtml(HtmlDialog.tutorial(LINK_PAGE));
                link(LINK);
            });

            verify(scripts, never()).notifyEvent(any(), any(), any());
        }

        @Test
        void run_shouldReachTheScripts_whenTheTutorialPageOfferedTheLink() {
            WorldLoopExtension.runInPass(() -> {
                player.showHtml(HtmlDialog.tutorial(LINK_PAGE));
                link(LINK);
            });

            verify(scripts).notifyEvent("TL:" + LINK, null, player);
        }

        @Test
        void run_shouldOnlyCloseTheWindow_whenItsButtonIsClicked() {
            WorldLoopExtension.runInPass(() -> link("close"));

            verify(port).emit(TutorialClosed.INSTANCE);
            verify(scripts, never()).notifyEvent(any(), any(), any());
        }
    }

    private void pass(String bypass) {
        run(new RequestTutorialPassCmdToServer(), bypass);
    }

    private void link(String bypass) {
        run(new RequestTutorialLinkHtml(), bypass);
    }

    private void run(ClientPacket packet, String bypass) {
        final ByteBuf frame = Unpooled.buffer();
        frame.writeCharSequence(bypass, StandardCharsets.UTF_16LE);
        frame.writeShortLE(0);
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }

    private void install(String name, Object value) {
        try {
            final Field field = Player.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(player, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
