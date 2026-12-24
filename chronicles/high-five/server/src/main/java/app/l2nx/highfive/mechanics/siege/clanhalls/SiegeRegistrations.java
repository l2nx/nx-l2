/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege.clanhalls;

import app.l2nx.highfive.mechanics.siege.SiegeClan;
import java.util.Collection;

/** The clans that have registered for the siege of a hall. They live from the registration to the end of the siege. */
public interface SiegeRegistrations {
    /** In the order they have registered. */
    Collection<SiegeClan> attackers();

    /** @return {@code null} for a clan that has not registered */
    SiegeClan attacker(int clanId);

    /** Replaces an earlier registration; a clan that may not join stays out. */
    void add(SiegeClan clan);

    void remove(int clanId);

    void clear();

    RegistrationRows rows();

    void load(RegistrationRows rows);
}
