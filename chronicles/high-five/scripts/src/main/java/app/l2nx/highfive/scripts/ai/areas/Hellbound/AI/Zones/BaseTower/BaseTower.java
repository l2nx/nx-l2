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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.BaseTower;

import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Approach;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * The way up the base tower is open for a minute after the death of Guzen, and a body destroyer curses the first who comes near it until it
 * is slain.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class BaseTower implements Script {
    private static final int GUZEN = 22362;
    private static final int KENDAL = 32301;
    private static final int BODY_DESTROYER = 22363;
    private static final SkillHolder DEATH_WORD = new SkillHolder(5256, 1);
    private static final int FIRST_DOOR = 20260003;
    private static final int SECOND_DOOR = 20260004;
    private static final Duration SECOND_DOOR_IS_OPEN = Duration.ofMinutes(2);

    private final Casting casting;
    private final Spawns spawns;
    private final Timers timers;

    // Longer than the body of Guzen lies there.
    private final Life world = Lives.begin();
    private final ScriptState<Curse> curses = ScriptState.of(Curse.class, Curse::new);

    private static final class Curse {
        private int cursedHandle;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(KENDAL).firstTalk(this::greet);
        on.requirePage("32301-01.htm");
        on.requirePage("32301-02.htm");
        on.npc(GUZEN).kill(this::openTheWay);
        on.npc(BODY_DESTROYER).aggroRange(this::curse).kill(this::liftTheCurse);
    }

    private void greet(Talk talk) {
        final PlayerClass played = talk.player().getPlayerClass();
        final boolean isOfHisKind =
                played.equalsOrChildOf(PlayerClass.HELL_KNIGHT) || played.equalsOrChildOf(PlayerClass.SOULTAKER);
        talk.open(isOfHisKind ? "32301-02.htm" : "32301-01.htm");
    }

    private void openTheWay(Kill kill) {
        final Npc guzen = kill.npc();
        final Npc kendal = spawns.spawn(KENDAL, guzen.getSpawn());
        final Duration untilGuzenReturns = Duration.ofMillis(guzen.getSpawn().getRespawnDelay());
        if (untilGuzenReturns.isPositive()) {
            timers.with(kendal).after(untilGuzenReturns, () -> spawns.despawn(kendal));
        }
        Doors.open(Doors.get(FIRST_DOOR));
        Doors.open(Doors.get(SECOND_DOOR));
        timers.with(world).after(SECOND_DOOR_IS_OPEN, () -> Doors.close(Doors.get(SECOND_DOOR)));
    }

    private void curse(Approach approach) {
        final Curse curse = curses.of(approach.npc());
        if (curse.cursedHandle == 0) {
            curse.cursedHandle = approach.player().getObjectId();
            casting.castBeside(approach.npc(), approach.player(), DEATH_WORD);
        }
    }

    private void liftTheCurse(Kill kill) {
        final Player cursed = World.getPlayer(curses.of(kill.npc()).cursedHandle);
        if ((cursed != null) && !cursed.isDead()) {
            casting.end(cursed, DEATH_WORD);
        }
    }
}
