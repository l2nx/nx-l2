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
package app.l2nx.highfive.scripts.ai.bosses.Baium;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.raidboss.BossFight;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.GrandBosses;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Sight;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.ai.bosses.Threat;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * The emperor Baium sits as a statue on the roof of his tower. Whoever wakes him is the first he strikes; then five archangels come,
 * who fight the raid and him alike. Left alone he turns to stone again.
 *
 * @author BazookaRpm
 */
@RequiredArgsConstructor
public final class Baium implements Script, BossFight {
    private static final int BAIUM = 29020;
    private static final int STATUE = 29025;
    private static final int VORTEX = 31862;
    private static final int ARCHANGEL = 29021;
    private static final int TELEPORT_CUBE = 31842;
    private static final int BLOODED_FABRIC = 4295;

    private static final SkillHolder ORDINARY_ATTACK = new SkillHolder(4127, 1);
    private static final SkillHolder WIND_OF_FORCE = new SkillHolder(4128, 1);
    private static final SkillHolder EARTHQUAKE = new SkillHolder(4129, 1);
    private static final SkillHolder THUNDERBOLT = new SkillHolder(4130, 1);
    private static final SkillHolder STUN = new SkillHolder(4131, 1);
    private static final SkillHolder SPEAR = new SkillHolder(4132, 1);
    private static final SkillHolder HEAL_OF_AN_ANGEL = new SkillHolder(4133, 1);
    private static final SkillHolder HEAL_OF_BAIUM = new SkillHolder(4135, 1);
    private static final SkillHolder GIFT = new SkillHolder(4136, 1);
    private static final SkillHolder HINDER_STRIDER = new SkillHolder(4258, 1);

    private static final int ROOF = 70051;
    private static final Location PLACE = new Location(116033, 17447, 10107, 40188);
    private static final Location BEFORE_HIM = new Location(115910, 17337, 10105);
    private static final Location ENTRANCE = new Location(114077, 15882, 10078);
    private static final Location CUBE_PLACE = new Location(115017, 15549, 10090);
    private static final List<Location> OUTSIDE = List.of(
            new Location(108784, 16000, -4928), new Location(113824, 10448, -5164), new Location(115488, 22096, -5168));
    private static final int OUTSIDE_SPREAD = 100;
    private static final List<Location> PLACES_OF_ANGELS = List.of(
            new Location(115792, 16608, 10136, 0),
            new Location(115168, 17200, 10136, 0),
            new Location(115780, 15564, 10136, 13620),
            new Location(114880, 16236, 10136, 5400),
            new Location(114239, 17168, 10136, -1992));

    private static final int WAKER_WITHIN = 16_000;
    private static final int ANOTHER_WITHIN = 2_000;

    private static final Duration PATIENCE = Duration.ofMinutes(30);
    private static final Duration HEALS_HIMSELF_AFTER = Duration.ofMinutes(5);
    private static final double HEALS_HIMSELF_BELOW = 0.75;
    private static final Duration CHECK_PERIOD = Duration.ofMinutes(1);
    private static final Duration ANGELS_LOOK_AROUND = Duration.ofSeconds(5);
    private static final int SIGHT_OF_AN_ANGEL = 1_000;
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(15);

    private static final int THREAT_AT_SIGHT = 10_000;
    private static final int CHANCE_OF_A_SKILL = 10;

    /** From the weakest; the skills are tried in their order. */
    private static final List<Phase> PHASES = List.of(
            new Phase(0.25, 10_000, List.of(THUNDERBOLT, STUN, WIND_OF_FORCE, EARTHQUAKE)),
            new Phase(0.5, 6_000, List.of(THUNDERBOLT, STUN, WIND_OF_FORCE, EARTHQUAKE)),
            new Phase(0.75, 3_000, List.of(STUN, WIND_OF_FORCE, EARTHQUAKE)),
            new Phase(Double.POSITIVE_INFINITY, 2_000, List.of(WIND_OF_FORCE, EARTHQUAKE)));

    private static final int THREAT_KEPT_BEFORE_OTHERS = 1_000;

    private final GrandBosses bosses;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Scenes scenes;
    private final Speech speech;
    private final Items items;

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    /**
     * @param upTo the part of his health up to which it lasts
     * @param threatKeptBeforeHealers how easily a healer in sight draws him off
     */
    private record Phase(double upTo, int threatKeptBeforeHealers, List<SkillHolder> skills) {}

    /** From his awakening to his death. */
    private static final class Fight {
        private final Threat threat = new Threat();
        private long lastHit;
        /** Whom he strikes first; 0 after a restart. */
        private int waker;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(VORTEX).firstTalk("31862.html").pages("31862-04.html").link("ENTER", this::enter);
        on.npc(TELEPORT_CUBE).link("EXIT", click -> movements.teleport(click.player(), somewhereOutside()));
        on.npc(STATUE).link("WAKE_UP", this::wake);
        on.npc(BAIUM)
                .attack(this::struck)
                .sees(this::notice)
                .castFinished(this::castFinished)
                .died(this::died);
        on.npc(ARCHANGEL).attack(this::angelStruck);
        on.whenLoaded(this::restore);
        bosses.operate(BAIUM, this);
    }

    private void restore() {
        switch (bosses.status(BAIUM)) {
            // Nobody has struck him before a restart in the middle of his awakening.
            case ALIVE, WAITING -> turnToStone();
            case IN_FIGHT -> {
                final Npc baium = bosses.restore(BAIUM, bosses.storedPlace(BAIUM));
                fight(baium);
            }
            case DEAD -> bosses.returnAt(BAIUM, bosses.storedReturn(BAIUM), this::turnToStone);
        }
    }

    private void turnToStone() {
        bosses.setStatus(BAIUM, BossStatus.ALIVE);
        spawns.spawn(STATUE, PLACE);
    }

    private void enter(Click click) {
        switch (bosses.status(BAIUM)) {
            case DEAD -> click.open("31862-03.html");
            case WAITING, IN_FIGHT -> click.open("31862-02.html");
            case ALIVE -> {
                if (items.take(click.player(), BLOODED_FABRIC, 1)) {
                    movements.teleport(click.player(), ENTRANCE);
                } else {
                    click.open("31862-01.html");
                }
            }
        }
    }

    private static Location somewhereOutside() {
        final Location place = OUTSIDE.get(ClockBridge.random().nextInt(OUTSIDE.size()));
        return new Location(
                place.getX() + ClockBridge.random().nextInt(OUTSIDE_SPREAD),
                place.getY() + ClockBridge.random().nextInt(OUTSIDE_SPREAD),
                place.getZ());
    }

    private void wake(Click click) {
        if (bosses.status(BAIUM) != BossStatus.ALIVE) {
            return;
        }
        bosses.setStatus(BAIUM, BossStatus.WAITING);
        spawns.despawn(click.npc());
        final Npc baium = bosses.spawn(BAIUM, PLACE);
        ai.pause(baium);
        ai.letWander(baium, false);
        fights.of(baium).waker = click.player().getObjectId();

        final TimerScope awakening = timers.with(baium);
        awakening.after(Duration.ofMillis(50), () -> scene().gesture(baium, 2));
        awakening.after(Duration.ofSeconds(2), () -> {
            scene().earthquake(baium.getLocation(), 40, Duration.ofSeconds(10));
            scene().sound("BS02_A");
        });
        awakening.after(Duration.ofSeconds(10), () -> scene().gesture(baium, 3));
        awakening.after(Duration.ofSeconds(16), () -> bringHisFirstVictim(baium));
        awakening.after(Duration.ofSeconds(19), () -> strikeHisFirstVictim(baium));
        awakening.after(Duration.ofSeconds(27), () -> rise(baium));
    }

    private void bringHisFirstVictim(Npc baium) {
        final Player waker = wakerNear(baium);
        if (waker != null) {
            movements.teleport(waker, BEFORE_HIM);
        } else {
            forAnybodyNear(baium, another -> {
                fights.of(baium).waker = another.getObjectId();
                movements.teleport(another, BEFORE_HIM);
            });
        }
    }

    /** @return {@code null} for one who has left */
    private Player wakerNear(Npc baium) {
        final Player waker = World.getPlayer(fights.of(baium).waker);
        return (waker != null) && waker.isInsideRadius3D(baium, WAKER_WITHIN) ? waker : null;
    }

    private void forAnybodyNear(Npc baium, Consumer<Player> what) {
        World.forFirstVisibleObjectInRange(
                baium, Player.class, ANOTHER_WITHIN, player -> isOnTheRoof(player) && !player.isDead(), what);
    }

    private void strikeHisFirstVictim(Npc baium) {
        final Player waker = wakerNear(baium);
        if (waker != null) {
            scene().gesture(baium, 1);
            speech.say(baium, NpcStringId.HOW_DARE_YOU_WAKE_ME_NOW_YOU_SHALL_DIE, waker.getName());
            casting.cast(baium, waker, GIFT);
        }
        if (GameSettings.RAID_BOSS.get().baium().greetsHeroes()) {
            roof().getPlayersInside().stream()
                    .filter(Ranks::isHero)
                    .findFirst()
                    .ifPresent(hero -> scene().screenLine(
                                    NpcStringId
                                            .NOT_EVEN_THE_GODS_THEMSELVES_COULD_TOUCH_ME_BUT_YOU_S1_YOU_DARE_CHALLENGE_ME_IGNORANT_MORTAL,
                                    Duration.ofSeconds(4),
                                    hero.getName()));
        }
    }

    private void rise(Npc baium) {
        if (baium.isDead()) {
            return;
        }
        bosses.setStatus(BAIUM, BossStatus.IN_FIGHT);
        ai.resume(baium);
        ai.letWander(baium, true);
        fight(baium);
        final Player waker = World.getPlayer(fights.of(baium).waker);
        if ((waker != null) && !waker.isDead()) {
            ai.attack(baium, waker);
        } else {
            forAnybodyNear(baium, another -> ai.attack(baium, another));
        }
    }

    private void fight(Npc baium) {
        fights.of(baium).lastHit = ClockBridge.gameMillis();
        timers.with(baium).every(CHECK_PERIOD, () -> checkActivity(baium));
        for (Location place : PLACES_OF_ANGELS) {
            final Npc angel = spawns.spawn(ARCHANGEL, place, 0, false, true);
            timers.with(angel, baium).every(ANGELS_LOOK_AROUND, () -> lead(angel, baium));
        }
    }

    private void checkActivity(Npc baium) {
        if (baium.isDead()) {
            return;
        }
        final long quiet = ClockBridge.gameMillis() - fights.of(baium).lastHit;
        if (quiet > PATIENCE.toMillis()) {
            giveUp();
        } else if ((quiet > HEALS_HIMSELF_AFTER.toMillis())
                && (baium.getCurrentHp() < (baium.getMaxHp() * HEALS_HIMSELF_BELOW))) {
            casting.cast(baium, baium, HEAL_OF_BAIUM);
        }
    }

    private void giveUp() {
        // The fight may have led him off the roof.
        final Npc baium = bosses.find(BAIUM);
        if (baium != null) {
            spawns.despawn(baium);
        }
        clearTheRoof();
        turnToStone();
    }

    private void clearTheRoof() {
        movements.sendAway(roof(), _ -> true, Baium::somewhereOutside);
        for (Creature inside : roof().getCharactersInside()) {
            if (inside instanceof Npc npc) {
                spawns.despawn(npc);
            }
        }
    }

    /** Players first; with none of them near an angel turns on Baium. */
    private void lead(Npc angel, Npc baium) {
        if (angel.isDead() || baium.isDead()) {
            return;
        }
        if ((ai.enemyOf(angel) instanceof Player enemy) && isOnTheRoof(enemy)) {
            ai.attack(angel, enemy);
            return;
        }
        final Creature[] near = {baium};
        World.forFirstVisibleObjectInRange(
                angel,
                Playable.class,
                SIGHT_OF_AN_ANGEL,
                playable -> isOnTheRoof(playable) && !playable.isDead(),
                playable -> near[0] = playable);
        if (ai.enemyOf(angel) != near[0]) {
            ai.forgetHate(angel);
        }
        ai.attack(angel, near[0]);
    }

    private void struck(Attack hit) {
        final Npc baium = hit.npc();
        if (baium.isDead()) {
            return;
        }
        final Fight fight = fights.of(baium);
        fight.lastHit = ClockBridge.gameMillis();
        final Player attacker = hit.player();
        if ((Mounts.typeOf(attacker) == MountType.STRIDER)
                && !attacker.isAffectedBySkill(HINDER_STRIDER.getSkillId())
                && casting.canCast(baium, HINDER_STRIDER)) {
            casting.cast(baium, attacker, HINDER_STRIDER);
        }
        fight.threat.struck(hit);
        chooseSkill(baium);
    }

    private void angelStruck(Attack hit) {
        final Npc angel = hit.npc();
        if (angel.isDead()) {
            return;
        }
        final Npc baium = bosses.find(BAIUM);
        if (baium != null) {
            fights.of(baium).lastHit = ClockBridge.gameMillis();
        }

        if ((ClockBridge.random().nextInt(100) < 10) && casting.canCast(angel, SPEAR)) {
            final Creature enemy = ai.enemyOf(angel);
            if ((enemy != null) && (angel.calculateDistance3D(enemy) < SIGHT_OF_AN_ANGEL) && isOnTheRoof(enemy)) {
                casting.cast(angel, enemy, SPEAR);
            } else if (isOnTheRoof(hit.player())) {
                casting.cast(angel, hit.player(), SPEAR);
            }
        }
        if ((ClockBridge.random().nextInt(100) < 5)
                && (healthOf(angel) < 0.5)
                && casting.canCast(angel, HEAL_OF_AN_ANGEL)) {
            casting.cast(angel, angel, HEAL_OF_AN_ANGEL);
        }
    }

    /** His angels too: they are no friends of his. */
    private void notice(Sight sight) {
        final Npc baium = sight.npc();
        final Creature seen = sight.seen();
        if (!isOnTheRoof(seen) || (seen.getId() == STATUE)) {
            return;
        }
        final int kept = seen.isInCategory(CategoryType.CLERIC_GROUP)
                ? phaseOf(baium).threatKeptBeforeHealers()
                : THREAT_KEPT_BEFORE_OTHERS;
        fights.of(baium).threat.add(seen, THREAT_AT_SIGHT, kept);
        chooseSkill(baium);
    }

    private void castFinished(Cast cast) {
        final Npc baium = cast.npc();
        timers.with(baium).after(Duration.ofSeconds(1), () -> chooseSkill(baium));
        if (!baium.isDead() && !isOnTheRoof(baium)) {
            movements.teleport(baium, PLACE);
        }
    }

    private void chooseSkill(Npc baium) {
        if (baium.isDead() || baium.isCastingNow() || baium.isCoreAIDisabled() || !baium.isInCombat()) {
            return;
        }
        final Creature target = fights.of(baium).threat.strongest(baium);
        if (target == null) {
            return;
        }
        final SkillHolder skill = phaseOf(baium).skills().stream()
                .filter(_ -> ClockBridge.random().nextInt(100) < CHANCE_OF_A_SKILL)
                .findFirst()
                .orElse(ORDINARY_ATTACK);
        if (casting.canCast(baium, skill)) {
            casting.cast(baium, target, skill);
        }
    }

    private static Phase phaseOf(Npc baium) {
        final double health = healthOf(baium);
        return PHASES.stream()
                .filter(phase -> health <= phase.upTo())
                .findFirst()
                .orElseThrow();
    }

    private static double healthOf(Npc npc) {
        return npc.getCurrentHp() / npc.getMaxHp();
    }

    private void died(Npc baium) {
        // One that a game master has put up ends no fight.
        if (baium != bosses.find(BAIUM)) {
            return;
        }

        scene().sound("BS01_D");
        final RaidBossSettings.Baium settings = GameSettings.RAID_BOSS.get().baium();
        final long spread = settings.respawnSpread().toMillis();
        final Instant back = Instant.ofEpochMilli(ClockBridge.wallMillis())
                .plus(settings.respawn())
                .plusMillis(ClockBridge.random().nextLong(-spread, spread + 1));
        bosses.died(BAIUM, back, this::turnToStone);

        final Npc cube = spawns.spawn(TELEPORT_CUBE, CUBE_PLACE);
        timers.with(cube).after(TIME_TO_LEAVE, () -> {
            // A game master may have called him back, and the players inside are his next raid.
            if (bosses.status(BAIUM) == BossStatus.DEAD) {
                clearTheRoof();
            }
            spawns.despawn(cube);
        });
    }

    @Override
    public boolean skipWaiting() {
        return false;
    }

    @Override
    public boolean respawn() {
        if (bosses.status(BAIUM) != BossStatus.DEAD) {
            return false;
        }
        bosses.returnNow(BAIUM);
        return true;
    }

    @Override
    public boolean removeMinions() {
        if (bosses.status(BAIUM) != BossStatus.IN_FIGHT) {
            return false;
        }
        for (Creature inside : roof().getCharactersInside()) {
            if ((inside instanceof Npc npc) && (npc.getId() == ARCHANGEL)) {
                spawns.despawn(npc);
            }
        }
        return true;
    }

    @Override
    public boolean abort() {
        final BossStatus status = bosses.status(BAIUM);
        if ((status != BossStatus.WAITING) && (status != BossStatus.IN_FIGHT)) {
            return false;
        }
        giveUp();
        return true;
    }

    private static boolean isOnTheRoof(Creature creature) {
        return roof().isInsideZone(creature);
    }

    private static NoRestartZone roof() {
        return ZoneManager.getInstance().getZoneById(ROOF, NoRestartZone.class);
    }

    private Scene scene() {
        return scenes.in(roof());
    }
}
