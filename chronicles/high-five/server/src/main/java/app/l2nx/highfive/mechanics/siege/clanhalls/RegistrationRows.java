/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege.clanhalls;

import app.l2nx.highfive.repository.siege.model.ClanHallSiegeAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttackerMember;
import app.l2nx.highfive.repository.siege.model.RainbowSpringsAttacker;
import java.util.List;
import lombok.Builder;

/** What is stored of the registrations for a siege. Each kind of siege uses its own part. */
@Builder(toBuilder = true)
public record RegistrationRows(
        List<ClanHallSiegeAttacker> attackers,
        List<FlagWarAttacker> flagWarAttackers,
        List<FlagWarAttackerMember> flagWarMembers,
        List<RainbowSpringsAttacker> rainbowSpringsAttackers) {
    public RegistrationRows {
        attackers = attackers == null ? List.of() : List.copyOf(attackers);
        flagWarAttackers = flagWarAttackers == null ? List.of() : List.copyOf(flagWarAttackers);
        flagWarMembers = flagWarMembers == null ? List.of() : List.copyOf(flagWarMembers);
        rainbowSpringsAttackers = rainbowSpringsAttackers == null ? List.of() : List.copyOf(rainbowSpringsAttackers);
    }
}
