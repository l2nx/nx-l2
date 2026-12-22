/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.highfive.world.view.PlaceView;
import java.util.List;
import lombok.Builder;

/** A swing of a weapon. What its blows do is decided already, and each of them lands later. */
@Builder(toBuilder = true)
public record AttackStarted(int handle, PlaceView place, PlaceView targetPlace, List<Blow> blows)
        implements ViewEvent, CrowdEvent {

    /** @param shotGrade of the soulshot it is made with, {@code null} without one */
    @Builder(toBuilder = true)
    public record Blow(
            int targetHandle, int damage, boolean missed, boolean critical, boolean blocked, Integer shotGrade) {}

    @Override
    public Kind crowdKind() {
        return Kind.HIT;
    }
}
