/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clan.view.ClanMemberShown;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.Clan.SubPledge;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class ShowMemberHandler implements ContextCommandHandler<Player, ShowMember> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowMember command) {
        final Clan clan = player.getClan();
        final ClanMember member = clan == null ? null : clan.getClanMember(command.memberName());
        if (member == null) {
            return;
        }
        final SubPledge subunit = clan.getSubPledge(member.getPledgeType());
        final Player inTheWorld = member.getPlayer();
        player.tell(ClanMemberShown.builder()
                .name(member.getName())
                .title(member.getTitle())
                .titleColor(
                        inTheWorld == null
                                ? PlayerAppearance.DEFAULT_TITLE_COLOR
                                : inTheWorld.getAppearance().getTitleColor())
                .rank(member.getPowerGrade())
                .subunit(member.getPledgeType())
                .unitName(subunit == null ? clan.getName() : subunit.getName())
                .linkedName(member.getApprenticeOrSponsorName())
                .build());
    }
}
