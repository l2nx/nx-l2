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
 * @param npcId the NPC of the whole case, also of a move that does nothing to it
 * @param health percent the NPC has left at a hit or a cast, {@code null} for any other move
 * @param skillId {@code null} for a hit with the weapon
 * @param weaponId {@code null} unless a weapon is taken in hand
 */
@Builder(toBuilder = true)
record QuestMove(
        Kind kind,
        int npcId,
        boolean brought,
        String event,
        Integer health,
        Integer skillId,
        Integer weaponId,
        Long millis) {
    enum Kind {
        TALK,
        /** Clicks the NPC, which answers with a page of the quest instead of its own. */
        FIRST_TALK,
        LINK,
        KILL,
        /** Takes a weapon in hand before a fight. */
        WIELD,
        HIT,
        /** Hits until the NPC is gone or has had enough of them. */
        HIT_ON,
        /** Casts a skill at the NPC, which sees it. */
        CAST,
        /** Lets time pass, and with it the timers of the quest run out. */
        WAIT
    }

    static QuestMove of(Kind kind, int npcId) {
        return builder().kind(kind).npcId(npcId).build();
    }

    static QuestMove hit(int npcId, int health) {
        return of(Kind.HIT, npcId).toBuilder().health(health).build();
    }

    static QuestMove cast(int npcId, int skillId, int health) {
        return of(Kind.CAST, npcId).toBuilder().skillId(skillId).health(health).build();
    }

    static QuestMove wield(int npcId, int weaponId) {
        return of(Kind.WIELD, npcId).toBuilder().weaponId(weaponId).build();
    }

    static QuestMove waitFor(long millis) {
        return of(Kind.WAIT, 0).toBuilder().millis(millis).build();
    }

    /** The same at the NPC the script itself has brought. */
    QuestMove atBrought() {
        return toBuilder().brought(true).build();
    }

    QuestMove withSkill(int skillId) {
        return toBuilder().skillId(skillId).build();
    }

    QuestMove link(String event) {
        return toBuilder().kind(Kind.LINK).event(event).build();
    }

    @Override
    public String toString() {
        return switch (kind) {
            case TALK -> "talk " + npc();
            case FIRST_TALK -> "first talk " + npc();
            case LINK -> event;
            case KILL -> "kill " + npc();
            case WIELD -> "wield " + weaponId;
            case HIT -> "hit " + npc() + " at " + health + "%" + (skillId == null ? "" : " with skill " + skillId);
            case HIT_ON -> "hit on " + npc();
            case CAST -> "cast " + skillId + " on " + npc() + " at " + health + "%";
            case WAIT -> "wait " + millis + " ms";
        };
    }

    private String npc() {
        return brought ? "brought " + npcId : String.valueOf(npcId);
    }
}
