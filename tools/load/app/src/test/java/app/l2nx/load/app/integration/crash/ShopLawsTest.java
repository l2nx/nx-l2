/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.RowChange.Kind;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ShopLawsTest {
    private static final int LAST_PIECE = ShopGoods.LAST_PIECES.getFirst();
    /** The necklace costs 3,600 and 35 % of taxes, of which 15 % are for the castle. */
    private static final long PAID = 4_860;

    private static final long TAX = 540;
    private static final long RESALE = 1_800;

    private final ShopLaws laws = new ShopLaws(Set.of("shop", "buyer"), new ShopGoods());
    private int commits;

    @BeforeEach
    void begin() {
        commit(
                List.of(StreamMark.SHOPPERS_STORED),
                row("game.characters", Kind.INSERT, "id", "1", "name", "shop"),
                row("game.characters", Kind.INSERT, "id", "2", "name", "buyer"),
                row("game.clans", Kind.INSERT, "id", "clan", "leader_character_id", "1"),
                treasury(0),
                adena("1", 100_000),
                adena("2", 100_000));
    }

    @Test
    void accept_shouldTakeEveryDeal() {
        commit(adena("1", 100_000 - PAID), treasury(TAX), necklace(Kind.INSERT, "1"));
        commit(necklace(Kind.UPDATE, "2"));
        commit(adena("2", 100_000 + RESALE), row("game.items", Kind.DELETE, "id", "necklace"));
        commit(adena("2", 100_000), necklace(Kind.INSERT, "2"));
        commit(adena("1", 100_000 - PAID - 1_080), treasury(TAX + 120), item("piece", "1", LAST_PIECE, 1), stock(0));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.fees()).isZero();
    }

    @Test
    void accept_shouldCountTheFeesOfTheWarehouse() {
        commit(adena("1", 100_000 - PAID), treasury(TAX), necklace(Kind.INSERT, "1"));
        commit(adena("1", 100_000 - PAID - 30), necklace(Kind.UPDATE, "clan"));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.fees()).isEqualTo(1);
    }

    @Test
    void accept_shouldFindGoodsStoredWithoutTheirPrice() {
        commit(necklace(Kind.INSERT, "1"));

        assertThat(laws.violation()).get().asString().startsWith("Commit 2 ").contains("by 1800");
    }

    @Test
    void accept_shouldFindAPurchaseWithoutTheTaxOfTheCastle() {
        commit(adena("1", 100_000 - PAID), necklace(Kind.INSERT, "1"));

        assertThat(laws.violation()).get().asString().startsWith("Commit 2 ");
    }

    @Test
    void accept_shouldFindATaxTakenFromThePriceWithAllTaxes() {
        commit(adena("1", 100_000 - PAID), treasury(PAID * 15 / 100), necklace(Kind.INSERT, "1"));

        assertThat(laws.violation()).get().asString().startsWith("Commit 2 ");
    }

    @Test
    void accept_shouldFindGoodsThatAreStillThereAfterTheirSale() {
        commit(adena("1", 100_000 - PAID), treasury(TAX), necklace(Kind.INSERT, "1"));
        commit(adena("2", 100_000 + RESALE));

        assertThat(laws.violation()).get().asString().startsWith("Commit 3 ").contains("by 1800");
    }

    @Test
    void accept_shouldFindALastPieceSoldWithoutTheStock() {
        commit(adena("1", 98_920), treasury(120), item("piece", "1", LAST_PIECE, 1));

        assertThat(laws.violation()).get().asString().contains("1 pieces of the item 1521 are held and 1 in stock");
    }

    @Test
    void accept_shouldGiveBackWhatOthersDo() {
        final RowChange theirs = item("sword", "3", 257, 1);

        final Commit actual = commit(theirs, adena("1", 100_000));

        assertThat(actual.changes()).containsExactly(theirs);
        assertThat(laws.violation()).isEmpty();
    }

    private Commit commit(RowChange... changes) {
        return commit(List.of(), changes);
    }

    private Commit commit(List<StreamMark> marks, RowChange... changes) {
        commits++;
        return laws.accept(Commit.builder()
                .number(commits)
                .transactionId(commits)
                .changes(List.of(changes))
                .marks(marks)
                .build());
    }

    private static RowChange adena(String owner, long count) {
        return item("adena of " + owner, owner, SeededItems.ADENA, count);
    }

    private static RowChange necklace(Kind kind, String owner) {
        return item("necklace", owner, ShopGoods.NECKLACE, 1).toBuilder()
                .kind(kind)
                .build();
    }

    private static RowChange item(String id, String owner, int template, long count) {
        return row(
                "game.items",
                Kind.UPDATE,
                "id",
                id,
                "owner_id",
                owner,
                "item_template_id",
                Integer.toString(template),
                "count",
                Long.toString(count));
    }

    private static RowChange treasury(long adena) {
        return row("game.castle_states", Kind.UPDATE, "owner_clan_id", "clan", "treasury", Long.toString(adena));
    }

    private static RowChange stock(long count) {
        return row(
                "game.buylist_stocks",
                Kind.INSERT,
                "buylist_id",
                Integer.toString(ShopGoods.LIST),
                "item_template_id",
                Integer.toString(LAST_PIECE),
                "stock_count",
                Long.toString(count));
    }

    private static RowChange row(String table, Kind kind, String... columns) {
        final Map<String, String> row = new HashMap<>();
        for (int i = 0; i < columns.length; i += 2) {
            row.put(columns[i], columns[i + 1]);
        }
        return RowChange.builder().table(table).kind(kind).columns(row).build();
    }
}
