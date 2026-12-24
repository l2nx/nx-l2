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

class LordLawsTest {
    private static final int CASTLE = 2;
    private static final int OUTER_LEFT = 20_220_001;
    private static final int OUTER_RIGHT = 20_220_002;
    private static final int HP = 2;
    private static final String NEXT_PERIOD = "2026-12-25 04:00:00+00";

    private final LordLaws laws = new LordLaws(Set.of("ann", "gil"), CASTLE);
    private int commits;

    @BeforeEach
    void begin() {
        commit(
                List.of(StreamMark.LORD_STORED),
                row("game.characters", Kind.INSERT, "id", "1", "name", "ann"),
                earned(3),
                treasury(0),
                adena("1", 10_000_000),
                adena("a", 1_000_000),
                row("game.characters", Kind.INSERT, "id", "2", "name", "gil"),
                adena("2", 50_000),
                item("2", ManorLaws.CROP, 1_000),
                seeds(false, 100),
                seeds(true, 100),
                crops(false, 100),
                crops(true, 100));
    }

    @Test
    void accept_shouldTakeAdenaThatGoesIntoTheTreasuryAndBack() {
        commit(adena("1", 9_000_000), treasury(1_000_000));
        commit(adena("1", 9_500_000), treasury(500_000));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldTakeGatesAndFunctionsForTheirPrice() {
        commit(adena("1", 7_000_000), door(OUTER_LEFT, 2), door(OUTER_RIGHT, 2));
        commit(adena("1", 6_988_000), function(Kind.INSERT, HP, 300));
        commit(adena("1", 1_968_000), door(OUTER_LEFT, 5), door(OUTER_RIGHT, 5), function(Kind.UPDATE, HP, 400));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.purchases()).isEqualTo(4);
    }

    @Test
    void accept_shouldTakeABloodAllianceOfTheClan_upToItsOaths() {
        commit(earned(0), item("1", ClanLaws.BLOOD_ALLIANCE, 3));
        commit(item("1", ClanLaws.BLOOD_ALLIANCE, 1), item("1", ClanLaws.BLOOD_OATH, 2 * LordLaws.OATHS));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.exchanges()).isOne();
    }

    @Test
    void accept_shouldRefuseBloodAlliancesInTheBag_thatTheClanStillHas() {
        commit(item("1", ClanLaws.BLOOD_ALLIANCE, 3));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseBloodAlliances_thatNobodyHasAnyMore() {
        commit(earned(0));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseADepositThatIsNotInTheTreasury() {
        commit(adena("1", 9_000_000));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAdenaThatIsStillInTheTreasury() {
        commit(adena("1", 9_000_000), treasury(1_000_000));
        commit(adena("1", 10_000_000));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAGateNobodyPaidFor() {
        commit(door(OUTER_LEFT, 2), door(OUTER_RIGHT, 2));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseHalfAGate() {
        commit(adena("1", 7_000_000), door(OUTER_LEFT, 2));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseASecondFeeFromTheWarehouse() {
        commit(adena("1", 9_988_000), function(Kind.INSERT, HP, 300));
        commit(adena("a", 988_000), function(Kind.UPDATE, HP, 300));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAPaidFunctionThatGoes() {
        commit(adena("1", 9_988_000), function(Kind.INSERT, HP, 300));
        commit(function(Kind.DELETE, HP, 300));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAPaidFunctionWithoutTheEndOfItsPeriod() {
        commit(adena("1", 9_988_000), function(Kind.INSERT, HP, 300, null));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldTakeSeedsAndCrops_withTheStockOfTheManor() {
        commit(adena("2", 49_000), item("2", ManorLaws.SEED, 10), seeds(false, 90), treasury(1_000));
        commit(item("2", ManorLaws.CROP, 980), item("2", ManorLaws.REWARD, 20), crops(false, 80));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldRefuseSeedsThatAreStillInTheStock() {
        commit(adena("2", 49_000), item("2", ManorLaws.SEED, 10), treasury(1_000));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseSeedsWhosePriceIsNotInTheTreasury() {
        commit(adena("2", 49_000), item("2", ManorLaws.SEED, 10), seeds(false, 90));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseARewardForCropsTheManorDidNotGet() {
        commit(item("2", ManorLaws.CROP, 980), item("2", ManorLaws.REWARD, 20));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldTakeANewPeriod_paidForLessTheCropsNobodySold() {
        commit(adena("1", 9_000_000), treasury(1_000_000));
        commit(item("2", ManorLaws.CROP, 980), item("2", ManorLaws.REWARD, 20), crops(false, 80));
        // 100 seeds at 10 and 100 crops at 150, less 80 crops at 150.
        commit(treasury(996_000, NEXT_PERIOD), crops(false, 100), item("a", ManorLaws.HARVEST, 18));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.periods()).isOne();
    }

    @Test
    void accept_shouldSeeNoNewPeriod_whenItsTimeIsSetBack() {
        commit(treasury(0, "2026-12-22 04:00:00+00"));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.periods()).isZero();
    }

    @Test
    void accept_shouldRefuseANewPeriodWithoutTheHarvest() {
        commit(adena("1", 9_000_000), treasury(1_000_000));
        commit(item("2", ManorLaws.CROP, 980), item("2", ManorLaws.REWARD, 20), crops(false, 80));
        commit(treasury(996_000, NEXT_PERIOD), crops(false, 100));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseANewPeriodNobodyPaidFor() {
        commit(adena("1", 9_000_000), treasury(1_000_000));
        commit(treasury(1_000_000, NEXT_PERIOD));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldTakeANewPeriodWithoutStock_whenTheTreasuryCannotPay() {
        commit(item("2", ManorLaws.CROP, 980), item("2", ManorLaws.REWARD, 20), crops(false, 80));
        commit(
                treasury(12_000, NEXT_PERIOD),
                item("a", ManorLaws.HARVEST, 18),
                noStock("game.castle_manor_productions"),
                noStock("game.castle_manor_procurements"));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldLeaveTheItemsOfOthersToOtherLaws() {
        final Commit others = commit(adena("1", 9_000_000), treasury(1_000_000), adena("x", 5));

        assertThat(others.changes()).containsExactly(treasury(1_000_000), adena("x", 5));
    }

    private Commit commit(RowChange... changes) {
        return commit(List.of(), changes);
    }

    private Commit commit(List<StreamMark> marks, RowChange... changes) {
        commits++;
        return laws.accept(Commit.builder()
                .number(commits)
                .transactionId(commits)
                .marks(marks)
                .changes(List.of(changes))
                .build());
    }

    private static RowChange earned(int alliances) {
        return row(
                "game.clans",
                Kind.UPDATE,
                "id",
                "a",
                "leader_character_id",
                "1",
                "blood_alliance_count",
                String.valueOf(alliances));
    }

    private static RowChange adena(String owner, long count) {
        return item(owner, SeededItems.ADENA, count);
    }

    private static RowChange item(String owner, int template, long count) {
        return row(
                "game.items",
                Kind.UPDATE,
                "id",
                template + "-" + owner,
                "owner_id",
                owner,
                "item_template_id",
                String.valueOf(template),
                "count",
                Long.toString(count));
    }

    private static RowChange treasury(long adena) {
        return treasury(adena, "2026-12-24 04:00:00+00");
    }

    private static RowChange treasury(long adena, String periodStartedAt) {
        return row(
                "game.castle_states",
                Kind.UPDATE,
                "castle_id",
                String.valueOf(CASTLE),
                "treasury",
                Long.toString(adena),
                "manor_period_started_at",
                periodStartedAt);
    }

    private static RowChange seeds(boolean nextPeriod, long amount) {
        return stock("game.castle_manor_productions", nextPeriod, amount, ManorLaws.SEED_PRICE);
    }

    private static RowChange crops(boolean nextPeriod, long amount) {
        return stock("game.castle_manor_procurements", nextPeriod, amount, ManorLaws.CROP_PRICE);
    }

    /** Of the running period. */
    private static RowChange noStock(String table) {
        return row(table, Kind.DELETE, "castle_id", String.valueOf(CASTLE), "next_period", "false");
    }

    private static RowChange stock(String table, boolean nextPeriod, long amount, long price) {
        return row(
                table,
                Kind.UPDATE,
                "castle_id",
                String.valueOf(CASTLE),
                "next_period",
                String.valueOf(nextPeriod),
                "amount",
                Long.toString(amount),
                "start_amount",
                "100",
                "price",
                Long.toString(price));
    }

    private static RowChange door(int door, int level) {
        return row(
                "game.castle_door_upgrades",
                Kind.UPDATE,
                "door_id",
                String.valueOf(door),
                "hp_ratio",
                String.valueOf(level));
    }

    private static RowChange function(Kind kind, int function, int level) {
        return function(kind, function, level, "2026-12-31 04:00:00+00");
    }

    private static RowChange function(Kind kind, int function, int level, String endsAt) {
        return row(
                "game.castle_functions",
                kind,
                "castle_id",
                String.valueOf(CASTLE),
                "function_type",
                String.valueOf(function),
                "function_level",
                String.valueOf(level),
                "ends_at",
                endsAt);
    }

    private static RowChange row(String table, Kind kind, String... columns) {
        final Map<String, String> row = new HashMap<>();
        for (int i = 0; i < columns.length; i += 2) {
            row.put(columns[i], columns[i + 1]);
        }
        return RowChange.builder().table(table).kind(kind).columns(row).build();
    }
}
