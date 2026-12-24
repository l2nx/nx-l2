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
package app.l2nx.highfive.scripts.ai.bosses.Sailren;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/** @author BazookaRpm */
@RequiredArgsConstructor
public final class Sailren implements Script {
    private static final int STATUE = 32109;
    private static final int CAMERA = 32110;
    private static final int TELEPORT_CUBE = 32107;
    private static final int VELOCIRAPTOR = 22218;
    private static final int PTEROSAUR = 22199;
    private static final int TYRANNOSAURUS = 22217;
    private static final int SAILREN = 29065;
    private static final int GAZKH = 8784;
    private static final SkillHolder APPEARANCE = new SkillHolder(5090, 1);

    private static final int LAIR = 70049;
    private static final Location LAIR_CENTER = new Location(27549, -6638, -2008);
    private static final Location BEASTS_PLACE = new Location(27313, -6766, -1975);
    private static final Location CUBE_PLACE = new Location(27644, -6638, -2008);
    private static final int BEASTS_SPREAD = 150;
    private static final int VELOCIRAPTORS = 3;

    private static final Duration UNTIL_THE_FIRST_BEASTS = Duration.ofMinutes(1);
    private static final Duration UNTIL_SAILREN = Duration.ofMinutes(3);
    private static final Duration LONGEST_RAID = Duration.ofSeconds(3_200);
    private static final Duration PATIENCE = Duration.ofMinutes(10);
    private static final Duration CHECK_PERIOD = Duration.ofMinutes(2);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);
    private static final Duration ABSENCE = Duration.ofHours(1);

    private static final ServerValue COMES_AT = ServerValue.named("Sailren", "comesAt");

    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Death death;
    private final Scenes scenes;
    private final Items items;
    private final Parties parties;

    private final ScriptState<Statue> statues = ScriptState.of(Statue.class, Statue::new);
    private final ScriptState<Beast> beasts = ScriptState.of(Beast.class, Beast::new);

    private static final class Statue {
        /** The last one it has let in, {@code null} before the first. */
        private Raid raid;
    }

    private static final class Beast {
        /** {@code null} for the same beasts all over the island. */
        private Raid raid;
    }

    private static final class Raid {
        private final Life life = Lives.begin();
        private boolean over;
        private int velociraptorsSlain;
        private long lastHit = ClockBridge.gameMillis();

        private void finish() {
            over = true;
            Lives.end(life);
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(STATUE)
                .firstTalk("32109.html")
                .pages("32109-01.html", "32109-01a.html", "32109-02a.html", "32109-03a.html")
                .link("ENTER", this::enter);
        on.npc(TELEPORT_CUBE).link("EXIT", click -> movements.toTown(click.player()));
        on.npcWhen(this::isOfARaid, VELOCIRAPTOR, PTEROSAUR, TYRANNOSAURUS, SAILREN)
                .attack(this::struck);
        on.npcWhen(this::isOfARaid, VELOCIRAPTOR, PTEROSAUR, TYRANNOSAURUS).kill(this::beastSlain);
        on.npc(SAILREN).died(this::died);
    }

    private boolean isOfARaid(Npc beast) {
        return beasts.of(beast).raid != null;
    }

    private void enter(Click click) {
        final Player player = click.player();
        final Raid raid = statues.of(click.npc()).raid;
        if (player.getParty() == null) {
            click.open("32109-01.html");
        } else if (COMES_AT.get() > ClockBridge.wallMillis()) {
            click.open("32109-04.html");
        } else if ((raid != null) && !raid.over) {
            click.open("32109-05.html");
        } else if (!parties.leadsParty(player)) {
            click.open("32109-03.html");
        } else if (!items.take(player, GAZKH, 1)) {
            click.open("32109-02.html");
        } else {
            begin(click);
        }
    }

    private void begin(Click click) {
        final Raid raid = new Raid();
        statues.of(click.npc()).raid = raid;
        parties.partyOf(click.player()).stream()
                .filter(member -> member.isInsideRadius3D(click.npc(), 1_000))
                .forEach(member -> movements.teleport(member, LAIR_CENTER));
        final TimerScope time = timers.with(raid.life);
        time.after(UNTIL_THE_FIRST_BEASTS, () -> comeVelociraptors(raid));
        time.after(LONGEST_RAID, () -> end(raid));
        time.every(CHECK_PERIOD, () -> checkActivity(raid));
    }

    private void checkActivity(Raid raid) {
        if (lair().hasPlayersInside() && ((ClockBridge.gameMillis() - raid.lastHit) > PATIENCE.toMillis())) {
            end(raid);
        }
    }

    private void end(Raid raid) {
        raid.finish();
        clearTheLair();
    }

    private void clearTheLair() {
        for (Creature inside : lair().getCharactersInside()) {
            if (inside instanceof Player player) {
                movements.toTown(player);
            } else if (inside instanceof Npc npc) {
                spawns.despawn(npc);
            }
        }
    }

    private void struck(Attack hit) {
        if (lair().isCharacterInZone(hit.player())) {
            beasts.of(hit.npc()).raid.lastHit = ClockBridge.gameMillis();
        }
    }

    private Npc bring(Raid raid, int beast, Location place) {
        final Npc brought = spawns.spawn(beast, place);
        beasts.of(brought).raid = raid;
        return brought;
    }

    private void comeVelociraptors(Raid raid) {
        for (int i = 0; i < VELOCIRAPTORS; i++) {
            bring(
                    raid,
                    VELOCIRAPTOR,
                    new Location(
                            BEASTS_PLACE.getX() + ClockBridge.random().nextInt(BEASTS_SPREAD),
                            BEASTS_PLACE.getY() + ClockBridge.random().nextInt(BEASTS_SPREAD),
                            BEASTS_PLACE.getZ()));
        }
    }

    private void beastSlain(Kill kill) {
        final Raid raid = beasts.of(kill.npc()).raid;
        switch (kill.npc().getId()) {
            case VELOCIRAPTOR -> {
                raid.velociraptorsSlain++;
                if (raid.velociraptorsSlain == VELOCIRAPTORS) {
                    comeToFight(raid, PTEROSAUR, kill.player());
                }
            }
            case PTEROSAUR -> comeToFight(raid, TYRANNOSAURUS, kill.player());
            default -> timers.with(raid.life).after(UNTIL_SAILREN, () -> comeSailren(raid));
        }
    }

    private void comeToFight(Raid raid, int beast, Player slayer) {
        final Npc next = bring(raid, beast, BEASTS_PLACE);
        if (lair().isCharacterInZone(slayer)) {
            ai.attack(next, slayer);
        }
    }

    private void comeSailren(Raid raid) {
        final Npc sailren = bring(raid, SAILREN, LAIR_CENTER);
        death.prevent(sailren);
        movements.immobilize(sailren);
        timers.with(sailren).after(Duration.ofMillis(24_600), () -> {
            death.allow(sailren);
            movements.letGo(sailren);
        });
        showItsComing();
    }

    private void showItsComing() {
        final Npc camera =
                spawns.spawn(CAMERA, new Location(LAIR_CENTER.getX(), LAIR_CENTER.getY(), LAIR_CENTER.getZ() + 30));
        final TimerScope film = timers.with(camera);
        film.after(Duration.ofSeconds(26), () -> spawns.despawn(camera));
        film.every(Duration.ofSeconds(2), () -> casting.cast(camera, APPEARANCE));

        show(CameraMoved.of(camera, 60, 110, 30, 4_000, 20_000).turning(0, 65));
        at(film, 4_100, CameraMoved.of(camera, 100, 180, 30, 3_000, 20_000).turning(0, 50));
        at(film, 7_100, CameraMoved.of(camera, 150, 270, 25, 3_000, 20_000).turning(0, 30));
        at(film, 10_100, CameraMoved.of(camera, 160, 360, 20, 3_000, 20_000).turning(10, 15));
        at(film, 13_100, CameraMoved.of(camera, 160, 450, 10, 3_000, 20_000).turning(0, 10));
        at(film, 16_100, CameraMoved.of(camera, 160, 560, 0, 3_000, 20_000).turning(0, 10));
        at(film, 23_100, CameraMoved.of(camera, 70, 560, 0, 500, 7_000).turning(-15, 20));
    }

    private void at(TimerScope film, int millis, CameraMoved picture) {
        film.after(Duration.ofMillis(millis), () -> show(picture));
    }

    private void show(CameraMoved picture) {
        scenes.in(lair()).camera(picture.inWidescreen());
    }

    /** Whoever killed it and wherever they stand. */
    private void died(Npc corpse) {
        final Raid raid = beasts.of(corpse).raid;
        if (raid != null) {
            raid.finish();
        }
        COMES_AT.set(ClockBridge.wallMillis() + ABSENCE.toMillis());
        final Npc cube = spawns.spawn(TELEPORT_CUBE, CUBE_PLACE);
        timers.with(cube).after(TIME_TO_LEAVE, this::clearTheLair);
    }

    private static NoRestartZone lair() {
        return ZoneManager.getInstance().getZoneById(LAIR, NoRestartZone.class);
    }
}
