/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.friend.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** A friend has entered the world or left it. */
public record FriendPresenceChanged(FriendView friend) implements ViewEvent {}
