/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** @param region where its owner is */
@Builder(toBuilder = true)
public record RoomShown(int id, String title, int lootType, int minLevel, int maxLevel, int maxMembers, int region)
        implements ViewEvent {}
