/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param joined {@code false} when it has left */
public record ChannelPartyChanged(ChannelPartyView party, boolean joined) implements ViewEvent {}
