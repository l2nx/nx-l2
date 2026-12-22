/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/**
 * @param unitName of the subunit, or of the clan for its main unit
 * @param linkedName the apprentice or the sponsor, {@code null} without one
 */
@Builder(toBuilder = true)
public record ClanMemberShown(
        String name, String title, int titleColor, int rank, int subunit, String unitName, String linkedName)
        implements ViewEvent {}
