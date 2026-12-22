/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.mechanics.multisell.PreparedListContainer;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The multisell list a player looks at, prepared for the player when it was opened. */
@Getter
@RequiredArgsConstructor
public final class MultisellWindow {
    public static final ComponentKey<MultisellWindow> KEY = ComponentKey.of(MultisellWindow.class);

    private final PreparedListContainer list;
}
