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
package app.l2nx.highfive.scripts.ai.areas.Rune.RuneCastle.Venom;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Approach;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.siege.CastleSiegeBegan;
import app.l2nx.highfive.siege.CastleSiegeEnded;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * The raid boss in the dungeon of Rune Castle. In a siege he fights for the throne once the towers have fallen.
 *
 * @author nonom, MELERIX
 */
@RequiredArgsConstructor
public final class Venom implements Script {
    private static final int RUNE_CASTLE = 8;

    private static final int VENOM = 29054;
    private static final int TELEPORT_CUBIC = 29055;
    private static final int DUNGEON_GATEKEEPER = 35506;

    private static final long ALIVE = 0;
    private static final long DEAD = 1;
    private static final ServerValue STATUS = ServerValue.named("Venom", "status");

    private static final Duration OPEN_BEFORE_A_SIEGE = Duration.ofHours(24);
    private static final Duration CUBIC_STAYS = Duration.ofMinutes(2);
    private static final Duration UNTIL_THE_NEXT_LOOK_AT_THE_TOWERS = Duration.ofSeconds(30);
    private static final Duration UNTIL_THE_NEXT_LOOK_AT_HIS_PLACE = Duration.ofSeconds(10);
    /** A siege makes them ready again. */
    private static final Duration WITHOUT_TELEPORTS = Duration.ofDays(365);

    private static final Location THRONE = new Location(11025, -49152, -537);
    private static final Location LAIR = new Location(11882, -49216, -3008);
    private static final Location DUNGEON_ENTRANCE = new Location(12589, -49044, -3008);
    private static final Location CUBIC_PLACE = new Location(12047, -49211, -3009);

    private static final SkillHolder VENOM_STRIKE = new SkillHolder(4993, 1);
    private static final SkillHolder SONIC_STORM = new SkillHolder(4994, 1);
    private static final SkillHolder VENOM_TELEPORT = new SkillHolder(4995, 1);
    private static final SkillHolder RANGE_TELEPORT = new SkillHolder(4996, 1);
    private static final int RANGE_OF_THE_TELEPORT = 250;
    private static final int MOST_NOTICED = 10;

    /** Where a teleport of his throws somebody, and how far from there at most along each axis. */
    private record Landing(Location place, int spread) {}

    private static final List<Landing> LANDINGS = List.of(
            new Landing(new Location(12860, -49158, 976), 650),
            new Landing(new Location(14878, -51339, 1024), 100),
            new Landing(new Location(15674, -49970, 864), 100),
            new Landing(new Location(15696, -48326, 864), 100),
            new Landing(new Location(14873, -46956, 1024), 100),
            new Landing(new Location(12157, -49135, -1088), 650),
            new Landing(new Location(12875, -46392, -288), 200),
            new Landing(new Location(14087, -46706, -288), 200),
            new Landing(new Location(14086, -51593, -288), 200),
            new Landing(new Location(12864, -51898, -288), 200),
            new Landing(new Location(15538, -49153, -1056), 200));

    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Speech speech;

    private final ScriptState<SiegeFight> fights = ScriptState.of(SiegeFight.class, SiegeFight::new);

    private static final class SiegeFight {
        /** {@code null} before his first siege. */
        private TimerScope looks;

        /** The handles of the players; one he notices twice stands here twice. */
        private final List<Integer> noticed = new ArrayList<>(MOST_NOTICED);
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(VENOM)
                .spawn(this::appeared)
                .aggroRange(this::approached)
                .attack(this::struck)
                .castFinished(this::hasCast)
                .died(this::died)
                .kill(this::slain);
        on.npc(DUNGEON_GATEKEEPER).firstTalk("35506.html").talk(this::askForTheDungeon);
        on.npc(TELEPORT_CUBIC).firstTalk("29055.html").talk(talk -> movements.toTown(talk.player()));
        on.requirePage("35506-02.html");
        on.happened(CastleSiegeBegan.class, siege -> {
            if (siege.castleId() == RUNE_CASTLE) {
                beginSiege();
            }
        });
        on.happened(CastleSiegeEnded.class, siege -> {
            if (siege.castleId() == RUNE_CASTLE) {
                endSiege();
            }
        });
    }

    private void appeared(Npc venom) {
        // He is back when the next siege is over.
        if (STATUS.get() == DEAD) {
            spawns.despawn(venom);
            return;
        }
        holdTeleportsBack(venom);
        ai.neverReturn(venom);
        speech.shout(
                venom,
                NpcStringId
                        .WHO_DARES_TO_COVET_THE_THRONE_OF_OUR_CASTLE_LEAVE_IMMEDIATELY_OR_YOU_WILL_PAY_THE_PRICE_OF_YOUR_AUDACITY_WITH_YOUR_VERY_OWN_BLOOD);
    }

    private void holdTeleportsBack(Npc venom) {
        casting.holdBack(venom, VENOM_TELEPORT, WITHOUT_TELEPORTS);
        casting.holdBack(venom, RANGE_TELEPORT, WITHOUT_TELEPORTS);
    }

    private void askForTheDungeon(Talk talk) {
        final long untilTheSiege = talk.npc().getCastle().getSiegeDate().getTimeInMillis() - ClockBridge.wallMillis();
        if ((untilTheSiege > 0) && (untilTheSiege < OPEN_BEFORE_A_SIEGE.toMillis())) {
            movements.teleport(talk.player(), DUNGEON_ENTRANCE);
        } else {
            talk.open("35506-02.html");
        }
    }

    /** The news of the kill comes seconds later, when the end of a siege may have brought another one. */
    private void died(Npc venom) {
        STATUS.set(DEAD);
        stopLooking(venom);
    }

    private void slain(Kill kill) {
        speech.shout(kill.npc(), NpcStringId.IT_S_NOT_OVER_YET_IT_WON_T_BE_OVER_LIKE_THIS_NEVER);
        if (!isInASiege(kill.npc())) {
            final Npc cubic = spawns.spawn(TELEPORT_CUBIC, CUBIC_PLACE);
            timers.with(cubic).after(CUBIC_STAYS, () -> spawns.despawn(cubic));
        }
    }

    private static boolean isInASiege(Npc venom) {
        return venom.getCastle().getSiege().isInProgress();
    }

    private void beginSiege() {
        final Npc venom = spawns.find(VENOM);
        if ((venom == null) || venom.isDead()) {
            return;
        }
        Health.fillHpMp(venom);
        casting.makeReady(venom, VENOM_TELEPORT);
        casting.makeReady(venom, RANGE_TELEPORT);
        stopLooking(venom);
        final TimerScope looks = timers.with(venom);
        fights.of(venom).looks = looks;
        looks.every(UNTIL_THE_NEXT_LOOK_AT_THE_TOWERS, () -> lookAtTheTowers(venom, looks));
    }

    private void lookAtTheTowers(Npc venom, TimerScope looks) {
        if (venom.getCastle().getSiege().getControlTowerCount() > 1) {
            return;
        }
        looks.cancelAll();
        movements.teleport(venom, THRONE);
        final Npc gatekeeper = spawns.find(DUNGEON_GATEKEEPER);
        if (gatekeeper != null) {
            speech.shout(
                    gatekeeper,
                    NpcStringId
                            .OH_NO_THE_DEFENSES_HAVE_FAILED_IT_IS_TOO_DANGEROUS_TO_REMAIN_INSIDE_THE_CASTLE_FLEE_EVERY_MAN_FOR_HIMSELF);
        }
        looks.every(UNTIL_THE_NEXT_LOOK_AT_HIS_PLACE, () -> lookAtHisPlace(venom));
    }

    private void lookAtHisPlace(Npc venom) {
        if (!venom.isInsideZone(ZoneId.SIEGE) && !venom.isTeleporting()) {
            movements.teleport(venom, THRONE);
        }
    }

    private void stopLooking(Npc venom) {
        final TimerScope looks = fights.of(venom).looks;
        if (looks != null) {
            looks.cancelAll();
        }
    }

    private void endSiege() {
        // Before he comes: a dead one is sent away as soon as he appears.
        STATUS.set(ALIVE);
        final Npc venom = spawns.find(VENOM);
        if ((venom == null) || venom.isDead()) {
            spawns.spawn(VENOM, LAIR);
            return;
        }
        stopLooking(venom);
        ai.giveUp(venom);
        movements.teleport(venom, LAIR);
        holdTeleportsBack(venom);
    }

    private void approached(Approach approach) {
        final List<Integer> noticed = fights.of(approach.npc()).noticed;
        if (!approach.bySummon()
                && isInASiege(approach.npc())
                && (noticed.size() < MOST_NOTICED)
                && !approach.player().isDead()
                && (ClockBridge.random().nextInt(3) < 1)) {
            noticed.add(approach.player().getObjectId());
        }
    }

    /** Each skill is asked for only when the one before has not come. */
    private void struck(Attack hit) {
        final Npc venom = hit.npc();
        final Player player = hit.player();
        final boolean inASiege = isInASiege(venom);
        if (inASiege && comesTrue(25)) {
            casting.cast(venom, player, VENOM_TELEPORT);
        } else if (inASiege
                && (venom.getCurrentHp() < (venom.getMaxHp() / 3))
                && comesTrue(25)
                && !venom.isCastingNow()) {
            casting.cast(venom, player, RANGE_TELEPORT);
        } else if ((venom.calculateDistance2D(player) > 300) && comesTrue(10) && !venom.isCastingNow()) {
            casting.cast(venom, player, VENOM_STRIKE);
        } else if (comesTrue(10) && !venom.isCastingNow()) {
            casting.cast(venom, player, SONIC_STORM);
        }
    }

    private static boolean comesTrue(int percent) {
        return ClockBridge.random().nextInt(100) < percent;
    }

    private void hasCast(Cast cast) {
        final int skillId = cast.skill().getId();
        if (skillId == VENOM_TELEPORT.getSkillId()) {
            throwOut(cast.npc(), cast.target());
        } else if (skillId == RANGE_TELEPORT.getSkillId()) {
            throwOutWithTheNoticed(cast.npc(), cast.target());
        }
    }

    /** All of them are found before the first one goes: the distance counts from where the target stands now. */
    private void throwOutWithTheNoticed(Npc venom, Player target) {
        final List<Integer> noticed = fights.of(venom).noticed;
        final Set<Player> thrown = new LinkedHashSet<>();
        thrown.add(target);
        for (int handle : noticed) {
            final Player player = World.getPlayer(handle);
            if ((player != null) && (target.calculateDistance3D(player) <= RANGE_OF_THE_TELEPORT)) {
                thrown.add(player);
            }
        }
        noticed.clear();
        thrown.forEach(player -> throwOut(venom, player));
    }

    private void throwOut(Npc venom, Player player) {
        if (!player.isDead()) {
            final Landing landing = LANDINGS.get(ClockBridge.random().nextInt(LANDINGS.size()));
            movements.teleportNear(player, landing.place(), landing.spread());
        }
        ai.forgive(venom, player);
    }
}
