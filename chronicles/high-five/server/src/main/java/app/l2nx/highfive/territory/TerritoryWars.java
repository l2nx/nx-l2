/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.territory.view.TerritoryView;
import app.l2nx.highfive.util.LocationUtil;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** The war for the nine territories. A territory is named by its number, 81 to 89. */
@Component
@RequiredArgsConstructor
public class TerritoryWars {
    private static final int NEAR = 2_000;

    private final TerritoryWarManager manager;

    /** Whether the fight itself is on, not only the channel around it. */
    public boolean isOn() {
        return manager.isTWInProgress();
    }

    /** @return the territory the player fights for now, 0 for none */
    public int territoryOf(Player player) {
        return manager.getRegisteredTerritoryId(player);
    }

    /** Everybody in the game who fights, each once. */
    public List<Player> fighters() {
        return manager.fighters();
    }

    /** Also who fights no more, or never did. */
    public List<Player> everybodyInTheGame() {
        return manager.everybodyInTheGame();
    }

    /** The NPCs of the territory that stand there now. */
    public List<Npc> standingNpcs(int territory) {
        return manager.standingNpcs(territory);
    }

    /**
     * Whether the fall of the player counts in the war: the two fight for two territories and are not of one party. Beyond that by the rules
     * for any other victory over a player ({@code l2nx.pvp.anti-feed}).
     *
     * @param killer a player or what acts for one, or an NPC
     */
    public boolean isVictory(Creature killer, Player fallen) {
        final Player player = killer.controller();
        final int beaten = territoryOf(fallen);
        return (player != null)
                && (beaten != 0)
                && fightsAgainst(player, beaten)
                && ((player.getParty() == null) || (player.getParty() != fallen.getParty()))
                && AntiFeedManager.getInstance().check(killer, fallen);
    }

    /**
     * Who gets the credit when somebody or something of a territory falls: of the party of the player everyone near the killer, without a party
     * the player, however far the servitor is. Each of them fights for another territory than the beaten one.
     *
     * @param killer a player, or what acts for one
     */
    public List<Player> victors(Creature killer, int beaten) {
        final Player player = killer.controller();
        final Party party = player.getParty();
        if (party == null) {
            return fightsAgainst(player, beaten) ? List.of(player) : List.of();
        }
        return party.getMembers().stream()
                .filter(member ->
                        fightsAgainst(member, beaten) && LocationUtil.checkIfInRange(NEAR, killer, member, false))
                .toList();
    }

    private boolean fightsAgainst(Player player, int territory) {
        final int own = territoryOf(player);
        return (own != 0) && (own != territory);
    }

    /** One point for the territory the player fights for; only for who fights. */
    public void givePoint(Player player, WarPoint point) {
        manager.givePoint(player, point);
    }

    /**
     * An NPC of the territory has fallen and does not come back in this war: the badges of all fighters of another territory count what its
     * players have slain.
     */
    public void countFallen(Player killer, Npc fallen, int territory) {
        manager.countFallen(killer, fallen, territory);
    }

    /** The NPCs in the castle of the territory go, and its gates open, unless it has a siege of its own. */
    public void breakCatapult(int territory) {
        manager.territoryCatapultDestroyed(territory - TerritoryView.FIRST_ID);
    }

    /** All of the clans that take part read the line at once; the fighters get the experience one after the other. */
    public void announce(ViewEvent line, int exp, int sp) {
        manager.announceToParticipants(line, exp, sp);
    }

    /** The ward the player carries, if any, has come to the outpost; only that of their own territory takes it. */
    public void bringWardHome(Player carrier, Npc outpost) {
        manager.bringWardHome(carrier, outpost);
    }

    /** @return {@code null} for who fought for nobody in the last war, or has taken the reward */
    public @Nullable WarReward rewardOf(Player player) {
        final int[] territoryAndBadges = manager.calcReward(player);
        if (territoryAndBadges[0] == 0) {
            return null;
        }
        final int castleId = territoryAndBadges[0] - TerritoryView.FIRST_ID;
        return new WarReward(
                castleId, CastleManager.getInstance().getCastleById(castleId).getName(), territoryAndBadges[1]);
    }
}
