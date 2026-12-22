/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSpawnHolder;
import app.l2nx.highfive.residence.view.FortressMapShown;
import app.l2nx.highfive.session.GameContexts;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class ShowFortressMapHandler implements ContextCommandHandler<Player, ShowFortressMap> {
    private static final int COMMANDERS_OF_A_LARGE_FORTRESS = 4;
    private static final int PLACE_OF_THE_CONTROL_ROOM = 3;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowFortressMap command) {
        final Fort fortress = FortManager.getInstance().getFortById(command.fortressId());
        if (fortress == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        player.tell(FortressMapShown.builder()
                .fortressId(fortress.getResidenceId())
                .underSiege(fortress.getSiege().isInProgress())
                .barracks(fortress.getFortSize())
                .barracksTaken(barracksTaken(fortress))
                .build());
    }

    private static List<Boolean> barracksTaken(Fort fortress) {
        final List<FortSpawnHolder> commanders =
                FortSiegeManager.getInstance().getCommanderSpawnList(fortress.getResidenceId());
        if ((commanders == null) || commanders.isEmpty() || !fortress.getSiege().isInProgress()) {
            return Collections.nCopies(fortress.getFortSize(), false);
        }

        final List<Boolean> taken = new ArrayList<>(commanders.stream()
                .map(commander -> fortress.getSiege().getCommanders().stream()
                        .noneMatch(alive -> alive.getId() == commander.getId()))
                .toList());
        if (commanders.size() == COMMANDERS_OF_A_LARGE_FORTRESS) {
            // TODO: the server has no control room; it is shown as taken.
            taken.add(PLACE_OF_THE_CONTROL_ROOM, true);
        }
        // The client reads one for each barracks, and fewer commanders may be configured.
        while (taken.size() < fortress.getFortSize()) {
            taken.add(false);
        }
        return taken;
    }
}
