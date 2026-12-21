/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.HtmlUtil;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PageActionsTest {
    private static final int REFUSED = -1;
    private static final String FORGED = "Script AnyScript anyEvent";

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);

    @BeforeEach
    void playerWithNoPages() throws ReflectiveOperationException {
        final List<?>[] caches = new List<?>[HtmlActionScope.values().length];
        Arrays.setAll(caches, _ -> new ArrayList<String>());
        install("htmlActionCaches", caches);
        install("htmlActionOriginObjectIds", new int[HtmlActionScope.values().length]);
        doReturn(mock(ClientPort.class)).when(player).getPort();
        doNothing().when(player).sendPacket(any(ServerPacket.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"=\"bypass $\"", "=\"bypass -h $\"", "=\"bypass \""})
    void aPage_shouldAdmitNoCommand_whenItsActionNamesNone(String action) {
        final int actual = WorldLoopExtension.callInPass(() -> {
            HtmlUtil.sendCBHtml(player, "<html><body>" + action + "</body></html>");
            return player.validateHtmlAction(FORGED);
        });

        assertThat(actual).isEqualTo(REFUSED);
    }

    @ParameterizedTest
    @ValueSource(strings = {"=\"bypass Script $\"", "<a action=\"bypass -h Script $x\">Look</a>"})
    void playerText_shouldAddNoActionToThePage(String written) {
        final int actual = WorldLoopExtension.callInPass(() -> {
            HtmlUtil.sendCBHtml(player, "<html><body>" + HtmlUtil.playerText(written) + "</body></html>");
            return player.validateHtmlAction(FORGED);
        });

        assertThat(actual).isEqualTo(REFUSED);
    }

    // The lower case of the capital I with a dot is two characters.
    @Test
    void aPage_shouldOfferItsAction_whenANameBeforeItGrowsInLowerCase() {
        final int actual = WorldLoopExtension.callInPass(() -> {
            HtmlUtil.sendCBHtml(
                    player, "<html><body>\u0130\u0130 <a action=\"bypass " + FORGED + "\">Go</a></body></html>");
            return player.validateHtmlAction(FORGED);
        });

        assertThat(actual).isZero();
    }

    @Test
    void replace_shouldPutTheTextInAsItIs_whenItHoldsReplacementSyntax() {
        final HtmlDialog dialog = new HtmlDialog("%text%");

        dialog.replace("%text%", "5$1 back\\slash\\");

        assertThat(dialog.shown().html()).contains("5$1 back\\slash\\");
    }

    private void install(String name, Object value) throws ReflectiveOperationException {
        final Field field = Player.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(player, value);
    }
}
