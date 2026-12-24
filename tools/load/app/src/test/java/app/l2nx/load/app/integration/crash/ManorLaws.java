/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.RowChange;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The manor of a castle: each seed and each crop that changes hands leaves the stock of the manor, a crop is paid for with a
 * reward of the same price, and a new period begins with the whole plan for it. {@link LordLaws} asks for the money.
 */
@RequiredArgsConstructor
final class ManorLaws {
    static final int SEED = 5_024;
    static final int CROP = 5_067;
    static final int REWARD = 1_867;
    /** What the clan of the lord gets for the crops of a period. */
    static final int HARVEST = 5_097;

    static final long SEED_PRICE = 100;
    /** That of a reward too, so one crop is worth one of them. */
    static final long CROP_PRICE = 150;
    /** What a seed of the plan costs the castle. */
    static final long SEED_COST = 10;

    private static final double SHARE_OF_THE_HARVEST = 0.9;

    private static final String PRODUCTIONS = "game.castle_manor_productions";
    private static final String PROCUREMENTS = "game.castle_manor_procurements";
    private static final String CASTLES = "game.castle_states";

    private final int castle;

    private final Map<String, Stock> stocks = new HashMap<>();
    private String periodStartedAt;
    private int periods;

    /** @param amount what is left of it */
    @Builder(toBuilder = true)
    record Stock(long amount, long atTheStart, long price) {
        private static final Stock NONE = new Stock(0, 0, 0);

        private long dealt() {
            return atTheStart - amount;
        }
    }

    /** @param held by the lord, the clan and the grower, by item template */
    record State(Map<String, Stock> stocks, String periodStartedAt, Map<Integer, Long> held) {
        State {
            stocks = Map.copyOf(stocks);
            held = Map.copyOf(held);
        }

        private Stock stock(String table, boolean nextPeriod) {
            return stocks.getOrDefault(key(table, nextPeriod), Stock.NONE);
        }

        private long held(int template) {
            return held.getOrDefault(template, 0L);
        }
    }

    State state(Map<Integer, Long> held) {
        return new State(stocks, periodStartedAt, held);
    }

    /** How many periods have begun. */
    int periods() {
        return periods;
    }

    void apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case PRODUCTIONS, PROCUREMENTS -> {
                if (Integer.parseInt(row.get("castle_id")) == castle) {
                    final String key = key(change.table(), Boolean.parseBoolean(row.get("next_period")));
                    if (gone) {
                        stocks.remove(key);
                    } else {
                        stocks.put(
                                key,
                                Stock.builder()
                                        .amount(Long.parseLong(row.get("amount")))
                                        .atTheStart(Long.parseLong(row.get("start_amount")))
                                        .price(Long.parseLong(row.get("price")))
                                        .build());
                    }
                }
            }
            case CASTLES -> {
                if (!gone && Integer.parseInt(row.get("castle_id")) == castle) {
                    periodStartedAt = row.get("manor_period_started_at");
                }
            }
            default -> {}
        }
    }

    /** One seed and one crop are in the plan. */
    private static String key(String table, boolean nextPeriod) {
        return nextPeriod ? table + " of the next period" : table;
    }

    /**
     * @param funds in the treasury before
     * @return what the castle pays for the period that begins, less what it gets back of the one that ends
     */
    long price(State before, State after, long funds, List<String> broken) {
        // The test sets the time back while no server runs. A later time is a greater text.
        final boolean begins =
                before.periodStartedAt() != null && after.periodStartedAt().compareTo(before.periodStartedAt()) > 0;
        long price = 0;
        long harvest = 0;
        if (begins) {
            periods++;
            final Stock ended = before.stock(PROCUREMENTS, false);
            final Stock seeds = before.stock(PRODUCTIONS, true);
            final Stock crops = before.stock(PROCUREMENTS, true);
            final long refund = ended.amount() * ended.price();
            final long cost = seeds.atTheStart() * SEED_COST + crops.atTheStart() * crops.price();
            final boolean isPaidFor = funds + refund >= cost;
            harvest = (long) (ended.dealt() * SHARE_OF_THE_HARVEST);
            price = (isPaidFor ? cost : 0) - refund;
            expectWhole(isPaidFor ? seeds : Stock.NONE, after.stock(PRODUCTIONS, false), "seeds", broken);
            expectWhole(isPaidFor ? crops : Stock.NONE, after.stock(PROCUREMENTS, false), "crops", broken);
        } else {
            expect(
                    after.held(SEED) - before.held(SEED),
                    before.stock(PRODUCTIONS, false).amount()
                            - after.stock(PRODUCTIONS, false).amount(),
                    "seeds from the stock",
                    broken);
            expect(
                    before.held(CROP) - after.held(CROP),
                    before.stock(PROCUREMENTS, false).amount()
                            - after.stock(PROCUREMENTS, false).amount(),
                    "crops for the stock",
                    broken);
        }
        expect(after.held(REWARD) - before.held(REWARD), before.held(CROP) - after.held(CROP), "rewards", broken);
        expect(after.held(HARVEST) - before.held(HARVEST), harvest, "harvest of the clan", broken);
        return price;
    }

    private static void expectWhole(Stock planned, Stock begun, String what, List<String> broken) {
        if (!begun.equals(planned.toBuilder().amount(planned.atTheStart()).build())) {
            broken.add("the period begins with the %s %s, and planned are %s".formatted(what, begun, planned));
        }
    }

    private static void expect(long actual, long expected, String what, List<String> broken) {
        if (actual != expected) {
            broken.add("%s: %d instead of %d".formatted(what, actual, expected));
        }
    }
}
