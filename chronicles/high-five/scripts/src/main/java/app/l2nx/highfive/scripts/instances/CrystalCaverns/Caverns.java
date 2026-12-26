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
package app.l2nx.highfive.scripts.instances.CrystalCaverns;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryRefusals;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class Caverns {
    private static final int GUIDE_BEHIND_A_BOSS = 32280;

    private static final int CONTAMINATED_CRYSTAL = 9690;
    private static final int WHITE_SEED_OF_EVIL_SHARD = 9597;
    private static final int BLACK_SEED_OF_EVIL_SHARD = 9598;

    private static final EntryRule NEAR_THE_LEADER = EntryRule.near(1_000);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);

    private final Parties parties;
    private final Items items;
    private final Spawns spawns;

    /** Tells the player what is missing. */
    boolean leadsAParty(Player player) {
        if (player.isGM()) {
            return true;
        }
        if (player.getParty() == null) {
            player.tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            return false;
        }
        if (!parties.leadsParty(player)) {
            player.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return false;
        }
        return true;
    }

    /** Tells what is missing itself. The items are only checked, not taken. */
    boolean mayGoOn(Player leader, int... itemIds) {
        if (leader.isGM()) {
            return true;
        }
        if (!leadsAParty(leader)) {
            return false;
        }

        final EntryRule hasTheItems = EntryRule.meeting(
                member -> items.hasAll(member, itemIds),
                MessageKey.C1_S_ITEM_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED);
        final ViewEvent refusal = parties.partyOf(leader).stream()
                .flatMap(member -> Stream.of(hasTheItems, NEAR_THE_LEADER).map(rule -> rule.refusalOf(leader, member)))
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
        if (refusal != null) {
            EntryRefusals.tell(leader, leader.getParty(), refusal);
        }
        return refusal == null;
    }

    /** @param crystal the item each of the party inside gets for a Contaminated Crystal */
    void slain(ReflectionScope<?> scope, Kill kill, int crystal, Location guide) {
        final Npc boss = kill.npc();
        scope.endIn(boss, TIME_TO_LEAVE);
        spawns.spawn(GUIDE_BEHIND_A_BOSS, guide, boss.getInstanceId());

        for (Player member : partyInside(scope, kill)) {
            // Not an exchange: that refuses a full bag, and the boss is slain once.
            if (items.take(member, CONTAMINATED_CRYSTAL, 1)) {
                items.collect(member, crystal, 1);
            }
        }
        handOutShards(scope, kill);
    }

    void handOutShards(ReflectionScope<?> scope, Kill kill) {
        final int count =
                Math.max((int) GameSettings.RATES.get().drop().chance().monster(), 1);
        for (Player member : partyInside(scope, kill)) {
            final boolean isWhite = ClockBridge.random().nextBoolean();
            items.collect(member, isWhite ? WHITE_SEED_OF_EVIL_SHARD : BLACK_SEED_OF_EVIL_SHARD, count);
        }
    }

    private List<Player> partyInside(ReflectionScope<?> scope, Kill kill) {
        final List<Player> inside = scope.playersInside(kill.npc());
        return parties.partyOf(kill.player()).stream().filter(inside::contains).toList();
    }
}
