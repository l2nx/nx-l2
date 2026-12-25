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
package app.l2nx.highfive.scripts.ai.areas.StakatoNest;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Stakato grow into something worse when their young, their mates or their cocoons are touched.
 *
 * @author Gnacik
 */
@RequiredArgsConstructor
public final class StakatoNest implements Script {
    private static final int[] COCOONS = {18793, 18794, 18795, 18796, 18797, 18798};
    private static final int GUARD = 22619;
    private static final int FEMALE = 22620;
    private static final int MALE = 22621;
    private static final int ENRAGED_MALE = 22622;
    private static final int CANNIBAL = 22625;
    private static final int CAPTAIN = 22629;
    private static final int NURSE = 22630;
    private static final int ENRAGED_NURSE = 22631;
    private static final int BABY = 22632;
    private static final int CHIEF = 25667;

    private static final int GROWTH_ACCELERATOR = 2905;
    private static final int RAGE = 2046;
    private static final SkillHolder EATING_FOLLOWER = new SkillHolder(4484, 1);
    private static final double HUNGRY_BELOW = 0.3;
    private static final int CHANCE_TO_EAT = 10;
    private static final int AVENGERS = 3;
    private static final Duration UNTIL_THE_CHANGE = Duration.ofSeconds(5);

    private static final int SMALL_COCOON = 14833;
    private static final int LARGE_COCOON = 14834;
    private static final int LARGE_COCOON_CHANCE = 19;

    private final Casting casting;
    private final Death death;
    private final Items items;
    private final NpcAi ai;
    private final Parties parties;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<Grief> griefs = ScriptState.of(Grief.class, Grief::new);

    private static final class Grief {
        private boolean isChanging;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(COCOONS).skillSeen(this::hatch);
        on.npc(CANNIBAL).attack(this::eatAFollower);
        on.npc(NURSE).kill(kill -> avenge(kill, CAPTAIN));
        on.npc(MALE).kill(kill -> avenge(kill, GUARD));
        on.npc(BABY).kill(kill -> enrageTheLeader(kill, ENRAGED_NURSE));
        on.npc(FEMALE).kill(kill -> enrageTheLeader(kill, ENRAGED_MALE));
        on.npc(CHIEF).kill(this::handOutCocoons);
    }

    private void hatch(SkillSeen seen) {
        final Npc cocoon = seen.npc();
        if ((seen.skill().getId() != GROWTH_ACCELERATOR) || !seen.targets().contains(cocoon) || cocoon.isDead()) {
            return;
        }
        death.kill(cocoon, seen.caster());
        final Location place = new Location(
                cocoon.getX(), cocoon.getY(), cocoon.getZ(), LocationUtil.calculateHeadingFrom(cocoon, seen.caster()));
        ai.attack(spawns.spawn(CHIEF, place, 0, false, true), seen.caster());
    }

    private void eatAFollower(Attack attack) {
        final Npc cannibal = attack.npc();
        if (cannibal.isDead()
                || (ClockBridge.random().nextInt(100) >= CHANCE_TO_EAT)
                || (cannibal.getCurrentHp() >= (cannibal.getMaxHp() * HUNGRY_BELOW))) {
            return;
        }
        final Npc follower = livingFollowerOf(cannibal);
        if ((follower != null) && (follower.getCurrentHp() > (follower.getMaxHp() * HUNGRY_BELOW))) {
            ai.breakOff(cannibal);
            casting.cast(cannibal, cannibal, EATING_FOLLOWER);
            death.kill(follower, follower);
            spawns.despawn(follower);
        }
    }

    /** @return {@code null} when there is none */
    private Npc livingFollowerOf(Npc leader) {
        for (Npc follower : spawns.minionsOf(leader)) {
            if (!follower.isDead()) {
                return follower;
            }
        }
        return null;
    }

    private void avenge(Kill kill, int avengerId) {
        final Npc follower = livingFollowerOf(kill.npc());
        if (follower != null) {
            Replication.emit(kill.npc(), SkillAnimationPlayed.of(kill.npc(), RAGE, 1, 1_000));
            for (int avenger = 0; avenger < AVENGERS; avenger++) {
                ai.attack(spawns.spawn(avengerId, follower.getLocation(), 0, false, true), kill.player());
            }
        }
    }

    private void enrageTheLeader(Kill kill, int enragedId) {
        final Npc leader = spawns.leaderOf(kill.npc());
        if ((leader == null) || leader.isDead() || griefs.of(leader).isChanging) {
            return;
        }
        griefs.of(leader).isChanging = true;
        final int killerHandle = kill.player().getObjectId();
        timers.with(leader).after(UNTIL_THE_CHANGE, () -> change(leader, enragedId, World.getPlayer(killerHandle)));
    }

    /** @param killer {@code null} when they have left the game */
    private void change(Npc leader, int enragedId, Player killer) {
        if (leader.isDead()) {
            return;
        }
        final Npc enraged = spawns.spawn(enragedId, leader.getLocation(), 0, false, true);
        if (killer != null) {
            ai.attack(enraged, killer);
        }
        spawns.despawn(leader);
    }

    private void handOutCocoons(Kill kill) {
        final List<Player> hunters = parties.partyOf(kill.player());
        for (Player member : hunters) {
            if ((hunters.size() == 1)
                    || LocationUtil.checkIfInRange(GameSettings.PARTY.get().range(), kill.npc(), member, true)) {
                final boolean large = ClockBridge.random().nextInt(100) < LARGE_COCOON_CHANCE;
                items.give(member, large ? LARGE_COCOON : SMALL_COCOON, 1);
            }
        }
    }
}
