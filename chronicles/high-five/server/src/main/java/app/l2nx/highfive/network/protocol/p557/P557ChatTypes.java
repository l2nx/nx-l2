/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557;

import app.l2nx.highfive.chat.ChatType;
import java.util.List;
import java.util.Set;

/** The chat channels both the 557 client and the game have, by the client's code. */
public final class P557ChatTypes {
    private static final List<ChatType> BY_CODE = List.of(
            ChatType.GENERAL,
            ChatType.SHOUT,
            ChatType.WHISPER,
            ChatType.PARTY,
            ChatType.CLAN,
            ChatType.GM,
            ChatType.PETITION_PLAYER,
            ChatType.PETITION_GM,
            ChatType.TRADE,
            ChatType.ALLIANCE,
            ChatType.ANNOUNCEMENT,
            ChatType.BOAT,
            ChatType.FRIEND,
            ChatType.MSNCHAT,
            ChatType.PARTYMATCH_ROOM,
            ChatType.PARTYROOM_COMMANDER,
            ChatType.PARTYROOM_ALL,
            ChatType.HERO_VOICE,
            ChatType.CRITICAL_ANNOUNCE,
            ChatType.SCREEN_ANNOUNCE,
            ChatType.BATTLEFIELD,
            ChatType.MPCC_ROOM,
            ChatType.NPC_GENERAL,
            ChatType.NPC_SHOUT);
    // Whispers of NPCs, the world channel and the universal one.
    private static final Set<Integer> CLIENT_ONLY = Set.of(24, 25, 29);

    static {
        if (!Set.copyOf(BY_CODE).equals(Set.of(ChatType.values()))) {
            throw new IllegalStateException("Chat types without a code of the 557 client: " + BY_CODE);
        }
    }

    private P557ChatTypes() {}

    public static int code(ChatType type) {
        return BY_CODE.indexOf(type);
    }

    /** @return {@code null} for a code the game has no channel for */
    public static ChatType type(int code) {
        return ((code >= 0) && (code < BY_CODE.size())) ? BY_CODE.get(code) : null;
    }

    public static boolean isClientOnly(int code) {
        return CLIENT_ONLY.contains(code);
    }
}
