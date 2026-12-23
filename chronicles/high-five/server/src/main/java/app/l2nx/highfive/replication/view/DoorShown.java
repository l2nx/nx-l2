/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.replication.CrowdEvent;
import lombok.Builder;

/**
 * A door as it is now, for its first sight and for every change.
 *
 * @param doorId of the static data
 * @param enemy may be attacked in the siege that runs
 * @param damage 0 for a whole door, 6 for a destroyed one
 */
@Builder(toBuilder = true)
public record DoorShown(
        int handle,
        int doorId,
        int meshIndex,
        boolean targetable,
        boolean open,
        boolean enemy,
        boolean showHp,
        int hp,
        int maxHp,
        int damage)
        implements ViewEvent, CrowdEvent {
    public static DoorShown of(Door door, boolean targetable, boolean enemy) {
        return builder()
                .handle(door.getObjectId())
                .doorId(door.getId())
                .meshIndex(door.getMeshIndex())
                .targetable(targetable)
                .open(door.isOpen())
                .enemy(enemy)
                .showHp(door.isShowHp())
                .hp((int) door.getCurrentHp())
                .maxHp(door.getMaxHp())
                .damage(door.getDamage())
                .build();
    }

    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}
