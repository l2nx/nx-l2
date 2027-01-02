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
package app.l2nx.highfive.scripts.ai.bosses.Valakas;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MusicPlayed;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.GrandBosses;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * The fire dragon in the Forge of the Gods, and the way to him.
 *
 * @author BazookaRpm, Plim, Skache
 */
@RequiredArgsConstructor
public final class Valakas implements Script {
    private static final int VALAKAS = 29028;
    private static final int KLEIN = 31540;
    private static final int HEART_OF_VOLCANO = 31385;
    private static final int TELEPORT_CUBE = 31759;

    private static final int FLOATING_STONE = 7267;
    private static final int MAX_PLAYERS = 200;
    private static final int SECONDS_TO_ARRIVE = 30;
    /** 1 for one visit of the lair. */
    private static final CharacterValue MAY_ENTER = CharacterValue.named("Valakas", "mayEnter");

    private static final int LAIR = 12010;
    private static final int GROUND = 13010;
    private static final Location HALL_OF_FLAMES = new Location(183813, -115157, -3303);
    private static final Location ENTRANCE = new Location(204328, -111874, 70);
    private static final Location OUTSIDE = new Location(150037, -57720, -2976);
    private static final Location THROWN_OUT = new Location(150037, -57255, -2976);
    private static final Location FAR_PLACE = new Location(-105200, -253104, -15264);
    private static final Location HIDING_PLACE = new Location(220963, -104895, -1620);
    private static final Location MIDDLE = new Location(212852, -114842, -1632);
    private static final List<Location> CUBES = List.of(
            new Location(214880, -116144, -1644),
            new Location(213696, -116592, -1644),
            new Location(212112, -116688, -1644),
            new Location(211184, -115472, -1664),
            new Location(210336, -114592, -1644),
            new Location(211360, -113904, -1644),
            new Location(213152, -112352, -1644),
            new Location(214032, -113232, -1644),
            new Location(214752, -114592, -1644),
            new Location(209824, -115568, -1421),
            new Location(210528, -112192, -1403),
            new Location(213120, -111136, -1408),
            new Location(215184, -111504, -1392),
            new Location(215456, -117328, -1392),
            new Location(213200, -118160, -1424));

    private static final SkillHolder HINDER_STRIDER = new SkillHolder(4258, 1);
    private static final SkillHolder LAVA_SKIN = new SkillHolder(4680, 1);
    private static final SkillHolder TRAMPLE = new SkillHolder(4681, 1);
    private static final SkillHolder SECOND_TRAMPLE = new SkillHolder(4682, 1);
    private static final SkillHolder BREATH = new SkillHolder(4683, 1);
    private static final SkillHolder FAR_BREATH = new SkillHolder(4684, 1);
    private static final SkillHolder TAIL_STOMP = new SkillHolder(4685, 1);
    private static final SkillHolder SECOND_TAIL_STOMP = new SkillHolder(4686, 1);
    private static final SkillHolder STUN = new SkillHolder(4688, 1);
    private static final SkillHolder FEAR = new SkillHolder(4689, 1);
    private static final SkillHolder METEOR_STORM = new SkillHolder(4690, 1);

    private static final List<SkillHolder> SKILLS = List.of(TRAMPLE, SECOND_TRAMPLE, BREATH, FEAR);
    private static final List<SkillHolder> SKILLS_WHEN_WOUNDED =
            List.of(TRAMPLE, SECOND_TRAMPLE, BREATH, FEAR, METEOR_STORM);
    private static final List<SkillHolder> SKILLS_FOR_A_CROWD =
            List.of(BREATH, FAR_BREATH, TAIL_STOMP, SECOND_TAIL_STOMP, STUN, FEAR, METEOR_STORM);
    private static final int CROWD = 20;
    private static final int AROUND_HIM = 1_200;
    private static final int LEAST_REACH = 600;
    private static final int WALK = 1_400;
    /** As far as an NPC sees. */
    private static final int IN_VIEW = Integer.MAX_VALUE;

    private static final int RECOVERY = 4691;
    private static final List<Recovery> RECOVERIES = List.of(
            new Recovery(0.25, 4),
            new Recovery(0.5, 3),
            new Recovery(0.75, 2),
            new Recovery(Double.POSITIVE_INFINITY, 1));

    private static final Duration UNTIL_THE_MUSIC = Duration.ofMillis(100);
    private static final Duration UNTIL_THE_FIGHT = Duration.ofSeconds(26);
    private static final Duration UNTIL_THE_CUBES = Duration.ofMillis(16_500);
    private static final Duration CHECK_PERIOD = Duration.ofMinutes(1);
    private static final Duration SKILL_PERIOD = Duration.ofSeconds(2);
    private static final Duration PATIENCE = Duration.ofMinutes(15);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(15);

    private final GrandBosses bosses;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Death death;
    private final Neighbours neighbours;
    private final Items items;

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    /** @param below the part of his health under which it comes */
    private record Recovery(double below, int level) {}

    /** What is remembered on him. */
    private static final class Fight {
        /** {@code null} until somebody has come for him. */
        private TimerScope timers;

        private long lastBlow = ClockBridge.gameMillis();
        /** The handle of whom he is after, 0 for nobody. */
        private int enemy;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(KLEIN).talk(this::tellOfTheLair).link("ENTER", this::enterTheHall);
        on.npc(HEART_OF_VOLCANO).link("ENTER_LAIR", this::enterTheLair);
        on.npc(31384).link("OPEN_DOOR_1", _ -> Doors.open(Doors.get(24210004)));
        on.npc(31686).link("OPEN_DOOR_2", _ -> Doors.open(Doors.get(24210005)));
        on.npc(31687).link("OPEN_DOOR_3", _ -> Doors.open(Doors.get(24210006)));
        on.npc(TELEPORT_CUBE).link("EXIT", click -> movements.teleport(click.player(), somewhereFrom(OUTSIDE, 500)));
        on.npc(VALAKAS)
                .spawn(this::prepare)
                .attack(this::struck)
                .castFinished(this::castFinished)
                .died(this::died);
        on.whenLoaded(this::restore);
    }

    private void tellOfTheLair(Talk talk) {
        final int players = lair().getPlayerCount();
        if (players < 50) {
            talk.open("31540-01.htm");
        } else if (players < 100) {
            talk.open("31540-02.htm");
        } else if (players < 150) {
            talk.open("31540-03.htm");
        } else if (players < MAX_PLAYERS) {
            talk.open("31540-04.htm");
        } else {
            talk.open("31540-05.htm");
        }
    }

    private void enterTheHall(Click click) {
        final Player player = click.player();
        // One stone is for one visit of the lair.
        if ((MAY_ENTER.of(player) == 1) || items.take(player, FLOATING_STONE, 1)) {
            movements.teleport(player, HALL_OF_FLAMES);
            MAY_ENTER.set(player, 1);
        } else {
            click.open("31540-06.htm");
        }
    }

    private void enterTheLair(Click click) {
        final Player player = click.player();
        final BossStatus status = bosses.status(VALAKAS);
        if (status == BossStatus.IN_FIGHT) {
            click.open("31385-02.htm");
        } else if ((status == BossStatus.DEAD) || (MAY_ENTER.of(player) == 0)) {
            click.open("31385-04.htm");
        } else if (lair().getPlayerCount() >= MAX_PLAYERS) {
            click.open("31385-03.htm");
        } else {
            MAY_ENTER.set(player, 0);
            lair().allowPlayerEntry(player, SECONDS_TO_ARRIVE);
            movements.teleport(player, somewhereFrom(ENTRANCE, 600));
            if (status == BossStatus.ALIVE) {
                bosses.setStatus(VALAKAS, BossStatus.WAITING);
                waitForTheRaid(bosses.find(VALAKAS));
            }
        }
    }

    private void restore() {
        final BossStatus status = bosses.status(VALAKAS);
        // Only a raid that waits or fights may come back after the restart.
        if ((status == BossStatus.ALIVE) || (status == BossStatus.DEAD)) {
            lair().oustAllPlayers();
        }
        switch (status) {
            case ALIVE -> hide(whereHeWas());
            case WAITING -> {
                final Npc valakas = whereHeWas();
                hide(valakas);
                waitForTheRaid(valakas);
            }
            case IN_FIGHT -> {
                final Npc valakas = whereHeWas();
                fights.of(valakas).timers = timers.with(valakas);
                watchTheFight(valakas);
            }
            case DEAD -> bosses.returnAt(VALAKAS, bosses.storedReturn(VALAKAS), this::comeBack);
        }
    }

    private Npc whereHeWas() {
        final Npc valakas = bosses.restore(VALAKAS, bosses.storedPlace(VALAKAS));
        movements.run(valakas);
        return valakas;
    }

    private void comeBack() {
        final Npc valakas = bosses.spawn(VALAKAS, FAR_PLACE);
        movements.run(valakas);
        hide(valakas);
        bosses.setStatus(VALAKAS, BossStatus.ALIVE);
    }

    private void hide(Npc valakas) {
        movements.teleport(valakas, HIDING_PLACE);
        death.prevent(valakas);
        movements.stay(valakas);
    }

    private void prepare(Npc valakas) {
        ai.neverReturn(valakas);
        ai.letWander(valakas, false);
    }

    private void waitForTheRaid(Npc valakas) {
        final TimerScope time = timers.with(valakas);
        fights.of(valakas).timers = time;
        time.after(GameSettings.RAID_BOSS.get().valakas().gathering(), () -> begin(valakas));
    }

    private void begin(Npc valakas) {
        final Fight fight = fights.of(valakas);
        fight.lastBlow = ClockBridge.gameMillis();
        movements.teleport(valakas, MIDDLE);
        fight.timers.after(UNTIL_THE_MUSIC, () -> {
            show(new MusicPlayed("BS03_A"));
            show(GestureShown.of(valakas, 3));
        });
        ValakasFilm.COMING.forEach(
                picture -> fight.timers.after(Duration.ofMillis(picture.atMillis()), () -> show(picture.of(valakas))));
        fight.timers.after(UNTIL_THE_FIGHT, () -> {
            bosses.setStatus(VALAKAS, BossStatus.IN_FIGHT);
            death.allow(valakas);
            watchTheFight(valakas);
            greetTheHero();
        });
    }

    private void greetTheHero() {
        if (!GameSettings.RAID_BOSS.get().valakas().greetsHeroes()) {
            return;
        }
        lair().getPlayersInside().stream()
                .filter(Ranks::isHero)
                .findFirst()
                .ifPresent(hero -> show(ScreenLineShown.of(
                        NpcStringId.S1_YOU_CANNOT_HOPE_TO_DEFEAT_ME_WITH_YOUR_MEAGER_STRENGTH,
                        Duration.ofSeconds(4),
                        hero.getName())));
    }

    private void watchTheFight(Npc valakas) {
        final TimerScope time = fights.of(valakas).timers;
        time.every(CHECK_PERIOD, () -> checkActivity(valakas));
        time.every(SKILL_PERIOD, () -> act(valakas));
    }

    private void checkActivity(Npc valakas) {
        if ((ClockBridge.gameMillis() - fights.of(valakas).lastBlow) > PATIENCE.toMillis()) {
            giveUp(valakas);
        } else {
            recover(valakas);
        }
    }

    private void giveUp(Npc valakas) {
        fights.of(valakas).timers.cancelAll();
        movements.stay(valakas);
        movements.teleport(valakas, FAR_PLACE);
        ai.giveUp(valakas);
        death.prevent(valakas);
        bosses.setStatus(VALAKAS, BossStatus.ALIVE);
        Health.fillHpMp(valakas);
        lair().oustAllPlayers();
    }

    private void recover(Npc valakas) {
        final double health = healthOf(valakas);
        final int level = casting.levelOn(valakas, RECOVERY);
        RECOVERIES.stream()
                .filter(recovery -> health < recovery.below())
                .findFirst()
                .filter(recovery -> recovery.level() != level)
                .ifPresent(recovery -> {
                    // While he walks no cast begins.
                    movements.stay(valakas);
                    // A lower level does not take the place of a higher one.
                    if (level > recovery.level()) {
                        casting.end(valakas, new SkillHolder(RECOVERY, level));
                    }
                    casting.cast(valakas, valakas, new SkillHolder(RECOVERY, recovery.level()));
                });
    }

    private static double healthOf(Npc valakas) {
        return valakas.getCurrentHp() / valakas.getMaxHp();
    }

    private void act(Npc valakas) {
        if (valakas.isCastingNow()) {
            return;
        }
        final Playable enemy = enemyOf(valakas);
        if (enemy == null) {
            walkAbout(valakas);
            return;
        }
        final SkillHolder skill = drawSkill(valakas);
        final int reach = Math.max(LEAST_REACH, skill.getSkill().getCastRange());
        if (LocationUtil.checkIfInRange(reach, valakas, enemy, true)) {
            movements.stay(valakas);
            casting.cast(valakas, enemy, skill);
        } else {
            movements.follow(valakas, enemy);
        }
    }

    /** @return whom he was after already or has drawn now; {@code null} when he sees nobody */
    private Playable enemyOf(Npc valakas) {
        final Fight fight = fights.of(valakas);
        if ((World.findObject(fight.enemy) instanceof Playable enemy)
                && !enemy.isDead()
                && valakas.isInSurroundingRegion(enemy)
                && !valakas.isLeavingAlone(enemy)
                && (random().nextInt(10) != 0)) {
            return enemy;
        }

        final List<Playable> seen = new ArrayList<>();
        neighbours.forEach(valakas, IN_VIEW, Playable.class, playable -> {
            if (!playable.isDead()
                    && !playable.isInvisible()
                    && !playable.isPet()
                    && !valakas.isLeavingAlone(playable)) {
                seen.add(playable);
            }
        });
        final Playable drawn = seen.isEmpty() ? null : oneOf(seen);
        fight.enemy = drawn == null ? 0 : drawn.getObjectId();
        return drawn;
    }

    private void walkAbout(Npc valakas) {
        if (random().nextInt(10) != 0) {
            return;
        }
        final int x = valakas.getX() + random().nextInt(-WALK, WALK + 1);
        final int y = valakas.getY() + random().nextInt(-WALK, WALK + 1);
        final Location end = movements.reachable(valakas, x, y);
        if ((end.getX() == x) && (end.getY() == y)) {
            movements.moveTo(valakas, new Location(x, y, valakas.getZ()));
        }
    }

    private SkillHolder drawSkill(Npc valakas) {
        final int percent = (int) (healthOf(valakas) * 100);
        if ((percent < 75) && (random().nextInt(150) == 0) && !valakas.isAffectedBySkill(LAVA_SKIN.getSkillId())) {
            return LAVA_SKIN;
        }
        if (playersAround(valakas) >= CROWD) {
            return oneOf(SKILLS_FOR_A_CROWD);
        }
        return oneOf(percent > 50 ? SKILLS : SKILLS_WHEN_WOUNDED);
    }

    private int playersAround(Npc valakas) {
        final List<Player> around = new ArrayList<>();
        neighbours.forEach(valakas, AROUND_HIM, Player.class, around::add);
        return around.size();
    }

    private void struck(Attack blow) {
        final Npc valakas = blow.npc();
        final Player player = blow.player();
        if (!lair().isInsideZone(player)) {
            death.kill(player, player);
            return;
        }
        // Of the last blow the script hears after the death, and whoever struck it stays.
        if (valakas.isInvul() || valakas.isDead()) {
            return;
        }
        if (bosses.status(VALAKAS) != BossStatus.IN_FIGHT) {
            movements.teleport(player, THROWN_OUT);
            return;
        }

        if ((Mounts.typeOf(player) == MountType.STRIDER) && !player.isAffectedBySkill(HINDER_STRIDER.getSkillId())) {
            casting.cast(valakas, player, HINDER_STRIDER);
        }
        fights.of(valakas).lastBlow = ClockBridge.gameMillis();
    }

    private void castFinished(Cast cast) {
        if (!ground().isCharacterInZone(cast.npc())) {
            movements.teleport(cast.npc(), MIDDLE);
        }
    }

    /** Whoever killed him. */
    private void died(Npc valakas) {
        // A raid has its own: another one can only be called by a game master.
        if ((bosses.status(VALAKAS) != BossStatus.ALIVE) && (valakas != bosses.find(VALAKAS))) {
            return;
        }

        final TimerScope fight = fights.of(valakas).timers;
        if (fight != null) {
            fight.cancelAll();
        }
        bosses.died(VALAKAS, nextReturn(), this::comeBack);

        show(new MusicPlayed("BS03_D"));
        show(CameraMoved.of(valakas, 1_200, 20, -10, 0, 13_000));
        final TimerScope scene = timers.with(valakas);
        ValakasFilm.END.forEach(picture -> scene.after(
                Duration.ofMillis(picture.atMillis()),
                () -> show(picture.of(valakas).angled(1, 0))));
        final TimerScope afterHim = timers.with(Lives.begin());
        afterHim.after(UNTIL_THE_CUBES, () -> leadOut(afterHim));
    }

    private static Instant nextReturn() {
        final RaidBossSettings.Valakas valakas = GameSettings.RAID_BOSS.get().valakas();
        final long spread = valakas.respawnSpread().toMillis();
        return Instant.ofEpochMilli(ClockBridge.wallMillis())
                .plus(valakas.respawn())
                .plusMillis(random().nextLong(-spread, spread + 1));
    }

    private void leadOut(TimerScope afterHim) {
        CUBES.forEach(place -> afterHim.inTurn(() -> {
            final Npc cube = spawns.spawn(TELEPORT_CUBE, place);
            timers.with(cube).after(TIME_TO_LEAVE, () -> spawns.despawn(cube));
        }));
        afterHim.after(TIME_TO_LEAVE, () -> {
            // Who is inside after his return belongs to the next raid.
            if (bosses.status(VALAKAS) == BossStatus.DEAD) {
                lair().oustAllPlayers();
            }
        });
    }

    private static void show(ViewEvent event) {
        lair().tell(event);
    }

    private static Location somewhereFrom(Location corner, int spread) {
        return new Location(
                corner.getX() + random().nextInt(spread), corner.getY() + random().nextInt(spread), corner.getZ());
    }

    private static <T> T oneOf(List<T> all) {
        return all.get(random().nextInt(all.size()));
    }

    private static BossZone lair() {
        return ZoneManager.getInstance().getZoneById(LAIR, BossZone.class);
    }

    private static NoRestartZone ground() {
        return ZoneManager.getInstance().getZoneById(GROUND, NoRestartZone.class);
    }

    private static RandomGenerator random() {
        return ClockBridge.random();
    }
}
