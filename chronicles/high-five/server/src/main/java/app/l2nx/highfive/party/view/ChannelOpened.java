/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The party of the player is in a command channel. */
public record ChannelOpened() implements ViewEvent {
    public static final ChannelOpened INSTANCE = new ChannelOpened();
}
