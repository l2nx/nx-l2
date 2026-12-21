/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** How an NPC stands to others. A script may switch it for a while, as an event or a quest needs. */
@Getter
@RequiredArgsConstructor
public enum Disposition {
    /** Attacked by nobody on a click; a forced attack does it no harm. */
    PEACEFUL(false),
    /** Attacked by anyone on a click and never harmed, such as the pots of a puzzle. */
    DUMMY(false),
    MONSTER(true),
    /** Attacks player killers and aggressive monsters. */
    GUARD(true),
    /** Protected by players: monsters attack it, players do not. */
    ESCORT(true),
    /** Attacks player killers only and is attacked by them on a click. */
    FRIENDLY(true),
    /** Defends a residence during its siege. */
    DEFENDER(true),
    /** The feature it belongs to decides: siege flags, towers, wards, traps. */
    FEATURE(true);

    private final boolean harmed;
}
