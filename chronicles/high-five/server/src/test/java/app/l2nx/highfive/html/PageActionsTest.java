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
import app.l2nx.highfive.html.DialogWindows.FollowedLink;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.HtmlUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PageActionsTest {
    private static final String FORGED = "Script AnyScript anyEvent";

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);

    @BeforeEach
    void playerWithNoPages() {
        doReturn(mock(ClientPort.class)).when(player).getPort();
        doNothing().when(player).sendPacket(any(ServerPacket.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"=\"bypass $\"", "=\"bypass -h $\"", "=\"bypass \""})
    void aPage_shouldAdmitNoCommand_whenItsActionNamesNone(String action) {
        final FollowedLink actual = WorldLoopExtension.callInPass(() -> {
            HtmlUtil.sendCBHtml(player, "<html><body>" + action + "</body></html>");
            return DialogWindows.follow(player, FORGED);
        });

        assertThat(actual).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"=\"bypass Script $\"", "<a action=\"bypass -h Script $x\">Look</a>"})
    void playerText_shouldAddNoActionToThePage(String written) {
        final FollowedLink actual = WorldLoopExtension.callInPass(() -> {
            HtmlUtil.sendCBHtml(player, "<html><body>" + HtmlUtil.playerText(written) + "</body></html>");
            return DialogWindows.follow(player, FORGED);
        });

        assertThat(actual).isNull();
    }

    @Test
    void playerText_shouldNotTurnAWordOfAFormIntoAnInput() {
        WorldLoopExtension.runInPass(() -> {
            HtmlUtil.sendCBHtml(
                    player,
                    "<html><body>" + HtmlUtil.playerText("var=Notice for all ")
                            + "<MultiEdit var =\"Content\" width=610><button action=\"Write Notice Set _ Content"
                            + " Content Content\"></body></html>");

            assertThat(DialogWindows.admitsForm(player, "Notice", "Set", "_", "a", "b", "c"))
                    .isTrue();
            assertThat(DialogWindows.admitsForm(player, "Other", "Set", "_", "a", "b", "c"))
                    .isFalse();
        });
    }

    // The lower case of the capital I with a dot is two characters.
    @Test
    void aPage_shouldOfferItsAction_whenANameBeforeItGrowsInLowerCase() {
        final FollowedLink actual = WorldLoopExtension.callInPass(() -> {
            HtmlUtil.sendCBHtml(
                    player, "<html><body>\u0130\u0130 <a action=\"bypass " + FORGED + "\">Go</a></body></html>");
            return DialogWindows.follow(player, FORGED);
        });

        assertThat(actual).isNotNull();
    }

    @Test
    void aPage_shouldTakeTheInputApart_whenThePlayerTypesIntoItsLink() {
        final FollowedLink actual = WorldLoopExtension.callInPass(() -> {
            player.showHtml(new HtmlDialog(7, "<a action=\"bypass -h Script Vault withdraw $amount\">Take</a>"));
            return DialogWindows.follow(player, "Script Vault withdraw -5");
        });

        assertThat(actual)
                .isEqualTo(FollowedLink.builder()
                        .action(DialogAction.ScriptEvent.builder()
                                .script("Vault")
                                .event("withdraw")
                                .build())
                        .input("-5")
                        .npcHandle(7)
                        .npcId(0)
                        .build());
    }

    @Test
    void aPage_shouldRefuseInputThatLengthensTheLastFixedWord() {
        final FollowedLink actual = WorldLoopExtension.callInPass(() -> {
            HtmlUtil.sendCBHtml(player, "<button action=\"bypass _bbs_search_drop 57 1 $order\">");
            return DialogWindows.follow(player, "_bbs_search_drop 57 1234");
        });

        assertThat(actual).isNull();
    }

    @Test
    void aPage_shouldBeCut_whenItsReplacementsMakeItLongerThanTheClientTakes() {
        final HtmlDialog dialog = new HtmlDialog("%list%<a action=\"bypass Chat 1\">");
        dialog.replace("%list%", "x".repeat(17_200));

        final FollowedLink actual = WorldLoopExtension.callInPass(() -> {
            player.showHtml(dialog);
            return DialogWindows.follow(player, "Chat 1");
        });

        assertThat(actual).isNull();
        assertThat(dialog.shown().html()).hasSize(17_200);
    }

    @ParameterizedTest(name = "{0}: [{1}]")
    @CsvSource(
            ignoreLeadingAndTrailingWhitespace = false,
            value = {
                "admin_set_mod Rate=$qbox,admin_set_mod Rate=5",
                "admin_kick $qbox,admin_kick Bob 3",
                "admin_kick $qbox,admin_kick ",
                "admin_kick $qbox,admin_kick"
            })
    void aPage_shouldKeepAnAdminCommandAsTheClientSentIt(String offered, String sent) {
        final FollowedLink actual = WorldLoopExtension.callInPass(() -> {
            player.showHtml(new HtmlDialog("<a action=\"bypass " + offered + "\">"));
            return DialogWindows.follow(player, sent);
        });

        assertThat(actual.action()).isEqualTo(new DialogAction.AdminCommand(sent));
    }

    @Test
    void replace_shouldPutTheTextInAsItIs_whenItHoldsReplacementSyntax() {
        final HtmlDialog dialog = new HtmlDialog("%text%");

        dialog.replace("%text%", "5$1 back\\slash\\");

        assertThat(dialog.shown().html()).contains("5$1 back\\slash\\");
    }
}
