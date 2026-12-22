/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import lombok.Builder;

/** One line of a private store. */
@Builder(toBuilder = true)
public record StoreLine(int objectId, int templateId, long count, long price) {}
