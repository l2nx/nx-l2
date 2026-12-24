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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CurseLawsTest {
    private final CurseLaws laws = new CurseLaws();
    private int commits;

    @BeforeEach
    void begin() {
        commit(List.of(StreamMark.CURSED_STORED), holder(0, CurseLaws.PK_KILLS));
    }

    @Test
    void accept_shouldTakeACurse_fromItsBeginningToItsEnd() {
        commit(holder(CurseLaws.KARMA_OF_THE_CURSE, 0), weapon("1"), cursed(Kind.INSERT));
        commit(holder(CurseLaws.KARMA_OF_THE_CURSE, 1), cursed(Kind.UPDATE));
        commit(holder(0, CurseLaws.PK_KILLS), weaponIsGone(), cursed(Kind.DELETE));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.curses()).isOne();
    }

    @Test
    void accept_shouldTakeAWeapon_thatLiesOnTheGround() {
        commit(holder(CurseLaws.KARMA_OF_THE_CURSE, 0), weapon("1"), cursed(Kind.INSERT));
        commit(holder(0, CurseLaws.PK_KILLS), weapon(null), cursed(Kind.DELETE));

        assertThat(laws.violation()).isEmpty();
    }

    @Test
    void accept_shouldRefuseAWeaponWithoutItsRow() {
        commit(holder(CurseLaws.KARMA_OF_THE_CURSE, 0), weapon("1"));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseACurseThatStays() {
        commit(holder(CurseLaws.KARMA_OF_THE_CURSE, 0), weapon("1"), cursed(Kind.INSERT));
        commit(weaponIsGone(), cursed(Kind.DELETE));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAnEndWithoutThePkCountOfBefore() {
        commit(holder(CurseLaws.KARMA_OF_THE_CURSE, 0), weapon("1"), cursed(Kind.INSERT));
        commit(holder(0, 0), weaponIsGone(), cursed(Kind.DELETE));

        assertThat(laws.violation()).isPresent();
    }

    private void commit(RowChange... changes) {
        commit(List.of(), changes);
    }

    private void commit(List<StreamMark> marks, RowChange... changes) {
        commits++;
        laws.accept(Commit.builder()
                .number(commits)
                .transactionId(commits)
                .marks(marks)
                .changes(List.of(changes))
                .build());
    }

    private static RowChange holder(int karma, int pkKills) {
        return row(
                "game.characters",
                Kind.UPDATE,
                "id",
                "1",
                "name",
                CurseScenes.HOLDER,
                "karma",
                String.valueOf(karma),
                "pk_kills",
                String.valueOf(pkKills));
    }

    /** @param owner {@code null} on the ground */
    private static RowChange weapon(String owner) {
        return row(
                "game.items",
                Kind.UPDATE,
                "id",
                "w",
                "owner_id",
                owner,
                "item_template_id",
                String.valueOf(CurseLaws.WEAPON));
    }

    private static RowChange weaponIsGone() {
        return row("game.items", Kind.DELETE, "id", "w");
    }

    private static RowChange cursed(Kind kind) {
        return row(
                "game.cursed_weapons",
                kind,
                "item_template_id",
                String.valueOf(CurseLaws.WEAPON),
                "character_id",
                kind == Kind.DELETE ? null : "1");
    }

    private static RowChange row(String table, Kind kind, String... namesAndValues) {
        final Map<String, String> columns = new HashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            columns.put(namesAndValues[i], namesAndValues[i + 1]);
        }
        return RowChange.builder().table(table).kind(kind).columns(columns).build();
    }
}
