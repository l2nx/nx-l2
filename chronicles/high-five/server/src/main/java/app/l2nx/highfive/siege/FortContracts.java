/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.partition.WorldPartition;
import org.springframework.stereotype.Component;

/** The contract an ambassador of a castle offers to the owner of a fortress, and which fortresses are bound by one. */
@Component
public class FortContracts {
    /** What the owner has said, in the order a fortress stores it. */
    public enum Answer {
        NONE,
        REFUSED,
        SIGNED
    }

    /** Whether any fortress has bound itself to the castle. */
    public boolean hasAny(int castleId) {
        WorldPartition.assertOwner();
        return FortManager.getInstance().getForts().stream().anyMatch(fort -> fort.getContractedCastleId() == castleId);
    }

    /** @return {@code null} when the NPC stands in no fortress or for no castle */
    public Castle castleOf(Npc ambassador) {
        final Fort fort = ambassador.getFort();
        return fort == null ? null : fort.getCastleByAmbassador(ambassador.getId());
    }

    public boolean mayAnswer(Player player, Npc ambassador) {
        return player.isClanLeader()
                && (player.getClan() == ambassador.getFort().getOwnerClan());
    }

    public Answer answerTo(Npc ambassador) {
        return Answer.values()[ambassador.getFort().getFortState()];
    }

    public Answer answerOf(int fortress) {
        return Answer.values()[FortManager.getInstance().getFortById(fortress).getFortState()];
    }

    public void answer(Npc ambassador, Answer answer) {
        final Fort fort = ambassador.getFort();
        fort.setFortState(answer.ordinal(), fort.getCastleIdByAmbassador(ambassador.getId()));
    }
}
