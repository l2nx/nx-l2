/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import lombok.Builder;

/**
 * One thing the player does.
 *
 * @param event {@code null} unless a link is followed
 */
@Builder(toBuilder = true)
record QuestMove(Kind kind, int npcId, String event) {
    enum Kind {
        TALK,
        /** Clicks the NPC, which answers with a page of the quest instead of its own. */
        FIRST_TALK,
        LINK,
        KILL
    }

    static QuestMove of(Kind kind, int npcId) {
        return builder().kind(kind).npcId(npcId).build();
    }

    QuestMove link(String event) {
        return toBuilder().kind(Kind.LINK).event(event).build();
    }

    @Override
    public String toString() {
        return switch (kind) {
            case TALK -> "talk " + npcId;
            case FIRST_TALK -> "first talk " + npcId;
            case LINK -> event;
            case KILL -> "kill " + npcId;
        };
    }
}
