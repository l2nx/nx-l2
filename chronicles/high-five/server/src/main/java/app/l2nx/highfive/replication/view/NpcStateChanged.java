/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

/** @param state a number of the client's own: which of its looks the NPC takes */
public record NpcStateChanged(int handle, int state) implements CrowdViewEvent {
    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}
