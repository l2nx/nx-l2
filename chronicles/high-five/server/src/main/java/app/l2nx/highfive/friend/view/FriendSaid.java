/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.friend.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** A private message between friends, shown in its own window. */
@Builder(toBuilder = true)
public record FriendSaid(String senderName, String receiverName, String text) implements ViewEvent {}
