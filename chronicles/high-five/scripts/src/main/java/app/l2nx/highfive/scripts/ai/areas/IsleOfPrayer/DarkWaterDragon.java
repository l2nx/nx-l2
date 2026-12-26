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
package app.l2nx.highfive.scripts.ai.areas.IsleOfPrayer;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * The reward for saving the kindred goes to the killer of the dragon or, if the killer has left the game, to a member of the party
 * the killer had when the dragon died.
 */
@RequiredArgsConstructor
public final class DarkWaterDragon implements Script {
    private static final int DRAGON = 22267;
    private static final int SHADE = 22268;
    private static final int OTHER_SHADE = 22269;
    private static final int KINDRED = 18482;
    private static final int KINDRED_WITH_THE_REWARD = 18485;
    private static final int DETRACTOR = 22270;
    private static final int OTHER_DETRACTOR = 22271;

    private static final List<Called> SHADES = List.of(
            new Called(SHADE, 100, 100),
            new Called(OTHER_SHADE, 100, -100),
            new Called(SHADE, -100, 100),
            new Called(OTHER_SHADE, -100, -100),
            new Called(SHADE, -150, 150));
    private static final List<Called> SHADES_AT_HALF_LIFE = List.of(
            new Called(OTHER_SHADE, 100, 100),
            new Called(SHADE, 100, -100),
            new Called(OTHER_SHADE, -100, 100),
            new Called(SHADE, -100, -100),
            new Called(OTHER_SHADE, -150, 150));
    private static final List<Called> FIRST_DETRACTORS = List.of(
            new Called(OTHER_DETRACTOR, 100, 100),
            new Called(DETRACTOR, 100, -100),
            new Called(OTHER_DETRACTOR, -100, 100),
            new Called(DETRACTOR, -100, -100));

    private static final Duration DETRACTOR_STAYS = Duration.ofSeconds(40);
    private static final Duration UNTIL_THE_REWARD = Duration.ofMinutes(2);
    private static final Duration BETWEEN_DOSES = Duration.ofSeconds(3);
    private static final int DOSE = 500;

    private final Death death;
    private final Drops drops;
    private final NpcAi ai;
    private final Parties parties;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);
    private final ScriptState<Rescue> rescues = ScriptState.of(Rescue.class, Rescue::new);

    private record Called(int npcId, int east, int south) {}

    private static final class Fight {
        private boolean hasBegun;
        private boolean isAtHalfLife;
        private List<Integer> partyOfTheLastBlowHandles = List.of();
    }

    private static final class Rescue {
        private List<Integer> rescuerHandles = List.of();
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(DRAGON).attack(this::rememberTheParty).attack(this::callShades).kill(this::freeTheKindred);
        on.npc(KINDRED).spawn(this::beginTheRescue);
    }

    /** The killing blow is the last attack told; by the time the kill is told, the killer may have left the party. */
    private void rememberTheParty(Attack attack) {
        fights.of(attack.npc()).partyOfTheLastBlowHandles = parties.partyOf(attack.player()).stream()
                .map(Player::getObjectId)
                .toList();
    }

    private void callShades(Attack attack) {
        final Npc dragon = attack.npc();
        final Fight fight = fights.of(dragon);
        if (!fight.hasBegun) {
            fight.hasBegun = true;
            sendShades(dragon, SHADES, attack.attacker());
        } else if (!fight.isAtHalfLife && (dragon.getCurrentHp() < (dragon.getMaxHp() / 2.0))) {
            fight.isAtHalfLife = true;
            sendShades(dragon, SHADES_AT_HALF_LIFE, attack.attacker());
        }
    }

    private void sendShades(Npc dragon, List<Called> shades, Playable attacker) {
        shades.forEach(shade -> ai.attack(call(dragon, shade), attacker));
    }

    private Npc call(Npc caller, Called called) {
        return spawns.spawn(
                called.npcId, new Location(caller.getX() + called.east, caller.getY() + called.south, caller.getZ()));
    }

    private void freeTheKindred(Kill kill) {
        final Npc dragon = kill.npc();
        final Npc kindred = spawns.spawn(KINDRED, new Location(dragon.getX(), dragon.getY(), dragon.getZ()));
        rescues.of(kindred).rescuerHandles = Stream.concat(
                        Stream.of(kill.player().getObjectId()), fights.of(dragon).partyOfTheLastBlowHandles.stream())
                .toList();
    }

    private void beginTheRescue(Npc kindred) {
        FIRST_DETRACTORS.forEach(detractor -> sendDetractor(kindred, detractor));

        final TimerScope rescue = timers.with(kindred);
        comeAgainAndAgain(rescue, kindred, Duration.ofSeconds(2), new Called(DETRACTOR, 100, 100));
        comeAgainAndAgain(rescue, kindred, Duration.ofSeconds(4), new Called(OTHER_DETRACTOR, 100, -100));
        comeAgainAndAgain(rescue, kindred, Duration.ofSeconds(8), new Called(DETRACTOR, -100, 100));
        comeAgainAndAgain(rescue, kindred, Duration.ofSeconds(10), new Called(OTHER_DETRACTOR, -100, -100));
        rescue.every(BETWEEN_DOSES, () -> {
            if (!kindred.isDead()) {
                death.wound(kindred, DOSE, kindred);
            }
        });
        rescue.after(UNTIL_THE_REWARD, () -> reward(kindred));
    }

    private void comeAgainAndAgain(TimerScope rescue, Npc kindred, Duration later, Called detractor) {
        rescue.every(DETRACTOR_STAYS.plus(later), DETRACTOR_STAYS, () -> {
            if (!kindred.isDead()) {
                sendDetractor(kindred, detractor);
            }
        });
    }

    private void sendDetractor(Npc kindred, Called called) {
        final Npc detractor = call(kindred, called);
        timers.with(detractor).after(DETRACTOR_STAYS, () -> spawns.despawn(detractor));
    }

    private void reward(Npc kindred) {
        if (kindred.isDead()) {
            return;
        }
        rescues.of(kindred).rescuerHandles.stream()
                .map(World::getPlayer)
                .filter(Objects::nonNull)
                .findFirst()
                .ifPresent(rescuer -> drops.dropAs(kindred, rescuer, KINDRED_WITH_THE_REWARD));
        spawns.despawn(kindred);
    }
}
