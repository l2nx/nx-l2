/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;

/** Asks in each round for the badges for a territory war that is over; they are given once. */
final class BadgeClient extends TownClient {
    static final String NAME = "crashbadge";
    static final int BADGE = 13_757;
    /** Seven for the time in the war, one for the ward of the territory. */
    static final int BADGES = 8;

    static final int ADENA = BADGES * 5_000;

    /** In Gludio, whose castle has an owner: without one nobody stands there. */
    private static final int MANAGER = 36_490;

    static final String PLACE = "x = -12250, y = 122690, z = -3088";
    private static final int TERRITORY = 81;
    private static final int MINUTES_IN_THE_WAR = 80;
    /** A second without a fraction; which one does not matter. */
    private static final long WAR_STARTED_AT_MS = 1_800_000_000_000L;
    /** Only who has changed the class twice is asked in. */
    private static final int GLADIATOR = 2;

    private static final int LEVEL = 40;
    private static final long EXPERIENCE = 15_422_929;

    private static final String SCRIPT = "Script TerritoryManagers ";
    private static final String QUEST = "CalcRewards";
    private static final String RECEIVE = "ReceiveRewards";
    private static final String GIVEN = "Here it is.";
    private static final String NOTHING_LEFT = "I have nothing else to offer you";

    private static final int PAGE = 0x19;
    private static final int PAUSE_MS = 500;
    private static final long PATIENCE_NANOS = TimeUnit.SECONDS.toNanos(30);

    private final SplittableRandom random;
    private String page = "";
    private long askedAt;
    private boolean answered;

    BadgeClient(EventLoop loop, SplittableRandom random) {
        super(loop, NAME, null, 0);
        this.random = random;
    }

    /** No server is running. */
    static void store(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                UPDATE game.characters
                SET class_id = %2$d, base_class_id = %2$d, character_level = %3$d, exp = %4$d WHERE name = '%1$s';
                INSERT INTO game.global_variables (name, content) VALUES ('lastTWStartDate', '%7$d')
                ON CONFLICT (name) DO UPDATE SET content = excluded.content;
                INSERT INTO game.character_territory_points (
                    character_id, war_started_at, territory_id, player_kill_count, quest_count, npc_kill_count,
                    catapult_kill_count, ward_count, online_minutes)
                SELECT id, to_timestamp(%7$d / 1000), %5$d, 0, 0, 0, 0, 0, %6$d FROM game.characters WHERE name = '%1$s'\
                """.formatted(
                            NAME, GLADIATOR, LEVEL, EXPERIENCE, TERRITORY, MINUTES_IN_THE_WAR, WAR_STARTED_AT_MS));
        }
    }

    /** Called on the event loop. */
    void play() {
        turnLater(this::ask, random.nextInt(10_000));
    }

    /** Called on the event loop. Whether the badges were given, or none are left. */
    boolean isAnswered() {
        return answered;
    }

    private void ask() {
        askedAt = System.nanoTime();
        clickNpc(MANAGER);
        clickNpc(MANAGER);
        turnLater(this::read, PAUSE_MS);
    }

    private void read() {
        if (page.contains(GIVEN) || page.contains(NOTHING_LEFT)) {
            answered = true;
            return;
        }
        if (System.nanoTime() - askedAt > PATIENCE_NANOS) {
            throw new IllegalStateException(NAME + " got no answer about the badges, the last page is " + page);
        }
        if (page.contains(RECEIVE)) {
            followScript(SCRIPT + RECEIVE);
        } else if (page.contains(QUEST)) {
            followScript(SCRIPT + QUEST);
        }
        page = "";
        turnLater(this::read, PAUSE_MS);
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        if (opcode == PAGE) {
            own.skipBytes(Integer.BYTES); // the NPC
            page = Wire.readString(own);
        }
    }
}
