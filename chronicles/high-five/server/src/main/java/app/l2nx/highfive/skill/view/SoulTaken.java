/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.highfive.replication.view.CrowdViewEvent;

/** A soul flies from an NPC to the player. */
public record SoulTaken(int handle, int npcHandle) implements CrowdViewEvent {
    @Override
    public Kind crowdKind() {
        return Kind.CAST;
    }
}
