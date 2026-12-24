/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** A novice has the coupons as soon as it is on record that it got them, and not before: it would get them again or never. */
final class NoviceLaws {
    static final int COUPON = 7_832;
    static final long COUPONS_OF_A_NOVICE = 5;

    private static final String ON_RECORD = "Q00207_NewbieWeaponCoupon";
    private static final String STATE = "<state>";
    private static final String COMPLETED = "Completed";

    private final Map<String, Long> coupons = new HashMap<>();
    private String novice;
    private boolean onRecord;
    private String violation;

    void accept(Commit commit) {
        commit.changes().forEach(this::apply);
        final long has = coupons.values().stream().mapToLong(Long::longValue).sum();
        if (violation == null && has != (onRecord ? COUPONS_OF_A_NOVICE : 0)) {
            violation = "Commit %d (transaction %d): a novice has %d coupons, on record: %s%n%s"
                    .formatted(
                            commit.number(),
                            commit.transactionId(),
                            has,
                            onRecord,
                            commit.changes().stream().map(RowChange::toString).collect(Collectors.joining("\n")));
        }
    }

    /** Whether the novice has got its coupons. */
    boolean areGiven() {
        return onRecord;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private void apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case "game.characters" -> {
                if (!gone && NoviceClient.NAME.equals(row.get("name"))) {
                    novice = row.get("id");
                }
            }
            case "game.items" -> {
                coupons.remove(row.get("id"));
                if (!gone
                        && novice != null
                        && novice.equals(row.get("owner_id"))
                        && Integer.parseInt(row.get("item_template_id")) == COUPON) {
                    coupons.put(row.get("id"), Long.parseLong(row.get("count")));
                }
            }
            case "game.character_quests" -> {
                if (novice != null
                        && novice.equals(row.get("character_id"))
                        && ON_RECORD.equals(row.get("quest_name"))
                        && STATE.equals(row.get("name"))) {
                    onRecord = !gone && COMPLETED.equals(row.get("content"));
                }
            }
            default -> {}
        }
    }
}
