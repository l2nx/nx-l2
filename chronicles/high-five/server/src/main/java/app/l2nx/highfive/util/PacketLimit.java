/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.util;

/**
 * How often one client may send what costs far more than it takes to send: each kind has a limit of its own, so turning
 * around takes nothing from gestures. The numbers are above what a person does and below the 100 packets a second the
 * network lets through.
 */
public enum PacketLimit {
    /** Everything together that the viewers get, for a client that uses all the kinds at once. */
    SHOWN(30, 15, 1),
    /** Two packets for each touch of a turning key. */
    ROTATION(20, 10, 1),
    GESTURE(20, 10, 1),
    /** A step on the deck of a boat or an airship. */
    DECK(20, 10, 1),
    TITLE(5, 1, 1),
    /**
     * An item out of the own bag or that of the pet. All 17 worn pieces changed by macros go through at once, and it takes
     * nothing from the other limits, for a fight goes on after them.
     */
    USE_ITEM(20, 10, 1),
    /** A leader, a way to share, a party room: everybody in the party or the room is told. Leaving asks for nothing. */
    GROUP_CHANGE(10, 1, 1),
    /** Opens a window in front of another player: a leader can invite a whole party one after another. */
    QUESTION(8, 1, 3),
    /** A line of the general, shout and trade chat, or to a whole side of a territory war. */
    CHAT(5, 2, 1),
    /** A whisper or a line to a party or a clan; the 12 commands of a macro may all be lines. */
    GROUP_CHAT(12, 3, 1),
    /** A war, a rank, a subunit, an expelled member: the whole clan gets its member list again. */
    CLAN_ACTION(2, 1, 1),
    /** Stored, and every member of the clan or the alliance shows it to everybody around. */
    CREST(3, 1, 10),
    /** The client gets everything around it once more; two at once are more than a connection may owe. */
    SURROUNDINGS(1, 1, 3),
    /** The whole inventory, each time its window opens. */
    INVENTORY(10, 4, 1),
    /** A look at one skill of a trainer: the server goes through all he teaches. */
    SKILL_TO_LEARN(20, 10, 1),
    /** A query to the database, or a list of everybody. */
    COSTLY_READ(5, 1, 1);

    final int burst;
    final int tokens;
    final int seconds;

    PacketLimit(int burst, int tokens, int seconds) {
        this.burst = burst;
        this.tokens = tokens;
        this.seconds = seconds;
    }

    boolean isShown() {
        return switch (this) {
            case ROTATION, GESTURE, DECK, TITLE, CHAT -> true;
            default -> false;
        };
    }
}
