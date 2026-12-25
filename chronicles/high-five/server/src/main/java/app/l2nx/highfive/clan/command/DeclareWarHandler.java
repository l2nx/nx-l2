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
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clan.ClanWars;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class DeclareWarHandler implements ContextCommandHandler<Player, DeclareWar> {
    private static final int LEAST_LEVEL = 3;
    private static final MessageKey TOO_SMALL = MessageKey
            .A_CLAN_WAR_CAN_ONLY_BE_DECLARED_IF_THE_CLAN_IS_LEVEL_3_OR_ABOVE_AND_THE_NUMBER_OF_CLAN_MEMBERS_IS_FIFTEEN_OR_GREATER;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, DeclareWar command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.CLAN_ACTION)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        final Clan clan = player.getClan();
        if (clan == null) {
            return;
        }
        final Clan enemy = ClanTable.getInstance().getClanByName(command.clanName());
        if (enemy == clan) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        final MessageShown refusal = refusal(player, clan, enemy);
        if (refusal != null) {
            player.tell(refusal);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        ClanWars.declare(clan, enemy);
    }

    /** @return {@code null} when nothing stands against the war */
    private static MessageShown refusal(Player player, Clan clan, Clan enemy) {
        if (!mayBeAtWar(clan)) {
            return MessageShown.of(TOO_SMALL);
        }
        if (!player.hasAccess(ClanAccess.WAR_DECLARATION)) {
            return MessageShown.of(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
        }
        if (enemy == null) {
            return MessageShown.of(MessageKey.A_CLAN_WAR_CANNOT_BE_DECLARED_AGAINST_A_CLAN_THAT_DOES_NOT_EXIST);
        }
        if ((clan.getAllyId() != 0) && (clan.getAllyId() == enemy.getAllyId())) {
            return MessageShown.of(MessageKey.A_DECLARATION_OF_CLAN_WAR_AGAINST_AN_ALLIED_CLAN_CAN_T_BE_MADE);
        }
        if (!mayBeAtWar(enemy)) {
            return MessageShown.of(TOO_SMALL);
        }
        return clan.isAtWarWith(enemy) || ClanWars.isTruceBetween(clan, enemy)
                ? MessageShown.builder(
                                MessageKey
                                        .YOU_HAVE_ALREADY_BEEN_AT_WAR_WITH_THE_S1_CLAN_5_DAYS_MUST_PASS_BEFORE_YOU_CAN_DECLARE_WAR_AGAIN)
                        .text(enemy.getName())
                        .build()
                : null;
    }

    private static boolean mayBeAtWar(Clan clan) {
        return (clan.getLevel() >= LEAST_LEVEL)
                && (clan.getMembersCount() >= GameSettings.CLAN.get().membersForWar());
    }
}
