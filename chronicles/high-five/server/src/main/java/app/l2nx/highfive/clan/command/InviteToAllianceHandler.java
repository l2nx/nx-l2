/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clan.AllianceInvitation;
import app.l2nx.highfive.clan.Alliances;
import app.l2nx.highfive.clan.view.AllianceInvited;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class InviteToAllianceHandler implements ContextCommandHandler<Player, InviteToAlliance> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, InviteToAlliance command) {
        final Player target = World.getPlayer(command.targetHandle());
        if (target == null) {
            player.tell(MessageKey.YOU_HAVE_INVITED_THE_WRONG_TARGET);
            return;
        }
        if (!Alliances.mayInvite(player, target) || !PlayerRequests.ask(player, target, new AllianceInvitation())) {
            return;
        }
        final String alliance = player.getClan().getAllyName();
        target.tell(MessageShown.builder(MessageKey.S1_LEADER_S2_HAS_REQUESTED_AN_ALLIANCE)
                .text(alliance)
                .text(player.getName())
                .build());
        target.tell(new AllianceInvited(player.getObjectId(), player.getName(), alliance));
    }
}
