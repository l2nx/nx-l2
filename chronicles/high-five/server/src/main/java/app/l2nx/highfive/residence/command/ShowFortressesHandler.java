/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.residence.view.FortressesShown;
import app.l2nx.highfive.session.GameContexts;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
class ShowFortressesHandler implements ContextCommandHandler<Player, ShowFortresses> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, ShowFortresses command) {
        player.tell(new FortressesShown(FortManager.getInstance().getForts().stream()
                .map(ShowFortressesHandler::row)
                .toList()));
    }

    private static FortressesShown.Row row(Fort fortress) {
        final Clan owner = fortress.getOwnerClan();
        return FortressesShown.Row.builder()
                .fortressId(fortress.getResidenceId())
                .owner(owner == null ? null : owner.getName())
                .underSiege(fortress.getSiege().isInProgress())
                .owned(Duration.ofSeconds(fortress.getOwnedTime()))
                .build();
    }
}
