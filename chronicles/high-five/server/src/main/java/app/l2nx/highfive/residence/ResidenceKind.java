/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum ResidenceKind {
    CASTLE("castle"),
    CLAN_HALL("clanHall"),
    FORTRESS("fortress");

    /** The name of its element in the data. */
    @Getter(AccessLevel.PACKAGE)
    private final String element;
}
