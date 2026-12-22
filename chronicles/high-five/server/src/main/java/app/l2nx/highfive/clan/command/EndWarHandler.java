/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clan.ClanWars;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class EndWarHandler implements ContextCommandHandler<Player, EndWar> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, EndWar command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.CLAN_ACTION)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        final Clan clan = player.getClan();
        if (clan == null) {
            return;
        }
        if (!player.hasAccess(ClanAccess.WAR_DECLARATION)) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        final Clan enemy = ClanTable.getInstance().getClanByName(command.clanName());
        if ((enemy == null) || !clan.isAtWarWith(enemy)) {
            player.tell(enemy == null ? ServerText.NO_SUCH_CLAN : ServerText.NOT_AT_WAR_WITH_CLAN);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (isFighting(clan)) {
            player.tell(
                    MessageKey
                            .A_CEASE_FIRE_DURING_A_CLAN_WAR_CAN_NOT_BE_CALLED_WHILE_MEMBERS_OF_YOUR_CLAN_ARE_ENGAGED_IN_BATTLE);
            return;
        }
        ClanWars.end(clan, enemy);
        if (command.surrendered()) {
            player.tell(MessageShown.builder(MessageKey.YOU_HAVE_SURRENDERED_TO_THE_S1_CLAN)
                    .text(enemy.getName())
                    .build());
        }
    }

    private static boolean isFighting(Clan clan) {
        return clan.getMembers().stream()
                .map(ClanMember::getPlayer)
                .anyMatch(AttackStanceTaskManager.getInstance()::hasAttackStanceTask);
    }
}
