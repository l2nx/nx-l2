/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clan.ClanMemberPairs;
import app.l2nx.highfive.clan.ClanWindows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ChangeSponsorHandler implements ContextCommandHandler<Player, ChangeSponsor> {
    private final ClanMemberPairs pairs;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ChangeSponsor command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.CLAN_ACTION)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        final Clan clan = player.getClan();
        if (clan == null) {
            return;
        }
        final ClanMember first = clan.getClanMember(command.memberName());
        final ClanMember second = clan.getClanMember(command.otherName());
        if ((first == null) || (second == null) || (isInTheAcademy(first) == isInTheAcademy(second))) {
            return;
        }
        final ClanMember apprentice = isInTheAcademy(first) ? first : second;
        final ClanMember sponsor = apprentice == first ? second : first;
        if (!mayChange(player, clan, apprentice, sponsor, command.linked())) {
            return;
        }
        pairs.change(apprentice, sponsor, () -> {
            if (!mayChange(player, clan, apprentice, sponsor, command.linked())) {
                return false;
            }
            if (command.linked()) {
                ClanMember.link(apprentice, sponsor);
            } else {
                ClanMember.unlink(apprentice, sponsor);
            }
            tellChanged(player, apprentice, sponsor, command.linked());
            return true;
        });
    }

    /** Asked again when the two can be stored: any of the three may have left or lost the right, or a link may be there. */
    private static boolean mayChange(
            Player player, Clan clan, ClanMember apprentice, ClanMember sponsor, boolean linked) {
        if ((player.getClan() != clan)
                || (clan.getClanMember(apprentice.getObjectId()) != apprentice)
                || (clan.getClanMember(sponsor.getObjectId()) != sponsor)) {
            return false;
        }
        if (!player.hasAccess(ClanAccess.DISMISS_MENTEE)) {
            player.tell(MessageKey.YOU_DO_NOT_HAVE_THE_RIGHT_TO_DISMISS_AN_APPRENTICE);
            return false;
        }
        if (!linked) {
            return apprentice.getSponsor() == sponsor.getObjectId();
        }
        if ((apprentice.getSponsor() != 0) || (sponsor.getApprentice() != 0)) {
            player.tell(ServerText.REMOVE_CONNECTIONS_FIRST);
            return false;
        }
        return true;
    }

    private static void tellChanged(Player player, ClanMember apprentice, ClanMember sponsor, boolean linked) {
        // The window of the clan marks who has a sponsor.
        ClanWindows.tellMemberChanged(apprentice);
        final MessageShown message = MessageShown.builder(
                        linked
                                ? MessageKey.S2_HAS_BEEN_DESIGNATED_AS_THE_APPRENTICE_OF_CLAN_MEMBER_S1
                                : MessageKey.S2_CLAN_MEMBER_C1_S_APPRENTICE_HAS_BEEN_REMOVED)
                .text(sponsor.getName())
                .text(apprentice.getName())
                .build();
        Stream.of(player, sponsor.getPlayer(), apprentice.getPlayer())
                .filter(Objects::nonNull)
                .distinct()
                .forEach(told -> told.tell(message));
    }

    private static boolean isInTheAcademy(ClanMember member) {
        return member.getPledgeType() == Clan.SUBUNIT_ACADEMY;
    }
}
