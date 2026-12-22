/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import lombok.Getter;

/** An item has left the bag of a bot although no bot asked for it. */
@Getter
public final class UnaskedLoss extends IllegalStateException {
    /** As the item log of the server names it. */
    private final int objectId;

    public UnaskedLoss(int objectId, String message) {
        super(message);
        this.objectId = objectId;
    }
}
