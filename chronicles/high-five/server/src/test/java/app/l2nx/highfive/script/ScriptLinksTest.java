/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.communityboard.view.BoardShown;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.FollowScriptLink;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.DialogWindows.FollowedLink;
import app.l2nx.highfive.html.HtmlActionScope;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ScriptLinksTest {
    private static final int STEWARD = 35_100;

    private final List<String> typed = new ArrayList<>();
    private final Hall script = new Hall();
    private ScriptPlay play;
    private PlayerPlay links;
    private Player player;
    private Npc steward;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(script, "history.htm", "history-1.htm");
        links = new PlayerPlay(script);
        player = play.player();
        steward = play.npc(STEWARD);
    }

    @AfterEach
    void closePlay() {
        play.close();
    }

    @Test
    void input_shouldBeWhatThePlayerTyped_andNullForNothing() {
        links.click(player, steward, "deposit", "500");
        links.click(player, steward, "deposit", null);

        assertThat(typed).isEqualTo(Arrays.asList("500", null));
    }

    @Test
    void link_shouldAnswer_onAPageOfNoNpc() {
        play.write("welcome.html", "%title%: %rows%");

        links.click(player, "choose");

        assertThat(play.pagesOf(player)).containsExactly("&lt;Hall&gt;: first");
    }

    @Test
    void allPages_shouldOpenEachByTheLinkOfItsName() {
        links.click(player, steward, "history-1.htm", null);
        links.click(player, steward, "history.htm", null);
        links.click(player, steward, "history-2.htm", null);

        assertThat(play.pagesOf(player)).containsExactly("history-1.htm", "history.htm");
    }

    @Test
    void openFor_shouldShowAnotherPlayerAPageOfNoNpc() {
        final Player guest = play.player();
        script.guest = guest;
        when(player.getName()).thenReturn("Host");
        play.write("invitation.html", "%host% invites you");

        links.click(player, steward, "invite", null);
        links.click(player, "invite");

        assertThat(play.pagesOf(player)).isEmpty();
        final ArgumentCaptor<HtmlDialog> shown = ArgumentCaptor.captor();
        verify(guest, times(2)).showHtml(shown.capture());
        assertThat(shown.getAllValues())
                .extracting(HtmlDialog::getHtml, HtmlDialog::getNpcHandle)
                .containsOnly(tuple("<html><body>Host invites you</body></html>", 0));
    }

    @Test
    void link_shouldDoNothing_onThePageOfAnNpc() {
        links.click(player, steward, "choose", null);

        assertThat(play.pagesOf(player)).isEmpty();
    }

    @Test
    void linkOfAnNpc_shouldDoNothing_onAPageOfNoNpc() {
        links.click(player, "deposit");

        assertThat(typed).isEmpty();
    }

    @Test
    void eventsOf_shouldNameTheLinksOfNoNpcToo() {
        final Scripts scripts = ScriptPlay.scriptsWith(new ScriptGuard(new SimpleMeterRegistry()));

        WorldLoopExtension.runInPass(() -> {
            scripts.register(script, "", new ArrayList<>());

            assertThat(scripts.eventsOf("Hall"))
                    .containsExactlyInAnyOrder("deposit", "board", "choose", "invite", "history.htm", "history-1.htm");
        });
    }

    @Test
    void openOnBoard_shouldShowThePageOnTheBoard_withItsLinksAtTheNpc() {
        play.write("board.html", "%title% %rows%");

        links.click(player, steward, "board", null);

        verify(player)
                .tell(new BoardShown(
                        "<html><body>&lt;Hall&gt; <a action=\"bypass Script Hall next\">Next</a></body></html>", null));
        verify(player, never()).showHtml(any());
        final FollowedLink followed = WorldLoopExtension.callInPass(
                () -> DialogWindows.follow(player, HtmlActionScope.COMM_BOARD_HTML, "Script Hall next"));
        assertThat(followed.action())
                .isEqualTo(
                        FollowScriptLink.builder().script("Hall").event("next").build());
        assertThat(followed.npcHandle()).isEqualTo(steward.getObjectId());
    }

    @Test
    void link_shouldBeAMistake_whenItsTextHasAHandlerAlready() {
        final Scripts scripts = ScriptPlay.scriptsWith(new ScriptGuard(new SimpleMeterRegistry()));
        final List<String> mistakes = new ArrayList<>();
        final Script twice = on -> {
            on.link("choose", _ -> {});
            on.link("choose", _ -> {});
            on.npc(STEWARD).link("choose", _ -> {});
        };

        WorldLoopExtension.runInPass(() -> scripts.register(twice, "", mistakes));

        assertThat(mistakes).singleElement().asString().endsWith("two handlers for the link \"choose\" of no NPC");
    }

    private final class Hall implements Script {
        private Player guest;

        @Override
        public void register(ScriptRegistration on) {
            on.npc(STEWARD).allPages();
            on.npc(STEWARD)
                    .link(
                            "invite",
                            click -> click.openFor(
                                    guest,
                                    "invitation.html",
                                    Map.of("host", click.player().getName())));
            on.link(
                    "invite",
                    click -> click.openFor(
                            guest,
                            "invitation.html",
                            Map.of("host", click.player().getName())));
            on.npc(STEWARD).link("deposit", click -> typed.add(click.input()));
            on.npc(STEWARD)
                    .link(
                            "board",
                            click -> click.openOnBoard(
                                    "board.html",
                                    Map.of("title", "<Hall>"),
                                    Map.of("rows", "<a action=\"bypass Script Hall next\">Next</a>")));
            on.link(
                    "choose",
                    click -> click.open("welcome.html", Map.of("title", "<Hall>"), Map.of("rows", "<b>first</b>")));
        }
    }
}
