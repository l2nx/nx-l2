/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldAirship;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.Getter;

/** The leader of a clan summons its airship, goes on board and sails off into the air, as far as it is asked to. */
final class CaptainClient extends DialogClient<HeldAirship> {
    static final String NAME = "crashpilot";
    static final int CONTROLLER = 32_605;

    private static final String SUMMON = "Script SoDController summon";
    private static final String BOARD = "Script SoDController board";

    private static final int EXTENDED = 0xFE;
    private static final int AIRSHIP_INFO = 0x60;
    private static final int ON_BOARD = 0x63;

    private static final int EXTENDED_REQUEST = 0xD0;
    private static final int WALK_ON_DECK = 0x20;
    private static final int STEER = 0x38;
    private static final int ACTION = 0x56;
    private static final int TAKE_THE_HELM = 67;
    private static final int SAIL_TO = 4;
    private static final int HELM_X = 366;
    private static final int HELM_Z = 107;

    /** The first destination is that far from the dock. */
    private static final double FAR_AWAY = 5_000;

    private static final long BETWEEN_TRIES_NANOS = TimeUnit.SECONDS.toNanos(1);
    /** The airship takes seven seconds into the dock and six out of it. */
    private static final long PATIENCE_NANOS = TimeUnit.SECONDS.toNanos(40);

    private final Stage goal;

    @Getter
    private volatile Stage stage = Stage.ASHORE;

    private boolean shown;
    private int ship;
    private long triedAt;

    enum Stage {
        ASHORE,
        SUMMONED,
        ON_BOARD,
        IN_THE_AIR
    }

    CaptainClient(EventLoop loop, Stage goal) {
        super(loop, NAME);
        this.goal = goal;
    }

    boolean isAtItsGoal() {
        return stage == goal;
    }

    @Override
    protected long patienceNanos() {
        return PATIENCE_NANOS;
    }

    @Override
    protected boolean hasMoreToDo() {
        return !isAtItsGoal();
    }

    @Override
    protected void beginTheNext() {
        if (isAtItsGoal()) {
            return;
        }
        if (stage == Stage.ASHORE) {
            talk(CONTROLLER, List.of());
        } else {
            askAtOnce(this::tryOnce, has());
        }
    }

    @Override
    protected void atTheLastPage() {
        if (isOffered(SUMMON)) {
            shown = false;
            ask(SUMMON, summoned());
        }
    }

    private HeldAirship summoned() {
        return new HeldAirship(has().paid() ? has().stones() : has().stones() - AirshipLaws.PRICE, true);
    }

    @Override
    protected void waitsForAnAnswer() {
        final boolean done = switch (stage) {
            case ASHORE -> shown && count(AirshipLaws.STONE) == summoned().stones();
            case SUMMONED -> ship != 0;
            case ON_BOARD ->
                Math.hypot(
                                position().x() - (double) AirshipLaws.SHORE_X,
                                position().y() - (double) AirshipLaws.SHORE_Y)
                        > FAR_AWAY;
            case IN_THE_AIR -> true;
        };
        if (done) {
            stage = Stage.values()[stage.ordinal() + 1];
            agreed();
        } else if (stage != Stage.ASHORE && System.nanoTime() - triedAt > BETWEEN_TRIES_NANOS) {
            tryOnce();
        }
    }

    /** The server refuses without a word while the airship is not in its dock. */
    private void tryOnce() {
        triedAt = System.nanoTime();
        if (stage == Stage.SUMMONED) {
            followScript(BOARD);
            return;
        }
        write(out -> out.writeByte(EXTENDED_REQUEST)
                .writeShortLE(WALK_ON_DECK)
                .writeIntLE(ship)
                .writeIntLE(HELM_X)
                .writeIntLE(0)
                .writeIntLE(HELM_Z)
                .writeZero(3 * Integer.BYTES));
        write(out ->
                out.writeByte(ACTION).writeIntLE(TAKE_THE_HELM).writeIntLE(0).writeByte(0));
        write(out -> out.writeByte(EXTENDED_REQUEST)
                .writeShortLE(STEER)
                .writeIntLE(SAIL_TO)
                .writeZero(2 * Integer.BYTES));
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        if (opcode != EXTENDED) {
            return;
        }
        final int number = own.readUnsignedShortLE();
        if (number == AIRSHIP_INFO) {
            shown = true;
        } else if (number == ON_BOARD && own.readIntLE() == objectId()) {
            ship = own.readIntLE();
        }
    }

    @Override
    protected String deed() {
        return "%s on its way to %s".formatted(stage, goal);
    }
}
