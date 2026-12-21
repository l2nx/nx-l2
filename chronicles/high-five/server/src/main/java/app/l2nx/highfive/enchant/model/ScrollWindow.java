/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.model;

import app.l2nx.highfive.entity.ComponentKey;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

/** The open window of an enchant scroll. */
@Getter
@Setter
@RequiredArgsConstructor
public final class ScrollWindow {
    public static final ComponentKey<ScrollWindow> KEY = ComponentKey.of(ScrollWindow.class);

    private final int scroll;
    /** 0 while no support item is in. */
    private int support;
    /** Game time the item to enchant was put in, 0 before. */
    private long targetPlacedAt;
}
