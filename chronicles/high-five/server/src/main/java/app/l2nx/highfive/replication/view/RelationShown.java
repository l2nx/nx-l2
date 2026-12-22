/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.world.combat.Relations;
import lombok.Builder;

/**
 * What a player or a summon is to the one viewer it is told to.
 *
 * @param attackable a click of the viewer attacks it
 */
@Builder(toBuilder = true)
public record RelationShown(int handle, Relations relations, boolean attackable, int karma, int pvpFlag)
        implements ViewEvent {}
