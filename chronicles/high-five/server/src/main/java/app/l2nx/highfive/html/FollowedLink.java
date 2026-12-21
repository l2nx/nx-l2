/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import lombok.Builder;

/**
 * An offered link the player clicked.
 *
 * @param input what the player typed, {@code null} for none
 * @param npcHandle the NPC whose page offered it, 0 for a page of no NPC
 * @param npcId the template of that NPC when the page was shown; a handle is given out again some time after it is freed
 */
@Builder(toBuilder = true)
public record FollowedLink(DialogAction action, String input, int npcHandle, int npcId) {}
