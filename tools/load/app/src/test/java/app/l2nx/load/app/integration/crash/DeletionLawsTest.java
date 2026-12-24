/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.RowChange.Kind;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DeletionLawsTest {
    private static final String NAME = "crashdoomeda";
    private static final String FRIEND = "friend";

    private final DeletionLaws laws = new DeletionLaws(List.of(NAME));
    private int commits;

    @BeforeEach
    void aCharacterWithThingsAndMail() {
        commit(
                row("game.characters", Kind.INSERT, "id", "doomed", "name", NAME),
                thing(Kind.INSERT, "sword", DeletionLaws.OWNED.get(0), "doomed", null),
                thing(Kind.INSERT, "shield", DeletionLaws.OWNED.get(1), "doomed", null),
                mail("to", "doomed"),
                thing(Kind.INSERT, "gift", DeletionLaws.GIFT, null, "to"),
                mail("from", FRIEND),
                thing(Kind.INSERT, "parcel", DeletionLaws.PARCEL, null, "from"));
    }

    @Test
    void accept_shouldTakeADeletion_onceTheMailIsOnItsWayBack() {
        commit(giftGoesBack());
        commit(
                thing(Kind.DELETE, "sword", 0, null, null),
                thing(Kind.DELETE, "shield", 0, null, null),
                row("game.characters", Kind.DELETE, "id", "doomed"),
                mail("to", null));
        commit(mail("from", FRIEND));

        assertThat(laws.violation()).isEmpty();
        assertThat(laws.deleted()).isEqualTo(1);
    }

    @Test
    void accept_shouldRefuseThingsThatGoBeforeTheCharacter() {
        commit(giftGoesBack());
        commit(thing(Kind.DELETE, "sword", 0, null, null), thing(Kind.DELETE, "shield", 0, null, null));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseACharacterThatLeavesAThing() {
        commit(giftGoesBack());
        commit(thing(Kind.DELETE, "sword", 0, null, null), row("game.characters", Kind.DELETE, "id", "doomed"));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseADeletion_beforeTheMailIsOnItsWayBack() {
        commit(
                thing(Kind.DELETE, "sword", 0, null, null),
                thing(Kind.DELETE, "shield", 0, null, null),
                row("game.characters", Kind.DELETE, "id", "doomed"),
                mail("to", null));

        assertThat(laws.violation()).isPresent();
    }

    @Test
    void accept_shouldRefuseTheEndOfWhatWasSentToAnother() {
        commit(thing(Kind.DELETE, "parcel", 0, null, null));

        assertThat(laws.violation()).isPresent();
    }

    private static RowChange[] giftGoesBack() {
        return new RowChange[] {mail("back", FRIEND), thing(Kind.UPDATE, "gift", DeletionLaws.GIFT, null, "back")};
    }

    private void commit(RowChange... changes) {
        commits++;
        laws.accept(Commit.builder()
                .number(commits)
                .transactionId(commits)
                .marks(List.of())
                .changes(List.of(changes))
                .build());
    }

    private static RowChange mail(String id, String receiver) {
        return row("game.mails", Kind.UPDATE, "id", id, "sender_name", NAME, "receiver_id", receiver);
    }

    private static RowChange thing(Kind kind, String id, int templateId, String owner, String mail) {
        return row(
                "game.items",
                kind,
                "id",
                id,
                "item_template_id",
                String.valueOf(templateId),
                "owner_id",
                owner,
                "mail_id",
                mail);
    }

    private static RowChange row(String table, Kind kind, String... columns) {
        final Map<String, String> values = new HashMap<>();
        for (int i = 0; i < columns.length; i += 2) {
            values.put(columns[i], columns[i + 1]);
        }
        return RowChange.builder().table(table).kind(kind).columns(values).build();
    }
}
