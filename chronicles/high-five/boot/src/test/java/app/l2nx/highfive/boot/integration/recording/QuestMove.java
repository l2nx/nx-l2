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
 * @param itemId {@code null} unless a weapon is taken in hand or an item is used
 */
@Builder(toBuilder = true)
record QuestMove(Kind kind, int npcId, String event, Integer health, Integer skillId, Integer itemId) {
    enum Kind {
        TALK,
        /** Clicks the NPC, which answers with a page of the quest instead of its own. */
        FIRST_TALK,
        LINK,
        /** Double-clicks an item of the bag. */
        USE,
        KILL,
        /** Takes a weapon in hand before a fight. */
        WIELD,
        HIT,
        /** Casts a skill at the NPC, which sees it. */
        CAST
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
        return of(Kind.WIELD, npcId).toBuilder().itemId(weaponId).build();
    }

    static QuestMove use(int npcId, int itemId) {
        return of(Kind.USE, npcId).toBuilder().itemId(itemId).build();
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
            case TALK -> "talk " + npcId;
            case FIRST_TALK -> "first talk " + npcId;
            case LINK -> event;
            case USE -> "use " + itemId;
            case KILL -> "kill " + npcId;
            case WIELD -> "wield " + itemId;
            case HIT -> "hit " + npcId + " at " + health + "%" + (skillId == null ? "" : " with skill " + skillId);
            case CAST -> "cast " + skillId + " on " + npcId + " at " + health + "%";
        };
    }
}
