/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.olympiad.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.olympiad.Participant;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import lombok.Builder;

/** The window of a participant, for the opponents and the viewers. */
@Builder(toBuilder = true)
public record OlympiadParticipantShown(
        int side, int handle, String name, int classId, int hp, int maxHp, int cp, int maxCp) implements ViewEvent {
    private static final int WHOLE = 100;

    public static OlympiadParticipantShown of(Player player) {
        return OlympiadParticipantShown.builder()
                .side(OlympiadMatches.sideOf(player))
                .handle(player.getObjectId())
                .name(player.getName())
                .classId(player.getPlayerClass().getId())
                .hp((int) player.getCurrentHp())
                .maxHp(player.getMaxHp())
                .cp((int) player.getCurrentCp())
                .maxCp(player.getMaxCp())
                .build();
    }

    public static OlympiadParticipantShown of(Participant participant) {
        if (participant.getPlayer() != null) {
            return of(participant.getPlayer());
        }
        return OlympiadParticipantShown.builder()
                .side(participant.getSide())
                .handle(participant.getObjectId())
                .name(participant.getName())
                .classId(participant.getBaseClass())
                .maxHp(WHOLE)
                .maxCp(WHOLE)
                .build();
    }
}
