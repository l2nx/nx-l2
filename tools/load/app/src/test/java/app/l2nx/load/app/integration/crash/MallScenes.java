/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldPurchases;
import app.l2nx.load.app.integration.server.LocalServers;
import app.l2nx.load.protocol.p267.P267Protocol;
import io.netty.channel.EventLoop;
import java.io.IOException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;

/** A customer buys in the item mall and at the community board, all the time. */
@RequiredArgsConstructor
final class MallScenes {
    private static final long ADENA = 1_000_000_000;
    private static final long POINTS = 1_000_000;
    private static final long COINS = 1_000_000;
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;
    private boolean takesCoins;

    static void configure(LocalServers servers) throws IOException {
        servers.configureGame("General.ini", Map.of("EnablePrimeShop", "True"));
        servers.configureGame(
                "Custom/CommunityBoard.ini",
                Map.of(
                        "CustomCommunityBoard",
                        "True",
                        "CommunityPremiumSystem",
                        "True",
                        "CommunityPremiumPricePerDay",
                        String.valueOf(MallLaws.PRICE_OF_A_DAY)));
    }

    /** No server is running. The account has premium already, so that bought days begin where it ends and not now. */
    void store() throws SQLException {
        execute("""
            DELETE FROM game.items USING game.characters
            WHERE owner_id = characters.id AND characters.name = '%s'
            """.formatted(MallClient.NAME));
        SeededItems.store(connection, MallClient.NAME, Map.of(SeededItems.ADENA, ADENA, MallLaws.COIN, COINS));
        execute("""
            INSERT INTO game.account_variables (account_id, name, content)
            SELECT account_id, '%s', '%d' FROM game.characters WHERE name = '%s'
            """.formatted(MallLaws.POINTS, POINTS, MallClient.NAME));
        execute("""
            INSERT INTO game.account_premiums (account_id, ends_at)
            SELECT account_id, '%s' FROM game.characters WHERE name = '%s'
            """.formatted(MallLaws.PREMIUM_BEFORE, MallClient.NAME));
    }

    /** No server is running. From the next one on the item mall takes coins instead of the points of the account. */
    void takeCoins(LocalServers servers) throws IOException {
        servers.configureGame("General.ini", Map.of("PrimeShopItemId", String.valueOf(MallLaws.COIN)));
        takesCoins = true;
    }

    boolean hasTakenCoins() throws SQLException {
        return stored().coins() < COINS;
    }

    MallClient enter(P267Protocol protocol) throws Exception {
        final MallClient customer = new MallClient(loop, random.split(), takesCoins);
        customer.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        final HeldPurchases stored = stored();
        loop.submit(() -> customer.begin(stored)).sync();
        return customer;
    }

    HeldPurchases stored() throws SQLException {
        return HeldPurchases.builder()
                .points(count("SELECT v.content::bigint FROM game.account_variables v JOIN game.characters c"
                        + " ON c.account_id = v.account_id WHERE c.name = '%s' AND v.name = '%s'"
                                .formatted(MallClient.NAME, MallLaws.POINTS)))
                .coins(countOf(MallLaws.COIN))
                .adena(countOf(SeededItems.ADENA))
                .pieces(countOf(MallLaws.PIECE))
                .days(count("SELECT extract(day FROM p.ends_at - '%s'::timestamptz) FROM game.account_premiums p"
                                .formatted(MallLaws.PREMIUM_BEFORE)
                        + " JOIN game.characters c ON c.account_id = p.account_id WHERE c.name = '%s'"
                                .formatted(MallClient.NAME)))
                .build();
    }

    private long countOf(int templateId) throws SQLException {
        return count("""
            SELECT coalesce(sum(i.count), 0) FROM game.items i JOIN game.characters c ON c.id = i.owner_id
            WHERE c.name = '%s' AND i.item_template_id = %d
            """.formatted(MallClient.NAME, templateId));
    }

    private long count(String query) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery(query)) {
            row.next();
            return row.getLong(1);
        }
    }

    private void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
