/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import lombok.Builder;

@Builder(toBuilder = true)
public record Round(String name, boolean groundSaved, boolean lateCommits) {}
