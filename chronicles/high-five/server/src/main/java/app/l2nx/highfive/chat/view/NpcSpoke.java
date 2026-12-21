/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcLine;
import lombok.Builder;

/** @param npcDisplayId the client names the speaker by it, also when it does not have the NPC */
@Builder(toBuilder = true)
public record NpcSpoke(int npcHandle, int npcDisplayId, ChatType type, NpcLine line) implements ViewEvent {}
