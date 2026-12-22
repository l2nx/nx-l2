/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.NpcRef;

/** The NPC a player last turned to. */
public record LastTalk(NpcRef npc) {
    public static final ComponentKey<LastTalk> KEY = ComponentKey.of(LastTalk.class);
}
