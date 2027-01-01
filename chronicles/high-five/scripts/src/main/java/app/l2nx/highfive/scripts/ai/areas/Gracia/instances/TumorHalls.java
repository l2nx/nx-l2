/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What the Halls of Erosion and the Hearts of Infinity have in common: who may enter, the wards, the tumors and the ways through them. */
@Component
@RequiredArgsConstructor
public class TumorHalls {
    public static final int TUMOR = 18708;
    public static final int DESTROYED_TUMOR = 32535;
    public static final int TEAR_OF_A_FREED_SOUL = 13797;

    private static final int FEWEST_TEARS = 2;
    private static final int MOST_TEARS = 5;
    private static final int MOST_MONSTERS_OF_A_WARD = 4;
    private static final int LEAST_LEVEL = 75;
    private static final int MOST_LEVEL = 85;
    private static final int NEAR_THE_LEADER = 1000;
    private static final int GOES_ALONG = 500;
    private static final Duration LINE_STAYS = Duration.ofSeconds(8);

    private final Parties parties;
    private final Spawns spawns;
    private final Drops drops;
    private final Movements movements;
    private final Scenes scenes;

    /** As {@link #enter(Player, ReflectionScope, Location, int, int, MessageKey, EntryRule...)}, with the line of the Halls of Erosion. */
    public EntryOutcome enter(
            Player leader, ReflectionScope<?> hall, Location entrance, int least, int most, EntryRule... more) {
        return enter(
                leader,
                hall,
                entrance,
                least,
                most,
                MessageKey.YOU_CANNOT_ENTER_BECAUSE_YOU_ARE_NOT_ASSOCIATED_WITH_THE_CURRENT_COMMAND_CHANNEL,
                more);
    }

    /**
     * For the command channel of the leader.
     *
     * @param least so many players have to enter together
     * @param most no more players than that
     * @param withoutChannel what the leader of a party reads that is in no command channel
     * @param more what the hall asks for beside the size of the channel, the level and a place near the leader
     */
    public EntryOutcome enter(
            Player leader,
            ReflectionScope<?> hall,
            Location entrance,
            int least,
            int most,
            MessageKey withoutChannel,
            EntryRule... more) {
        final List<Player> raid = parties.raidOf(leader);
        final boolean fits = (raid.size() >= least) && (raid.size() <= most);
        final EntryRule size = (_, _) ->
                fits ? null : MessageShown.of(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
        final Stream<EntryRule> common = Stream.of(
                size,
                EntryRule.fromLevel(LEAST_LEVEL),
                EntryRule.upToLevel(MOST_LEVEL),
                EntryRule.near(NEAR_THE_LEADER));
        return hall.enterTogether(
                leader,
                raid,
                entrance,
                player -> mayBegin(player, withoutChannel),
                Stream.concat(common, Stream.of(more)).toArray(EntryRule[]::new));
    }

    private boolean mayBegin(Player player, MessageKey withoutChannel) {
        final MessageKey refusal = player.isGM() ? null : refusalOf(player, withoutChannel);
        if (refusal != null) {
            player.tell(refusal);
        }
        return refusal == null;
    }

    private MessageKey refusalOf(Player player, MessageKey withoutChannel) {
        final Party party = player.getParty();
        if (party == null) {
            return MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER;
        }
        if (!parties.leadsParty(player)) {
            return MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER;
        }
        if (!party.isInCommandChannel()) {
            return withoutChannel;
        }
        return parties.leadsRaid(player) ? null : MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER;
    }

    /**
     * One to four of these monsters appear where the ward stands; what becomes of the ward is up to the hall. Each player who reaches it is
     * told of by an event of their own, and only the first finds it standing.
     */
    public void spring(Npc ward, int... monsters) {
        if (ward.isDead() || !ward.isSpawned()) {
            return;
        }
        final Location place = ward.getLocation();
        for (int there = 0; there <= ClockBridge.random().nextInt(MOST_MONSTERS_OF_A_WARD); there++) {
            final int kind = monsters[ClockBridge.random().nextInt(monsters.length)];
            spawns.spawn(kind, place, ward.getInstanceId());
        }
    }

    /** @return the destroyed tumor in the place of the living one */
    public Npc destroy(Kill kill) {
        final int tears = FEWEST_TEARS + ClockBridge.random().nextInt(MOST_TEARS - FEWEST_TEARS + 1);
        drops.drop(kill.npc(), kill.player(), TEAR_OF_A_FREED_SOUL, tears);
        return replace(kill.npc(), DESTROYED_TUMOR);
    }

    /** @return the living tumor in the place of the destroyed one */
    public Npc revive(Npc destroyed) {
        return replace(destroyed, TUMOR);
    }

    private Npc replace(Npc tumor, int npcId) {
        final Location place = tumor.getLocation();
        spawns.despawn(tumor);
        return spawns.spawn(npcId, place, tumor.getInstanceId());
    }

    /**
     * The party goes through a destroyed tumor and comes out of one of them by chance, for a tear of its leader. For anybody else nothing
     * happens.
     *
     * @param fewest so many tumors have to be destroyed
     */
    public void lead(Player leader, ReflectionScope<?> hall, int fewest) {
        if (!leadsAParty(leader)) {
            return;
        }
        final List<Npc> destroyed = hall.findAll(leader, DESTROYED_TUMOR);
        if ((destroyed.size() < fewest)
                || !Items.charge(ItemProcessType.FEE, leader, TEAR_OF_A_FREED_SOUL, 1, leader)) {
            return;
        }

        final Location way =
                destroyed.get(ClockBridge.random().nextInt(destroyed.size())).getLocation();
        show(
                leader,
                hall,
                NpcStringId.S1_S_PARTY_HAS_MOVED_TO_A_DIFFERENT_LOCATION_THROUGH_THE_CRACK_IN_THE_TUMOR,
                leader.getName());
        takeAlong(leader, way, GOES_ALONG);
    }

    /** One alone leads none. */
    public boolean leadsAParty(Player player) {
        return (player.getParty() != null) && parties.leadsParty(player);
    }

    /**
     * Those of the party who live and are near its leader come to the place together.
     *
     * @param place in the reflection of the leader, whichever it names itself
     * @param reach how far from the leader they may be
     */
    public void bring(Player leader, Location place, int reach) {
        takeAlong(
                leader,
                new Location(place.getX(), place.getY(), place.getZ(), place.getHeading(), leader.getInstanceId()),
                reach);
    }

    private void takeAlong(Player leader, Location place, int reach) {
        leader.getParty().membersNear(leader, reach).forEach(member -> movements.teleportNear(member, place));
    }

    /** Those who were let in and stand in the hall now: who has left it has no share in its victory, and neither has a visitor. */
    public List<Player> membersInside(WorldObject inside, ReflectionScope<?> hall) {
        final List<Player> there = hall.playersInside(inside);
        return hall.members(inside).stream().filter(there::contains).toList();
    }

    /** A line on the screen of everybody who was let in, also of those who are still on their way. */
    public void showToMembers(WorldObject inside, ReflectionScope<?> hall, NpcStringId line, String... parameters) {
        scenes.forPlayers(hall.members(inside)).screenLine(line, LINE_STAYS, parameters);
    }

    /** A line on the screen of everybody in the hall. */
    public void show(WorldObject inside, ReflectionScope<?> hall, NpcStringId line, String... parameters) {
        scenes.forPlayers(hall.playersInside(inside)).screenLine(line, LINE_STAYS, parameters);
    }
}
