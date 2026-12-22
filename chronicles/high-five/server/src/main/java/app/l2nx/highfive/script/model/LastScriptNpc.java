/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.NpcRef;

/** The NPC whose old script the player talked to last. */
public record LastScriptNpc(NpcRef npc) {
    public static final ComponentKey<LastScriptNpc> KEY = ComponentKey.of(LastScriptNpc.class);
}
