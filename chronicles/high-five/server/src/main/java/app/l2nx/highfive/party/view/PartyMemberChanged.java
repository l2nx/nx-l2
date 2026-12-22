/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.world.view.VitalsView;
import lombok.Builder;

/**
 * The bars, the level or the class of another member have changed since the window of the party last showed them.
 *
 * @param vitalityPoints only later clients show them
 */
@Builder(toBuilder = true)
public record PartyMemberChanged(int handle, String name, VitalsView vitals, int level, int classId, int vitalityPoints)
        implements ViewEvent {}
