/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.entity.zone.type;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.WorldLoader;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.raidboss.GrandBossManager;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.List;
import java.util.UUID;

/**
 * @author DaRkRaGe
 */
@SingleWriter
public class BossZone extends ZoneType {
    private int timeInvade;

    private final int[] oustLoc = new int[3];

    // Entry deadline in game millis per character, set by allowPlayerEntry or when it leaves the game inside. It stays
    // while the character is inside, so the entry gets one answer however often it asks; it goes when the character
    // leaves online or comes too late.
    private final Object2LongOpenHashMap<UUID> playerAllowedReEntryTimes = new Object2LongOpenHashMap<>();

    // Admitted characters in admission order; they may also re-enter after a server restart within timeInvade.
    private final ObjectLinkedOpenHashSet<UUID> playersAllowed = new ObjectLinkedOpenHashSet<>();

    public BossZone(int id) {
        super(id);
        GrandBossManager.getInstance().addZone(this);
    }

    @Override
    public void setParameter(String name, String value) {
        WorldPartition.assertOwner();
        if (name.equals("InvadeTime")) {
            timeInvade = Integer.parseInt(value);
        } else if (name.equals("oustX")) {
            oustLoc[0] = Integer.parseInt(value);
        } else if (name.equals("oustY")) {
            oustLoc[1] = Integer.parseInt(value);
        } else if (name.equals("oustZ")) {
            oustLoc[2] = Integer.parseInt(value);
        } else {
            super.setParameter(name, value);
        }
    }

    /**
     * Players without an unexpired entry time are ousted; it is set on logout (logoutTime + timeInvade) or by
     * {@link #allowPlayerEntry}. A player admitted before a restart may re-enter within timeInvade of boot.
     */
    @Override
    protected void onEnter(Creature creature) {
        if (creature instanceof Player player) {
            if (player.isGM()) {
                return;
            }

            final UUID characterId = player.getCharacterId();
            if (isAdmitted(characterId)) {
                return;
            }

            playerAllowedReEntryTimes.removeLong(characterId);
            playersAllowed.remove(characterId);
            oust(player);
        } else if (creature.isSummon()) {
            final Player player = creature.controller();
            if (player != null) {
                if (playersAllowed.contains(player.getCharacterId()) || player.isGM()) {
                    return;
                }

                oust(player);
            }

            creature.asSummon().unSummon(player);
        }
    }

    @Override
    protected void onExit(Creature creature) {
        if (creature instanceof Player player) {
            if (player.isGM()) {
                return;
            }

            if (!player.isOnline() && playersAllowed.contains(player.getCharacterId())) {
                playerAllowedReEntryTimes.put(player.getCharacterId(), ClockBridge.gameMillis() + timeInvade);
            } else {
                playersAllowed.remove(player.getCharacterId());
                playerAllowedReEntryTimes.removeLong(player.getCharacterId());
            }
        }

        if (creature.isPlayable() && hasCharactersInside()) {
            // Sending a raid home moves it, so the walk runs over a copy.
            try (Snapshot<Creature> inside = ScratchBuffers.empty()) {
                collectCharactersInside(inside);
                if (!containsPlayable(inside)) {
                    for (Creature obj : inside) {
                        if (!obj.isAttackable() || !obj.isRaid()) {
                            continue;
                        }

                        final Attackable raid = obj.asAttackable();
                        if ((raid.getSpawn() == null) || raid.isDead()) {
                            continue;
                        }

                        if (!raid.isInsideRadius2D(raid.getSpawn(), 150)) {
                            raid.returnHome();
                        }
                    }
                }
            }
        }

        if (creature.isAttackable() && creature.isRaid() && !creature.isDead()) {
            creature.asAttackable().returnHome();
        }
    }

    /** Also asked about a character that has not arrived yet: the client loads, and the zone does not hold it. */
    @Override
    public void removeCharacter(Creature creature) {
        WorldPartition.assertOwner();
        super.removeCharacter(creature);
        if ((creature instanceof Player player)
                && !player.isOnline()
                && isInsideZone(player)
                && isAdmitted(player.getCharacterId())) {
            playerAllowedReEntryTimes.put(player.getCharacterId(), ClockBridge.gameMillis() + timeInvade);
        }
    }

    private static boolean containsPlayable(List<Creature> creatures) {
        for (Creature creature : creatures) {
            if (creature.isPlayable()) {
                return true;
            }
        }

        return false;
    }

    @Override
    public void setEnabled(boolean flag) {
        WorldPartition.assertOwner();
        if (isEnabled() != flag) {
            oustAllPlayers();
        }

        super.setEnabled(flag);
    }

    public void setAllowedPlayers(List<UUID> players) {
        WorldPartition.assertOwner();
        if (players != null) {
            playersAllowed.clear();
            playersAllowed.addAll(players);
        }
    }

    /** Read-only snapshot in admission order. */
    public List<UUID> getAllowedPlayers() {
        WorldPartition.assertOwner();
        return List.copyOf(playersAllowed);
    }

    public boolean isPlayerAllowed(Player player) {
        WorldPartition.assertOwner();
        if (player.isGM() || playersAllowed.contains(player.getCharacterId())) {
            return true;
        }

        oust(player);
        return false;
    }

    /**
     * The same question as {@link #onEnter}, with the same answer before the character is in the world and once it has
     * come in: neither takes the entry of one that is admitted. The time counts at the moment of the question: an entry
     * that runs out while the client loads is over.
     */
    @Override
    public Location wayOutAtEntry(Player player) {
        WorldPartition.assertOwner();
        if (isAdmitted(player.getCharacterId())) {
            return null;
        }
        return hasPlaceBefore()
                ? new Location(oustLoc[0], oustLoc[1], oustLoc[2])
                : MapRegionData.getInstance().getTeleToLocation(player, TeleportWhereType.TOWN);
    }

    private boolean isAdmitted(UUID characterId) {
        return playersAllowed.contains(characterId)
                && (playerAllowedReEntryTimes.containsKey(characterId)
                        ? playerAllowedReEntryTimes.getLong(characterId) > ClockBridge.gameMillis()
                        : WorldLoader.getStartTime() > (ClockBridge.gameMillis() - timeInvade));
    }

    private boolean hasPlaceBefore() {
        return (oustLoc[0] != 0) && (oustLoc[1] != 0) && (oustLoc[2] != 0);
    }

    private void oust(Player player) {
        if (hasPlaceBefore()) {
            player.teleToLocation(oustLoc[0], oustLoc[1], oustLoc[2]);
        } else {
            player.teleToLocation(TeleportWhereType.TOWN);
        }
    }

    public void movePlayersTo(Location loc) {
        WorldPartition.assertOwner();
        // A teleport may take the player out of this zone, so the walk runs over a copy.
        try (Snapshot<Player> players = ScratchBuffers.empty()) {
            collectPlayersInside(players);
            Parting.sendAway(players, this::isCharacterInZone, player -> player.teleToLocation(loc));
        }
    }

    /** Who is offline is no longer on the list, so the zone sends it away when it comes. */
    @Override
    public void oustAllPlayers() {
        WorldPartition.assertOwner();
        // First: whoever is let in from now on stays.
        playerAllowedReEntryTimes.clear();
        playersAllowed.clear();
        // A teleport takes the player out of this zone, so the walk runs over a copy.
        try (Snapshot<Player> players = ScratchBuffers.empty()) {
            collectPlayersInside(players);
            // One that is teleported within the lair meanwhile does not enter it again.
            Parting.sendAwayWithLateOnes(
                    this,
                    players,
                    player -> isCharacterInZone(player) && !playersAllowed.contains(player.getCharacterId()),
                    this::oust);
        }
    }

    /** Entry is valid for {@code durationInSec} seconds; later entry ousts the player again. */
    public void allowPlayerEntry(Player player, int durationInSec) {
        WorldPartition.assertOwner();
        if (player.isGM()) {
            return;
        }

        playersAllowed.add(player.getCharacterId());
        playerAllowedReEntryTimes.put(player.getCharacterId(), ClockBridge.gameMillis() + (durationInSec * 1000));
    }

    public void removePlayer(Player player) {
        WorldPartition.assertOwner();
        if (player.isGM()) {
            return;
        }

        playersAllowed.remove(player.getCharacterId());
        playerAllowedReEntryTimes.removeLong(player.getCharacterId());
    }
}
