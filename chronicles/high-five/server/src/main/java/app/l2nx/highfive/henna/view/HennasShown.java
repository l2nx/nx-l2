/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.henna.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/**
 * The hennas of the active class and what they add to the base stats.
 *
 * @param dyes in the order of the slots
 */
@Builder(toBuilder = true)
public record HennasShown(int str, int con, int dex, int intel, int wit, int men, List<Integer> dyes)
        implements ViewEvent {}
