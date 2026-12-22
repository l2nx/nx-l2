/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.List;
import lombok.Builder;

/** A private store as its owner's visitor sees it. */
@Builder(toBuilder = true)
public record StoreList(int ownerObjectId, boolean selling, boolean packaged, List<StoreLine> lines) {}
