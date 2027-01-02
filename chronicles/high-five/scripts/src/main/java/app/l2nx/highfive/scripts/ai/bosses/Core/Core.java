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
package app.l2nx.highfive.scripts.ai.bosses.Core;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.GrandBosses;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Core never leaves its place in the Cruma Tower. Destroyed, it leaves two cubes that lead out.
 *
 * @author BazookaRpm
 */
@RequiredArgsConstructor
public final class Core implements Script {
    /** 1 once somebody has struck the Core that stands there, also after a restart. */
    private static final ServerValue ATTACKED = ServerValue.named("Core", "attacked");

    private static final int CORE = 29006;
    private static final int TELEPORT_CUBE = 899099;

    private static final Location PLACE = new Location(17726, 108915, -6480);
    private static final List<Location> CUBE_PLACES =
            List.of(new Location(16502, 110165, -6394), new Location(18948, 110166, -6397));
    private static final Duration CUBES_STAY = Duration.ofMinutes(15);

    private final GrandBosses bosses;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final Speech speech;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(CORE).spawn(movements::immobilize).attack(this::struck).died(this::died);
        on.npc(TELEPORT_CUBE).firstTalk("899099.html");
        on.whenLoaded(this::restore);
    }

    private void restore() {
        if (bosses.status(CORE) == BossStatus.ALIVE) {
            announce(bosses.restore(CORE, bosses.storedPlace(CORE)));
        } else {
            bosses.returnAt(CORE, bosses.storedReturn(CORE), this::comeBack);
        }
    }

    private void comeBack() {
        final Npc core = bosses.spawn(CORE, PLACE);
        bosses.setStatus(CORE, BossStatus.ALIVE);
        announce(core);
    }

    private static void announce(Npc core) {
        Replication.emit(core, SoundPlayedAt.from(core, "BS01_A"));
    }

    private void struck(Attack attack) {
        final Npc core = attack.npc();
        // The blow that destroys it is told after its death, and is no intrusion for the next Core. Nor is a blow at
        // one
        // that a game master has put up.
        if (core.isDead() || (core != bosses.find(CORE))) {
            return;
        }
        if (ATTACKED.get() == 0) {
            ATTACKED.set(1);
            speech.say(core, NpcStringId.A_NON_PERMITTED_TARGET_HAS_BEEN_DISCOVERED);
            speech.say(core, NpcStringId.INTRUDER_REMOVAL_SYSTEM_INITIATED);
        } else if (ClockBridge.random().nextInt(100) == 0) {
            speech.say(core, NpcStringId.REMOVING_INTRUDERS);
        }
    }

    /** Whoever killed it. */
    private void died(Npc core) {
        // One that a game master has put up ends no fight.
        if (core != bosses.find(CORE)) {
            return;
        }

        Replication.emit(core, SoundPlayedAt.from(core, "BS02_D"));
        speech.say(core, NpcStringId.A_FATAL_ERROR_HAS_OCCURRED);
        speech.say(core, NpcStringId.SYSTEM_IS_BEING_SHUT_DOWN);
        speech.say(core, NpcStringId.EMPTY);
        ATTACKED.set(0);

        for (Location place : CUBE_PLACES) {
            final Npc cube = spawns.spawn(TELEPORT_CUBE, place);
            timers.with(cube).after(CUBES_STAY, () -> spawns.despawn(cube));
        }

        final RaidBossSettings.Core settings = GameSettings.RAID_BOSS.get().core();
        final long chance = settings.respawnSpread().toMillis();
        final Instant comesBack = Instant.ofEpochMilli(ClockBridge.wallMillis())
                .plus(settings.respawn())
                .plusMillis(ClockBridge.random().nextLong(-chance, chance + 1));
        bosses.died(CORE, comesBack, this::comeBack);
    }
}
