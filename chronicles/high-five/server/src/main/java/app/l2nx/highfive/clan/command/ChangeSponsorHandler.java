/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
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
import org.springframework.stereotype.Component;

@Component
class ChangeSponsorHandler implements ContextCommandHandler<Player, ChangeSponsor> {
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
        if (!player.hasAccess(ClanAccess.DISMISS_MENTEE)) {
            player.tell(MessageKey.YOU_DO_NOT_HAVE_THE_RIGHT_TO_DISMISS_AN_APPRENTICE);
            return;
        }
        final ClanMember first = clan.getClanMember(command.memberName());
        final ClanMember second = clan.getClanMember(command.otherName());
        if ((first == null) || (second == null) || (isInTheAcademy(first) == isInTheAcademy(second))) {
            return;
        }
        final ClanMember apprentice = isInTheAcademy(first) ? first : second;
        final ClanMember sponsor = apprentice == first ? second : first;
        if (command.linked()) {
            if ((apprentice.getSponsor() != 0) || (sponsor.getApprentice() != 0)) {
                player.tell(ServerText.REMOVE_CONNECTIONS_FIRST);
                return;
            }
            apprentice.setApprenticeAndSponsor(0, sponsor.getObjectId());
            sponsor.setApprenticeAndSponsor(apprentice.getObjectId(), 0);
        } else {
            if (apprentice.getSponsor() != sponsor.getObjectId()) {
                return;
            }
            apprentice.setApprenticeAndSponsor(0, 0);
            sponsor.setApprenticeAndSponsor(0, 0);
        }
        // The window of the clan marks who has a sponsor.
        ClanWindows.tellMemberChanged(apprentice);
        final MessageShown message = MessageShown.builder(
                        command.linked()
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
