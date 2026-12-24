/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.view;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.replication.view.CrowdViewEvent;
import lombok.Builder;

/**
 * Somebody mounts, or is on foot again.
 *
 * @param mount {@link MountType#NONE} on foot
 * @param npcId of the mount, 0 on foot
 */
@Builder(toBuilder = true)
public record MountChanged(int handle, MountType mount, int npcId, int x, int y, int z) implements CrowdViewEvent {
    public static MountChanged of(Player rider) {
        return builder()
                .handle(rider.getObjectId())
                .mount(rider.getMountType())
                .npcId(rider.getMountNpcId())
                .x(rider.getX())
                .y(rider.getY())
                .z(rider.getZ())
                .build();
    }

    public boolean mounted() {
        return mount != MountType.NONE;
    }

    @Override
    public Kind crowdKind() {
        return Kind.SHAPE;
    }
}
