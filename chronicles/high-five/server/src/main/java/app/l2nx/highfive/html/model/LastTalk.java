/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html.model;

import app.l2nx.highfive.entity.ComponentKey;
import lombok.Builder;

/**
 * The NPC a player last turned to.
 *
 * @param npcId its template then: the handle is given out again after the NPC is gone
 */
@Builder(toBuilder = true)
public record LastTalk(int npcHandle, int npcId) {
    public static final ComponentKey<LastTalk> KEY = ComponentKey.of(LastTalk.class);
}
