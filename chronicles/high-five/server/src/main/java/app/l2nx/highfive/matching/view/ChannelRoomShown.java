/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The room in which the leader of a command channel looks for more parties. */
public record ChannelRoomShown(RoomShown room) implements ViewEvent {}
