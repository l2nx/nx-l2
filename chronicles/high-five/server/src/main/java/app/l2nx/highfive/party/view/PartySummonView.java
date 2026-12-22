/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.highfive.world.view.VitalsView;
import lombok.Builder;

/**
 * A pet or a servitor of a member.
 *
 * @param displayId of the template the client draws
 * @param summonType 1 for a servitor, 2 for a pet
 */
@Builder(toBuilder = true)
public record PartySummonView(
        int handle, int displayId, int summonType, int ownerHandle, String name, VitalsView vitals, int level) {}
