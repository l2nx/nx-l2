/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.mail.MailItems;
import app.l2nx.highfive.item.ItemReservations;

public final class WorldMailItemsAccess {
    private WorldMailItemsAccess() {}

    public static MailItems create(IdentityRegistry registry) {
        return new WorldMailItems(registry, new ItemReservations(registry));
    }
}
