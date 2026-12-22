/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.clan.view.CrestShown;
import app.l2nx.highfive.data.sql.CrestTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Crest;
import app.l2nx.highfive.session.GameContexts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class AskCrestHandler implements ContextCommandHandler<Player, AskCrest> {
    private final CrestTable crests;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, AskCrest command) {
        final Crest crest = crests.getCrest(command.crestId());
        final boolean found = (crest != null) && (crest.getType() == command.type());
        player.tell(new CrestShown(
                command.type(), command.crestId(), command.clanHandle(), found ? crest.getData() : null));
    }
}
