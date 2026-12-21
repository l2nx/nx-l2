/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.mail.repository;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.engine.core.persistence.value.item.IncomingTargets;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import app.l2nx.engine.mail.MailItemStore;
import app.l2nx.engine.mail.MailParticipants;
import app.l2nx.engine.mail.Reservation;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * A replayed transaction carries no result, only its ledger: the rows it moved into each target are read back by the
 * item ids the ledger names, so memory follows the commit all the same.
 */
@Component
@RequiredArgsConstructor
public class ReplayedRows {
    private final BackgroundQueries queries;
    private final MailItemStore store;
    private final MailParticipants participants;

    /**
     * Reads until the database answers: the targets stay reserved meanwhile, since the rows have moved.
     *
     * @param onRows the committed rows of each target, in the order of {@code targets}, on the world loop
     */
    public void read(
            List<ItemMovement> movements,
            List<IncomingTargets> targets,
            Consumer<List<List<CommittedItemRow>>> onRows) {
        final List<List<UUID>> itemIds =
                targets.stream().map(target -> target.changedItems(movements)).toList();
        queries.runUntilAnswered(() -> itemIds.stream().map(store::rows).toList(), participants.loop(), onRows);
    }

    /** The sender's side of a replayed send: the rows that stay take the version the send committed. */
    public void read(List<ItemMovement> movements, Reservation sender, Consumer<List<CommittedItemRow>> onRows) {
        final List<UUID> itemIds = sender.changedItems(movements);
        queries.runUntilAnswered(() -> store.rows(itemIds), participants.loop(), onRows);
    }
}
