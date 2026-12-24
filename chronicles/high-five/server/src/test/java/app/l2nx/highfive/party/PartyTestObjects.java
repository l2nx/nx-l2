/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.vitality.Vitality;

public final class PartyTestObjects {
    private PartyTestObjects() {}

    /** Gives a mock what the window of a party shows of a member, and what waits to be told of it. */
    public static Player shownInAParty(Player player) {
        when(player.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        when(player.getRace()).thenReturn(Race.HUMAN);
        when(player.changedState(any())).thenReturn(new ChangedState());
        WorldLoopExtension.runInPass(() -> Vitality.startWith(player, Vitality.MIN_POINTS));
        return player;
    }
}
