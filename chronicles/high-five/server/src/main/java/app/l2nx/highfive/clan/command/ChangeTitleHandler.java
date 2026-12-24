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
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ChangeTitleHandler implements ContextCommandHandler<Player, ChangeTitle> {
    private static final int LEAST_LEVEL = 3;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ChangeTitle command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TITLE)) {
            return;
        }
        // A noble needs no clan for their own.
        if (Ranks.isNoble(player) && command.memberName().equalsIgnoreCase(player.getName())) {
            change(player, command.title());
            return;
        }
        if (!player.hasAccess(ClanAccess.ASSIGN_TITLE)) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }
        final Clan clan = player.getClan();
        if (clan.getLevel() < LEAST_LEVEL) {
            player.tell(MessageKey.A_PLAYER_CAN_ONLY_BE_GRANTED_A_TITLE_IF_THE_CLAN_IS_LEVEL_3_OR_ABOVE);
            return;
        }
        final ClanMember member = clan.getClanMember(command.memberName());
        if (member == null) {
            player.tell(MessageKey.THE_TARGET_MUST_BE_A_CLAN_MEMBER);
        } else if (member.getPlayer() == null) {
            player.tell(MessageKey.PLAYER_NOT_ONLINE);
        } else {
            change(member.getPlayer(), command.title());
        }
    }

    private static void change(Player player, String title) {
        player.setTitle(title);
        player.tell(MessageKey.YOUR_TITLE_HAS_BEEN_CHANGED);
        player.broadcastTitleInfo();
    }
}
