/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import io.netty.channel.EventLoop;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/** The leader of a clan that puts up a headquarters before a castle, or the outpost of its own one in a territory war. */
final class SiegeClient extends TownClient {
    static final String NAME = "crashsiege";
    static final int CASTLE = 3;
    /** The name the commands of a game master know the castle by. */
    static final String CASTLE_NAME = "Giran";

    /**
     * Where a headquarters may stand, with the outer gate and a control tower in sight. Who enters the game here in a siege
     * comes into the town instead, so a game master has to recall the client.
     */
    static final String PLACE = "x = 111700, y = 144800, z = -2850";

    static final int GEMSTONE = 2_131;
    /** What one headquarters costs. */
    static final int GEMSTONES = 300;

    /** The gate a game master fells, and the tower. */
    static final int GATE = 23_220_001;

    static final int CONTROL_TOWER = 13_002;

    /** What one outpost costs. */
    static final int GEMSTONE_OF_AN_OUTPOST = 2_132;

    static final int GEMSTONES_OF_AN_OUTPOST = 120;

    private static final int BUILD_HEADQUARTERS = 247;
    private static final int BUILD_OUTPOST = 844;
    private static final int USE_SKILL = 0x39;
    /** Longer than a save takes to come. */
    private static final long BETWEEN_REQUESTS_NANOS = TimeUnit.SECONDS.toNanos(4);

    private final EventLoop loop;

    SiegeClient(EventLoop loop, String name) {
        super(loop, name, null, 0);
        this.loop = loop;
    }

    /**
     * Not on the event loop. Asks again as a player would: a busy server lets a character arrive later than its client is told,
     * and refuses it until then. While one stands it refuses the next.
     */
    void build(String what, Runnable asking, Callable<Boolean> isStored) throws Exception {
        final AtomicLong nextAt = new AtomicLong(System.nanoTime());
        CrashRunTest.await("the " + what + " is stored", () -> {
            if (isStored.call()) {
                return true;
            }
            if (System.nanoTime() - nextAt.get() >= 0) {
                nextAt.set(System.nanoTime() + BETWEEN_REQUESTS_NANOS);
                loop.submit(asking).sync();
            }
            return false;
        });
    }

    /** Called on the event loop. The server refuses it outside of the siege, and while one stands. */
    void buildHeadquarters() {
        use(BUILD_HEADQUARTERS);
    }

    /** Called on the event loop. The same for the owner of a castle in a territory war. */
    void buildOutpost() {
        use(BUILD_OUTPOST);
    }

    private void use(int skill) {
        write(out -> out.writeByte(USE_SKILL).writeIntLE(skill).writeIntLE(0).writeByte(0));
    }
}
