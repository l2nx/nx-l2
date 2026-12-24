/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository;

import static java.util.stream.Collectors.toSet;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.io.ClassPathResource;

/**
 * A value the database refuses fails every later save of the character or the clan. So whoever adds a constraint names in
 * {@code held-constraints.txt} what keeps such a value out of memory: the constants of an enum, a test that sends a bad
 * value as the client would, or the server, which computes the value itself.
 */
class HeldConstraintsTest extends RepositoryTest {
    /**
     * Tables of residences, sieges, contests and bosses. A player reaches some of them (a tax, a bet, a seal stone), and a
     * refused row then holds up the save of the move that wrote it; they are read by hand, not listed here.
     */
    private static final Set<String> OF_THE_SERVER = Set.of(
            "airships",
            "announcements",
            "buylist_stocks",
            "castle_door_upgrades",
            "castle_functions",
            "castle_manor_procurements",
            "castle_manor_productions",
            "castle_mercenaries",
            "castle_siege_clans",
            "castle_states",
            "castle_trap_upgrades",
            "clan_hall_states",
            "cursed_weapons",
            "databasechangelog",
            "databasechangeloglock",
            "fishing_championship_entries",
            "fort_functions",
            "fort_siege_clans",
            "fort_states",
            "global_variables",
            "gracia_seeds",
            "grand_boss_states",
            "grand_boss_zone_characters",
            "hero_diary_entries",
            "heroes",
            "login_commands",
            "lotteries",
            "monster_race_bets",
            "monster_race_results",
            "olympiad_fights",
            "olympiad_nobles",
            "olympiad_nobles_eom",
            "olympiad_passes",
            "olympiad_status",
            "prime_shop_transactions",
            "punishments",
            "raid_boss_states",
            "rainbow_springs_attackers",
            "server_periods",
            "server_script_values",
            "seven_signs_festival_scores",
            "seven_signs_participants",
            "seven_signs_status",
            "siegable_clan_hall_states",
            "siegable_hall_flag_war_attacker_members",
            "territory_registrations",
            "territory_states",
            "underground_coliseum_best_teams");

    /** Tables written at once and not by the save of a character: a refused row harms no other. */
    private static final Set<String> WRITTEN_AT_ONCE = Set.of(
            "bbs_favorites",
            "crests",
            "mail_attachments",
            "mails",
            "memos",
            "petition_feedbacks",
            "value_ledger",
            "value_transactions");

    private static final Pattern LITERAL = Pattern.compile("'(\\w+)'");
    private static final List<Held> HELD = read();

    /** @param by {@code enum <class>}, {@code client <test class>#<method>} or {@code server} */
    private record Held(String table, String constraint, String by) {
        static Held parse(String line) {
            final String[] part = line.split(" \\| ");
            return new Held(part[0], part[1], part[2]);
        }

        String key() {
            return table + " | " + constraint;
        }

        boolean isBy(String kind) {
            return by.startsWith(kind + " ");
        }

        String subject() {
            return by.substring(by.indexOf(' ') + 1);
        }
    }

    private static List<Held> read() {
        try {
            return new ClassPathResource("held-constraints.txt")
                    .getContentAsString(StandardCharsets.UTF_8)
                    .lines()
                    .map(Held::parse)
                    .toList();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    // A unique index is no constraint of the catalog unless it was declared as one, so both are read as indexes.
    private static List<String> constraints() {
        return JDBC
                .sql("""
                        SELECT t.relname, pg_get_constraintdef(c.oid)
                        FROM pg_constraint c JOIN pg_class t ON t.oid = c.conrelid
                        WHERE c.contype = 'c' AND t.relnamespace = current_schema()::regnamespace
                        UNION ALL
                        SELECT t.relname, regexp_replace(pg_get_indexdef(i.indexrelid), '^.* USING btree', 'UNIQUE')
                        FROM pg_index i JOIN pg_class t ON t.oid = i.indrelid
                        WHERE i.indisunique AND NOT i.indisprimary AND t.relnamespace = current_schema()::regnamespace
                        """)
                .query((row, _) -> row.getString(1) + " | " + row.getString(2).replaceAll("\\s+", " "))
                .list()
                .stream()
                .filter(constraint -> {
                    final String table = constraint.substring(0, constraint.indexOf(' '));
                    return !OF_THE_SERVER.contains(table) && !WRITTEN_AT_ONCE.contains(table);
                })
                .toList();
    }

    @Test
    void constraints_shouldEachNameWhatKeepsABadValueOut() {
        assertThat(HELD).extracting(Held::key).containsExactlyInAnyOrderElementsOf(constraints());
        assertThat(HELD)
                .allMatch(held ->
                        held.isBy("enum") || held.isBy("client") || held.by().equals("server"));
    }

    @Test
    void textChecks_shouldAllRefuseSpacesAlone() {
        final List<String> checks = JDBC.sql("""
                        SELECT conrelid::regclass || ' | ' || pg_get_constraintdef(oid) FROM pg_constraint
                        WHERE contype = 'c' AND connamespace = current_schema()::regnamespace
                          AND pg_get_constraintdef(oid) LIKE '%<> ''''::text%'
                        """).query(String.class).list();

        assertThat(checks).isNotEmpty().allSatisfy(check -> assertThat(check).contains("(btrim("));
    }

    @ParameterizedTest
    @MethodSource("byEnum")
    void enumConstants_shouldAllBeAllowed(Held held) throws ClassNotFoundException {
        final Set<String> constants = Arrays.stream(
                        Class.forName(held.subject()).getEnumConstants())
                .map(constant -> ((Enum<?>) constant).name())
                .collect(toSet());
        final Set<String> allowed = LITERAL.matcher(held.constraint())
                .results()
                .map(literal -> literal.group(1))
                .collect(toSet());

        assertThat(allowed).containsAll(constants);
    }

    static Stream<Named<Held>> byEnum() {
        return HELD.stream().filter(held -> held.isBy("enum")).map(held -> Named.of(held.key(), held));
    }

    @ParameterizedTest
    @MethodSource("byClient")
    void clientTest_shouldExist(Held held) throws ClassNotFoundException {
        final String[] test = held.subject().split("#");

        final Class<?> type = Class.forName(test[0]);

        assertThat(Stream.concat(Stream.of(type), Stream.of(type.getDeclaredClasses()))
                        .flatMap(declaring -> Stream.of(declaring.getDeclaredMethods())))
                .anyMatch(method -> method.getName().equals(test[1]));
    }

    static Stream<Named<Held>> byClient() {
        return HELD.stream().filter(held -> held.isBy("client")).map(held -> Named.of(held.key(), held));
    }
}
