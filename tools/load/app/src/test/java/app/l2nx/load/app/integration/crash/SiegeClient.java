/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import io.netty.channel.EventLoop;

/** The leader of a clan that attacks a castle and puts up its headquarters, or its owner with an outpost in a territory war. */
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

    static final int GEMSTONE_OF_AN_OUTPOST = 2_132;
    /** What an outpost costs, which the owner of a castle builds in a territory war at the same place. */
    static final int GEMSTONES_OF_AN_OUTPOST = 120;

    /** The gate a game master fells, and the tower. */
    static final int GATE = 23_220_001;

    static final int CONTROL_TOWER = 13_002;

    private static final int BUILD_HEADQUARTERS = 247;
    private static final int BUILD_OUTPOST = 844;
    private static final int USE_SKILL = 0x39;

    SiegeClient(EventLoop loop) {
        this(loop, NAME);
    }

    SiegeClient(EventLoop loop, String name) {
        super(loop, name, null, 0);
    }

    /** Called on the event loop. The server refuses it outside of the siege, and while one stands. */
    void buildHeadquarters() {
        useSkill(BUILD_HEADQUARTERS);
    }

    /** The same outside of a territory war. */
    void buildOutpost() {
        useSkill(BUILD_OUTPOST);
    }

    private void useSkill(int skill) {
        write(out -> out.writeByte(USE_SKILL).writeIntLE(skill).writeIntLE(0).writeByte(0));
    }
}
