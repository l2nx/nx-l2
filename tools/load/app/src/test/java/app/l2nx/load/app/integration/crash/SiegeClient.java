/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import io.netty.channel.EventLoop;

/** The leader of a clan that attacks a castle and puts up its headquarters. */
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

    private static final int BUILD_HEADQUARTERS = 247;
    private static final int USE_SKILL = 0x39;

    SiegeClient(EventLoop loop) {
        super(loop, NAME, null, 0);
    }

    /** Called on the event loop. The server refuses it outside of the siege, and while one stands. */
    void buildHeadquarters() {
        write(out -> out.writeByte(USE_SKILL)
                .writeIntLE(BUILD_HEADQUARTERS)
                .writeIntLE(0)
                .writeByte(0));
    }
}
