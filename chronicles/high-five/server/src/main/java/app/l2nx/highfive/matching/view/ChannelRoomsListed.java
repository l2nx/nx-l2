/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The matching rooms of command channels: the game has none. */
public record ChannelRoomsListed() implements ViewEvent {
    public static final ChannelRoomsListed INSTANCE = new ChannelRoomsListed();
}
