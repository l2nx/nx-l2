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
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SupplyLawsTest {
    private final SupplyLaws laws = new SupplyLaws();
    private int commits;

    @BeforeEach
    void aCharacterWithSupplies() {
        commit(
                List.of(StreamMark.SUPPLIES_STORED),
                row("game.characters", Kind.INSERT, Map.of("id", "1", "name", SupplyClient.NAME)),
                item(SupplyLaws.STONE, 10),
                item(SupplyLaws.WEAPON, 1),
                item(SupplyLaws.BOX, 5),
                item(SupplyLaws.POTION, 5));
    }

    @Test
    void accept_shouldTakeEachDeed_withWhatCameOfIt() {
        commit(item(SupplyLaws.STONE, 8), attribute(12));
        commit(noItem(SupplyLaws.WEAPON), item(SupplyLaws.CRYSTAL, SupplyLaws.CRYSTALS_OF_A_WEAPON));
        commit(item(SupplyLaws.BOX, 4), item(SupplyLaws.CONTENT, SupplyLaws.CONTENTS_OF_A_BOX));
        commit(item(SupplyLaws.POTION, 4), effect("100"));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.deeds()).isEqualTo(Map.of("stones", 2, "weapons", 1, "boxes", 1, "potions", 1));
    }

    @Test
    void accept_shouldTakeAnEffectThatIsBack_onceAfterAStart() {
        commit(List.of(StreamMark.STARTING));
        commit(effect("100"));

        assertThat(laws.violation()).isEmpty();

        commit(effect("200"));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAnAttribute_withoutItsStone() {
        commit(attribute(6));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAWeapon_withoutItsCrystals() {
        commit(noItem(SupplyLaws.WEAPON));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseContents_withoutTheirBox() {
        commit(item(SupplyLaws.CONTENT, SupplyLaws.CONTENTS_OF_A_BOX));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseAnEffect_withoutItsPotion() {
        commit(effect("100"));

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

    private static RowChange attribute(int value) {
        return row(
                "game.item_elementals",
                Kind.UPDATE,
                Map.of("item_id", "item " + SupplyLaws.STONE, "element", "1", "element_value", String.valueOf(value)));
    }

    private static RowChange effect(String end) {
        return row(
                "game.character_skill_saves",
                Kind.UPDATE,
                Map.of(
                        "character_id",
                        "1",
                        "skill_id",
                        String.valueOf(SupplyLaws.EFFECT),
                        "restore_type",
                        "EFFECT",
                        "ends_at_game_ms",
                        end));
    }

    private static RowChange item(int templateId, long count) {
        return row(
                "game.items",
                Kind.UPDATE,
                Map.of(
                        "id",
                        "item " + templateId,
                        "owner_id",
                        "1",
                        "item_template_id",
                        String.valueOf(templateId),
                        "count",
                        String.valueOf(count)));
    }

    private static RowChange noItem(int templateId) {
        return row("game.items", Kind.DELETE, Map.of("id", "item " + templateId));
    }

    private static RowChange row(String table, Kind kind, Map<String, String> columns) {
        return RowChange.builder().table(table).kind(kind).columns(columns).build();
    }
}
