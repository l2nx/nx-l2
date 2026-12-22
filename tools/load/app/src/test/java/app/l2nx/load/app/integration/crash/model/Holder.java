/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import lombok.Builder;

@Builder(toBuilder = true)
public record Holder(Place place, String owner) {
    public static final Holder GROUND = new Holder(Place.GROUND, null);
    /** Whichever mailbox shows it. */
    public static final Holder MAIL = new Holder(Place.MAIL, null);

    public enum Place {
        BAG,
        PET,
        WAREHOUSE,
        CLAN_WAREHOUSE,
        GROUND,
        MAIL
    }
}
