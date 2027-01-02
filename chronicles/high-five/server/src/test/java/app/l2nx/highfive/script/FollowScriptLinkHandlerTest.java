/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.FollowScriptLink;
import org.junit.jupiter.api.Test;

class FollowScriptLinkHandlerTest {
    private final Scripts scripts = mock(Scripts.class);
    private final FollowScriptLinkHandler handler = new FollowScriptLinkHandler(scripts);
    private final Player player = mock(Player.class);
    private final Npc npc = mock(Npc.class);

    @Test
    void follow_shouldClickInTheScript_whenItOwnsTheName() {
        when(scripts.owns("Vault")).thenReturn(true);

        handler.follow(player, npc, new FollowScriptLink("Vault", "open"), "5");

        verify(scripts).click("Vault", "open", player, npc, "5");
    }

    @Test
    void follow_shouldClickWithoutAnNpc_whenThePageHasNoNpc() {
        when(scripts.owns("Vault")).thenReturn(true);

        handler.follow(player, null, new FollowScriptLink("Vault", "open"), null);

        verify(scripts).click("Vault", "open", player);
    }

    @Test
    void follow_shouldDoNothing_whenNoScriptOwnsTheName() {
        handler.follow(player, npc, new FollowScriptLink("Vault", "open"), "5");
        handler.follow(player, null, new FollowScriptLink("Vault", "open"), null);

        verify(scripts, times(2)).owns("Vault");
        verifyNoMoreInteractions(scripts);
    }
}
