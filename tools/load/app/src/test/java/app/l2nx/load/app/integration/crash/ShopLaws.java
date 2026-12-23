/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What must hold after every commit for the two who deal with a merchant, their clan, its castle and the stock.
 *
 * <p>A merchant sells for the price P and two taxes of it, 20 % for the town and 15 % for the castle, and pays half of P for
 * what it takes. With the goods counted at half their price, a purchase takes 0.85 P from what the two are worth and brings
 * the castle 0.15 P. So {@code 15 * worth + 85 * treasury} is the same after each deal, whatever was bought, sold, taken back
 * or handed over between the commits. Every price is a multiple of 400, so nothing is rounded. Only the fee of a warehouse
 * takes something away.
 */
final class ShopLaws {
    static final int TAX_OF_THE_TOWN = 20;
    static final int TAX_OF_THE_CASTLE = 15;

    /** Of the price, what goods lose by being bought. */
    private static final int LOSS_OF_VALUE = 50;

    private static final int WEIGHT_OF_WORTH = TAX_OF_THE_CASTLE;
    private static final int WEIGHT_OF_TREASURY = LOSS_OF_VALUE + TAX_OF_THE_TOWN + TAX_OF_THE_CASTLE;
    private static final long WEIGHT_OF_A_FEE = (long) WEIGHT_OF_WORTH * ItemLaws.WAREHOUSE_FEE;

    private static final String CHARACTERS = "game.characters";
    private static final String CLANS = "game.clans";
    private static final String CASTLES = "game.castle_states";
    private static final String STOCKS = "game.buylist_stocks";
    private static final String ITEMS = "game.items";

    private final Set<String> names;
    private final ShopGoods goods;
    private final Set<String> owners = new HashSet<>();
    private final Map<String, Piece> items = new HashMap<>();
    private final Map<Integer, Long> stock = new HashMap<>();
    private String clan;
    private long treasury;
    private Long begun;
    private long fees;
    private String violation;

    ShopLaws(Set<String> names, ShopGoods goods) {
        this.names = Set.copyOf(names);
        this.goods = goods;
        stock.putAll(goods.limited());
    }

    /** @return the commit without what the two and their clan hold, for the laws of all others */
    Commit accept(Commit commit) {
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        if (commit.marks().contains(StreamMark.SHOPPERS_STORED)) {
            begun = sum();
        }
        if (begun != null && violation == null) {
            final List<String> broken = broken();
            if (!broken.isEmpty()) {
                violation = "Commit %d (transaction %d): %s\n%s"
                        .formatted(
                                commit.number(),
                                commit.transactionId(),
                                String.join("; ", broken),
                                commit.changes().stream()
                                        .map(RowChange::toString)
                                        .collect(Collectors.joining("\n")));
            }
        }
        return commit.toBuilder().changes(ofOthers).build();
    }

    boolean hasBegun() {
        return begun != null;
    }

    /** The fees of a warehouse so far. */
    long fees() {
        return fees;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private List<String> broken() {
        final List<String> broken = new ArrayList<>();
        final long gone = begun - WEIGHT_OF_A_FEE * fees - sum();
        if (gone == WEIGHT_OF_A_FEE) {
            fees++;
        } else if (gone != 0) {
            broken.add("adena, goods and the tax of the castle do not go together, by %.2f adena"
                    .formatted(-(double) gone / WEIGHT_OF_WORTH));
        }
        goods.limited().forEach((template, all) -> {
            final long held = items.values().stream()
                    .filter(piece -> piece.templateId() == template)
                    .mapToLong(Piece::count)
                    .sum();
            if (held + stock.get(template) != all) {
                broken.add("%d pieces of the item %d are held and %d in stock, not %d together"
                        .formatted(held, template, stock.get(template), all));
            }
        });
        return broken;
    }

    private long sum() {
        final long worth = items.values().stream()
                .mapToLong(piece -> piece.count()
                        * (piece.templateId() == SeededItems.ADENA ? 1 : goods.priceOf(piece.templateId()) / 2))
                .sum();
        return WEIGHT_OF_WORTH * worth + WEIGHT_OF_TREASURY * treasury;
    }

    /** @return whether it is about an item of theirs */
    private boolean apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case CHARACTERS -> {
                if (!gone && names.contains(row.get("name"))) {
                    owners.add(row.get("id"));
                }
            }
            case CLANS -> {
                if (!gone && owners.contains(row.get("leader_character_id"))) {
                    clan = row.get("id");
                    owners.add(clan);
                }
            }
            case CASTLES -> {
                if (!gone && clan != null && clan.equals(row.get("owner_clan_id"))) {
                    treasury = Long.parseLong(row.get("treasury"));
                }
            }
            case STOCKS -> {
                final int template = Integer.parseInt(row.get("item_template_id"));
                if (Integer.parseInt(row.get("buylist_id")) == ShopGoods.LIST && stock.containsKey(template)) {
                    stock.put(template, gone ? goods.limited().get(template) : Long.parseLong(row.get("stock_count")));
                }
            }
            case ITEMS -> {
                final boolean theirs = items.remove(row.get("id")) != null;
                if (!gone && owners.contains(row.get("owner_id"))) {
                    items.put(
                            row.get("id"),
                            new Piece(Integer.parseInt(row.get("item_template_id")), Long.parseLong(row.get("count"))));
                    return true;
                }
                return theirs;
            }
            default -> {}
        }
        return false;
    }

    private record Piece(int templateId, long count) {}
}
