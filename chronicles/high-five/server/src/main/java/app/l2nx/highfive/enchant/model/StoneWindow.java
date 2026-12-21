/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.model;

import app.l2nx.highfive.entity.ComponentKey;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The open window of an attribute stone. */
@Getter
@RequiredArgsConstructor
public final class StoneWindow {
    public static final ComponentKey<StoneWindow> KEY = ComponentKey.of(StoneWindow.class);

    private final int stone;
}
