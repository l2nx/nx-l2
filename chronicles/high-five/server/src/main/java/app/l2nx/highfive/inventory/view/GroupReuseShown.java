/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.time.Duration;
import lombok.Builder;

/**
 * Items that share a reuse cannot be used for a while.
 *
 * @param itemTemplateId the one that was used
 * @param left until the group can be used again
 * @param total the whole reuse
 */
@Builder(toBuilder = true)
public record GroupReuseShown(int itemTemplateId, int reuseGroup, Duration left, Duration total) implements ViewEvent {}
