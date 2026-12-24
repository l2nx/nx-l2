/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.highfive.mechanics.siege.clanhalls.RegistrationRows;
import app.l2nx.highfive.repository.residence.model.ClanHallFunctionRow;
import app.l2nx.highfive.repository.residence.model.SiegableClanHallState;
import app.l2nx.highfive.repository.siege.model.ClanHallSiegeAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttackerMember;
import app.l2nx.highfive.repository.siege.model.RainbowSpringsAttacker;
import java.util.List;
import lombok.Builder;

/**
 * The rows of a siegable hall the load read: they build the hall and are the first saved-rows of its aggregate.
 *
 * @param state {@code null} when the hall has no state row yet
 * @param rainbowSpringsAttackers empty for every hall but Rainbow Springs Chateau
 */
@Builder(toBuilder = true)
public record StoredSiegableHall(
        SiegableClanHallState state,
        List<ClanHallFunctionRow> functions,
        List<ClanHallSiegeAttacker> attackers,
        List<FlagWarAttacker> flagWarAttackers,
        List<FlagWarAttackerMember> flagWarMembers,
        List<RainbowSpringsAttacker> rainbowSpringsAttackers) {
    public StoredSiegableHall {
        functions = List.copyOf(functions);
        attackers = List.copyOf(attackers);
        flagWarAttackers = List.copyOf(flagWarAttackers);
        flagWarMembers = List.copyOf(flagWarMembers);
        rainbowSpringsAttackers = List.copyOf(rainbowSpringsAttackers);
    }

    public RegistrationRows registrations() {
        return RegistrationRows.builder()
                .attackers(attackers)
                .flagWarAttackers(flagWarAttackers)
                .flagWarMembers(flagWarMembers)
                .rainbowSpringsAttackers(rainbowSpringsAttackers)
                .build();
    }
}
