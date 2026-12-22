/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import lombok.Builder;

/** What a workshop shows a customer: here always one recipe. */
@Builder(toBuilder = true)
public record Workshop(int ownerObjectId, int recipeId, long price) {}
