/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.friend.view;

import lombok.Builder;

/**
 * A friend as the window of friends shows them.
 *
 * @param level 0 when it is not known; the High Five client shows it only when a mail is written
 * @param classId 0 when it is not known; as the level
 */
@Builder(toBuilder = true)
public record FriendView(int handle, String name, boolean online, int level, int classId) {}
