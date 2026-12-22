/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail.repository;

import app.l2nx.engine.core.persistence.value.ValueContext;
import app.l2nx.engine.core.persistence.value.ValueTransaction;
import app.l2nx.engine.core.persistence.value.ValueTransactionType;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.Builder;

/**
 * Deletes the mailed items of the templates, one negative ledger movement per row, so every mail's ledger still sums
 * to its live items. Returns the number of rows deleted.
 */
@Builder(toBuilder = true)
public record ItemTemplatePurge(UUID idempotencyKey, List<Integer> itemTemplateIds, MailItemRepository items)
        implements ValueTransaction<Integer> {
    public ItemTemplatePurge {
        itemTemplateIds = List.copyOf(itemTemplateIds);
    }

    @Override
    public ValueTransactionType type() {
        return ValueTransactionType.ITEM_TEMPLATE_PURGE;
    }

    @Override
    public Set<UUID> holders() {
        return Set.of();
    }

    @Override
    public Integer execute(ValueContext context) {
        final List<ItemMovement> movements = items.destroyOfTemplates(itemTemplateIds);
        context.recordAll(movements);
        return movements.size();
    }
}
