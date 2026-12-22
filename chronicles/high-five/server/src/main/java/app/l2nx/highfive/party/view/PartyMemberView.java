/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.world.view.VitalsView;
import lombok.Builder;

/**
 * A member as the others see them.
 *
 * @param vitalityPoints only later clients show them
 * @param premium only later clients show it
 * @param summon {@code null} without one
 */
@Builder(toBuilder = true)
public record PartyMemberView(
        int handle,
        String name,
        VitalsView vitals,
        int level,
        int classId,
        Race race,
        int vitalityPoints,
        boolean premium,
        PartySummonView summon) {}
