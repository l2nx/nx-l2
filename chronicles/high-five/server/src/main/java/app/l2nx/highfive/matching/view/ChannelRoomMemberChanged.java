/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.matching.view.RoomMemberChanged.Change;

public record ChannelRoomMemberChanged(Change change, ChannelRoomMembersShown.Member member) implements ViewEvent {}
