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

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.movement.Flights;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00131_BirdInACage.Q00131_BirdInACage;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.apache.commons.lang3.ObjectUtils;

// TODO: complete the raid when retail data is available
public final class BaylorsLair implements Script {
    private static final int GUIDE_BEHIND_A_BOSS = 32280;
    private static final int GUIDE_BEHIND_BAYLOR = 32279;
    private static final int PARME = 32271;
    private static final int BAYLOR = 29099;
    private static final int CRYSTAL_PRISON_GUARD = 29104;
    private static final int CAMERA = 29120;
    private static final int ALARM = 18474;
    private static final int CHEST = 29116;
    private static final int OTHER_CHEST = 29117;

    private static final int BLUE_CRYSTAL = 9695;
    private static final int RED_CRYSTAL = 9696;
    private static final int CLEAR_CRYSTAL = 9697;

    private static final int WATER_DRAGON_CLAW = 2360;
    private static final SkillHolder BERSERK = new SkillHolder(5224, 1);
    private static final SkillHolder INVINCIBLE = new SkillHolder(5225, 1);
    private static final SkillHolder STRONG_PUNCH = new SkillHolder(5229, 1);
    private static final int LOOK_OF_HIS_POWER = 5402;
    private static final int LOOK_OF_THE_CLAWS = 5480;

    private static final String GUIDE_PAGE = "32279.htm";
    private static final String WAY_TO_PARME_PAGE = "32279-01.htm";

    private static final Location MIDDLE = new Location(153571, 142075, -12737);
    private static final int RING_OF_THE_RAIDERS = 150;
    private static final int RING_OF_THE_GUARDS = 300;
    private static final int GUARDS = 10;
    private static final double BETWEEN_TWO_GUARDS = 0.618;

    private static final Location PLACE_OF_BAYLOR = new Location(153572, 142075, -12738, 10800);
    private static final Location PLACE_OF_THE_CAMERA = new Location(153273, 141400, -12738, 10800);
    private static final Location PLACE_OF_PARME = new Location(153572, 142075, -9728, 10800);
    private static final List<Location> PLACES_OF_THE_ALARM = List.of(
            new Location(153572, 141277, -12738, 10800),
            new Location(153572, 142852, -12738, 10800),
            new Location(154358, 142075, -12738, 10800),
            new Location(152788, 142075, -12738, 10800));
    private static final Location BEFORE_PARME = new Location(153689, 142226, -9750);
    private static final Location OUTSIDE = new Location(149413, 173078, -5014);

    private static final Duration LENGTH_OF_A_RUN = Duration.ofMinutes(90);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);
    private static final int END_OF_THE_SCENE_MILLIS = 57_200;
    private static final int REACH_OF_THE_THROW = 300;

    private static final Duration A_SECOND = Duration.ofSeconds(1);
    private static final Duration UNTIL_THE_ALARM = Duration.ofSeconds(40);
    private static final Duration BETWEEN_TWO_MOVES = Duration.ofSeconds(5);
    private static final Duration INVINCIBLE_FOR = Duration.ofSeconds(30);
    private static final int TIMES_INVINCIBLE = 2;

    private final Caverns caverns;
    private final Quests quests;
    private final Parties parties;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Speech speech;
    private final Death death;
    private final ReflectionScope<Run> lair;

    private static final class Run {
        private List<Integer> raiders = List.of();
        private List<Integer> guards = List.of();
        private TimerScope fight;
        private int timesInvincible;
        private final JointUse claws = new JointUse();
    }

    BaylorsLair(
            Reflections reflections,
            Caverns caverns,
            Quests quests,
            Parties parties,
            Timers timers,
            Spawns spawns,
            Movements movements,
            NpcAi ai,
            Casting casting,
            Speech speech,
            Death death) {
        lair = reflections.of(CrystalCaverns.TEMPLATE_ID, Run.class, Run::new);
        this.caverns = caverns;
        this.quests = quests;
        this.parties = parties;
        this.timers = timers;
        this.spawns = spawns;
        this.movements = movements;
        this.ai = ai;
        this.casting = casting;
        this.speech = speech;
        this.death = death;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.requirePage(GUIDE_PAGE);
        on.requirePage(WAY_TO_PARME_PAGE);
        lair.npc(on, GUIDE_BEHIND_A_BOSS).talk(this::begin);
        lair.npc(on, GUIDE_BEHIND_BAYLOR)
                .firstTalk(this::greet)
                .link("TeleportParme", click -> movements.teleport(click.player(), BEFORE_PARME));
        lair.npc(on, GUIDE_BEHIND_A_BOSS, GUIDE_BEHIND_BAYLOR)
                .link("TeleportOut", click -> movements.teleport(click.player(), OUTSIDE, 0));
        lair.npc(on, BAYLOR)
                .skillSeen(this::useAClaw)
                .died(baylor -> lair.of(baylor).fight.cancelAll())
                .kill(this::slain);
        lair.npc(on, ALARM).kill(kill -> alarmFell(kill.npc()));
    }

    private void begin(Talk talk) {
        final Npc guide = talk.npc();
        final Run run = lair.of(guide);
        final boolean hasBegun = !run.raiders.isEmpty();
        if (hasBegun || !caverns.mayGoOn(talk.player(), BLUE_CRYSTAL, RED_CRYSTAL, CLEAR_CRYSTAL)) {
            return;
        }

        run.raiders =
                parties.partyOf(talk.player()).stream().map(Player::getObjectId).toList();
        // The slain boss that brought out this guide has left the run only five minutes.
        lair.endIn(guide, ObjectUtils.max(LENGTH_OF_A_RUN.minus(lair.age(guide)), TIME_TO_LEAVE));
        holdTheRaidersOnARing(raidersInside(guide));
        playTheScene(guide);
    }

    private List<Player> raidersInside(Npc inside) {
        final List<Integer> raiders = lair.of(inside).raiders;
        return lair.playersInside(inside).stream()
                .filter(player -> raiders.contains(player.getObjectId()))
                .toList();
    }

    /** A timer per raider, not the lair's: whoever has left the lair is released as well. */
    private void holdTheRaidersOnARing(List<Player> raiders) {
        for (int i = 0; i < raiders.size(); i++) {
            final Player raider = raiders.get(i);
            movements.teleport(raider, onARing(RING_OF_THE_RAIDERS, (i * 2 * Math.PI) / raiders.size()));
            movements.hold(raider);
            timers.with(raider).after(Duration.ofMillis(END_OF_THE_SCENE_MILLIS), () -> movements.release(raider));
        }
    }

    private static Location onARing(int radius, double angle) {
        return new Location(
                MIDDLE.getX() + (int) (radius * Math.cos(angle)),
                MIDDLE.getY() + (int) (radius * Math.sin(angle)),
                MIDDLE.getZ());
    }

    private void playTheScene(Npc guide) {
        lair.timers(guide).after(Duration.ofSeconds(30), () -> bringBaylor(guide.getInstanceId()));
        at(guide, 32_000, this::surroundHim);
        at(guide, 32_200, baylor -> gesture(baylor, 1));
        at(guide, 43_200, baylor -> show(CameraMoved.of(baylor, 500, -45, 170, 5_000, 9_000), baylor));
        at(guide, 51_200, baylor -> {
            show(CameraMoved.of(baylor, 300, 0, 120, 2_000, 5_000), baylor);
            gesture(baylor, 3);
        });
        at(guide, 55_200, baylor -> {
            show(CameraMoved.of(baylor, 747, 0, 160, 2_000, 3_000), baylor);
            Replication.emit(baylor, SkillAnimationPlayed.of(baylor, LOOK_OF_HIS_POWER, 1, 2_000));
        });
        at(guide, END_OF_THE_SCENE_MILLIS, this::endTheScene);
    }

    private void at(Npc guide, int millis, Consumer<Npc> code) {
        lair.timers(guide).after(Duration.ofMillis(millis), () -> code.accept(lair.find(guide, BAYLOR)));
    }

    private static void show(CameraMoved picture, Npc of) {
        Replication.emit(of, picture.inWidescreen());
    }

    private static void gesture(Npc baylor, int gesture) {
        Replication.emit(baylor, GestureShown.of(baylor, gesture));
    }

    private void bringBaylor(int reflection) {
        final Npc baylor = spawns.spawn(BAYLOR, PLACE_OF_BAYLOR, reflection);
        ai.pause(baylor);
        lair.of(baylor).fight = timers.with(baylor);
        final Npc camera = spawns.spawn(CAMERA, PLACE_OF_THE_CAMERA, reflection);
        show(CameraMoved.of(camera, 700, -45, 160, 500, 15_200), camera);
    }

    private void surroundHim(Npc baylor) {
        final List<Integer> guards = new ArrayList<>(GUARDS);
        for (int i = 0; i < GUARDS; i++) {
            final Location place = onARing(RING_OF_THE_GUARDS, i * BETWEEN_TWO_GUARDS);
            final Npc guard = spawns.spawn(CRYSTAL_PRISON_GUARD, place, baylor.getInstanceId());
            ai.pause(guard);
            guards.add(guard.getObjectId());
        }
        lair.of(baylor).guards = guards;
    }

    private void endTheScene(Npc baylor) {
        spawns.despawn(lair.find(baylor, CAMERA));
        ai.resume(baylor);
        raidersInside(baylor).forEach(raider -> throwAway(baylor, raider));

        final Run run = lair.of(baylor);
        death.killEach(run.guards.stream()
                .map(World::findObject)
                .filter(Npc.class::isInstance)
                .map(Npc.class::cast)
                .toList());
        run.fight.every(A_SECOND, () -> {
            if (baylor.isInCombat()) {
                run.fight.cancelAll();
                beginTheFight(baylor, run.fight);
            }
        });
    }

    private static void throwAway(Npc baylor, Player raider) {
        Flights.throwUp(baylor, raider, REACH_OF_THE_THROW);
        final Summon summon = raider.getSummon();
        if (summon != null) {
            Flights.throwUp(baylor, summon, REACH_OF_THE_THROW);
        }
    }

    private void beginTheFight(Npc baylor, TimerScope fight) {
        fight.after(UNTIL_THE_ALARM, () -> soundTheAlarm(baylor));
        fight.every(BETWEEN_TWO_MOVES, () -> act(baylor));
    }

    private void soundTheAlarm(Npc baylor) {
        final Npc alarm = spawns.spawn(ALARM, oneOf(PLACES_OF_THE_ALARM), baylor.getInstanceId());
        ai.pause(alarm);
        movements.immobilize(alarm);
        speech.sayInShoutChat(
                alarm,
                NpcStringId
                        .AN_ALARM_HAS_BEEN_SET_OFF_EVERYBODY_WILL_BE_IN_DANGER_IF_THEY_ARE_NOT_TAKEN_CARE_OF_IMMEDIATELY);
    }

    private void alarmFell(Npc alarm) {
        final Npc baylor = lair.find(alarm, BAYLOR);
        if ((baylor != null) && (healthOf(baylor) > 0.3)) {
            lair.of(alarm).fight.after(UNTIL_THE_ALARM, () -> soundTheAlarm(baylor));
        }
    }

    private void act(Npc baylor) {
        // Slowed down, he casts for longer than the time between two moves, and another cast would replace this one.
        if (casting.isCasting(baylor, BERSERK) || casting.isCasting(baylor, INVINCIBLE)) {
            return;
        }

        final double health = healthOf(baylor);
        final int draw = ClockBridge.random().nextInt(100);
        final boolean isStrengthened = isUnder(baylor, BERSERK) || isUnder(baylor, INVINCIBLE);
        if ((health < 0.2) && !isStrengthened && (lair.of(baylor).timesInvincible < TIMES_INVINCIBLE)) {
            if ((health < 0.15) || (draw < 10)) {
                becomeInvincible(baylor, health);
            }
        } else if ((health < 0.3) && !isStrengthened && (draw > 50)) {
            casting.cast(baylor, BERSERK);
        } else if (draw < 33) {
            punchARaider(baylor);
        }
    }

    private static double healthOf(Npc baylor) {
        return baylor.getCurrentHp() / baylor.getMaxHp();
    }

    private boolean isUnder(Npc baylor, SkillHolder skill) {
        return casting.levelOn(baylor, skill.getSkillId()) > 0;
    }

    private void becomeInvincible(Npc baylor, double health) {
        final boolean hasBegun = casting.cast(baylor, INVINCIBLE);
        speech.sayInShoutChat(baylor, NpcStringId.DEMON_KING_BELETH_GIVE_ME_THE_POWER_AAAHH);
        if (!hasBegun) {
            return;
        }

        final Run run = lair.of(baylor);
        final boolean isTheLastResort = (run.timesInvincible == 1) && (health < 0.15);
        run.timesInvincible++;
        if (!isTheLastResort) {
            final int thisTime = run.timesInvincible;
            run.fight.after(INVINCIBLE_FOR, () -> {
                // Claws may have ended this one, and the next one has a time of its own.
                if (run.timesInvincible == thisTime) {
                    casting.end(baylor, INVINCIBLE);
                }
            });
        }
    }

    private void punchARaider(Npc baylor) {
        final List<Player> raiders = raidersInside(baylor);
        if (!raiders.isEmpty()) {
            casting.cast(baylor, oneOf(raiders), STRONG_PUNCH);
        }
    }

    private void useAClaw(SkillSeen seen) {
        final Npc baylor = seen.npc();
        final Player player = seen.caster();
        if ((seen.skill().getId() != WATER_DRAGON_CLAW)
                || !seen.targets().contains(baylor)
                || !baylor.isInvul()
                || (player.getParty() == null)) {
            return;
        }

        if (lair.of(baylor).claws.use(parties.partyOf(player).size())) {
            casting.end(baylor, INVINCIBLE);
            Replication.emit(baylor, SkillAnimationPlayed.of(baylor, LOOK_OF_THE_CLAWS, 1, 4_000));
        }
    }

    private void slain(Kill kill) {
        final Npc baylor = kill.npc();
        Replication.emit(baylor, SoundPlayedAt.musicFrom(baylor, "BS01_D"));
        lair.endIn(baylor, TIME_TO_LEAVE);
        caverns.handOutShards(lair, kill);
        lair.timers(baylor).after(A_SECOND, () -> {
            final int reflection = baylor.getInstanceId();
            final int chest = ClockBridge.random().nextBoolean() ? CHEST : OTHER_CHEST;
            spawns.spawn(PARME, PLACE_OF_PARME, reflection);
            spawns.spawn(chest, baylor.getLocation(), reflection);
            spawns.spawn(GUIDE_BEHIND_BAYLOR, PLACE_OF_BAYLOR, reflection);
        });
    }

    private void greet(Talk talk) {
        final boolean isOnTheQuest =
                quests.of(talk.player(), Q00131_BirdInACage.class).isStarted();
        talk.open(isOnTheQuest ? WAY_TO_PARME_PAGE : GUIDE_PAGE);
    }

    private static <T> T oneOf(List<T> all) {
        return all.get(ClockBridge.random().nextInt(all.size()));
    }
}
