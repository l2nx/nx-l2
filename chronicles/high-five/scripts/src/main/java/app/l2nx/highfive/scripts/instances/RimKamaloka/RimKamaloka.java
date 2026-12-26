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
package app.l2nx.highfive.scripts.instances.RimKamaloka;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.shop.Points;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/** @author Mobius */
@RequiredArgsConstructor
public final class RimKamaloka implements Script {
    private static final int PATHFINDER = 32484;
    private static final int REWARDER = 32485;

    private static final int LEVELS_APART = 5;
    private static final int PRICE = 1_000;

    private static final Duration RUN_IS_TAKEN_AFTER = Duration.ofMinutes(10);
    private static final Duration HUNT = Duration.ofMinutes(20);

    private static final int STRONG_BLOW_IS_OVER = 40;

    private static final int HEIGHT_ABOVE_THE_OTHER = 20;
    private static final int HATE_OF_THE_CALLED = 9_999;
    private static final int SECONDS_LEFT_ALONE = 10;

    private static final int ESSENCE_OF_KAMALOKA = 13002;

    private static final int[] TEMPLATE_IDS = {46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56};
    private static final List<Level> LEVELS = List.of(
            Level.builder()
                    .link("0")
                    .template(46)
                    .level(25)
                    .entrance(new Location(10025, -219868, -8021))
                    .kanabion(22452)
                    .essences(2)
                    .prizes(List.of(10839, 10838, 10837, 10836, 12824))
                    .build(),
            Level.builder()
                    .link("1")
                    .template(47)
                    .level(30)
                    .entrance(new Location(15617, -219883, -8021))
                    .kanabion(22455)
                    .essences(3)
                    .prizes(List.of(10838, 10837, 10836, 10840, 12825))
                    .build(),
            Level.builder()
                    .link("2")
                    .template(48)
                    .level(35)
                    .entrance(new Location(22742, -220079, -7802))
                    .kanabion(22458)
                    .essences(3)
                    .prizes(List.of(10841, 10842, 10843, 10844, 12826))
                    .build(),
            Level.builder()
                    .link("3")
                    .template(49)
                    .level(40)
                    .entrance(new Location(8559, -212987, -7802))
                    .kanabion(22461)
                    .essences(5)
                    .prizes(List.of(10842, 10843, 10844, 10845, 12827))
                    .build(),
            Level.builder()
                    .link("4")
                    .template(50)
                    .level(45)
                    .entrance(new Location(15867, -212994, -7802))
                    .kanabion(22464)
                    .essences(7)
                    .prizes(List.of(10846, 10847, 10848, 10849, 12828))
                    .build(),
            Level.builder()
                    .link("5")
                    .template(51)
                    .level(50)
                    .entrance(new Location(23038, -213052, -8007))
                    .kanabion(22467)
                    .essences(8)
                    .prizes(List.of(10847, 10848, 10849, 10850, 12829))
                    .build(),
            Level.builder()
                    .link("6")
                    .template(52)
                    .level(55)
                    .entrance(new Location(9139, -205132, -8007))
                    .kanabion(22470)
                    .essences(10)
                    .prizes(List.of(10851, 10852, 10853, 10854, 12830))
                    .build(),
            Level.builder()
                    .link("7")
                    .template(53)
                    .level(60)
                    .entrance(new Location(15943, -205740, -8008))
                    .kanabion(22473)
                    .essences(12)
                    .prizes(List.of(10852, 10853, 10854, 10855, 12831))
                    .build(),
            Level.builder()
                    .link("8")
                    .template(54)
                    .level(65)
                    .entrance(new Location(22343, -206237, -7991))
                    .kanabion(22476)
                    .essences(13)
                    .prizes(List.of(10856, 10857, 10858, 10859, 12832))
                    .build(),
            Level.builder()
                    .link("9")
                    .template(55)
                    .level(70)
                    .entrance(new Location(41496, -219694, -8759))
                    .kanabion(22479)
                    .essences(15)
                    .prizes(List.of(10857, 10858, 10859, 10860, 12833))
                    .build(),
            Level.builder()
                    .link("10")
                    .template(56)
                    .level(75)
                    .entrance(new Location(48137, -219716, -8759))
                    .kanabion(22482)
                    .essences(17)
                    .prizes(List.of(10861, 12834, 10862, 10863, 10864))
                    .build());

    private final Reflections reflections;
    private final Timers timers;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Movements movements;
    private final Items items;

    private final ScriptState<Target> targets = ScriptState.of(Target.class, Target::new);

    @Builder(toBuilder = true)
    private record Level(
            String link, int template, int level, Location entrance, int kanabion, int essences, List<Integer> prizes) {
        private int idOf(Kind kind) {
            return kanabion + kind.ordinal();
        }

        private boolean suits(Player player) {
            return player.isGM() || (Math.abs(player.getLevel() - level) <= LEVELS_APART);
        }
    }

    @Builder(toBuilder = true)
    private record Dungeon(Level level, ReflectionScope<Run> runs) {}

    @Builder(toBuilder = true)
    private record Chances(int doppler, int voider) {
        private Optional<Kind> draw() {
            final int roll = ClockBridge.random().nextInt(100);
            if (roll < doppler) {
                return Optional.of(Kind.DOPPLER);
            }
            return roll < (doppler + voider) ? Optional.of(Kind.VOIDER) : Optional.empty();
        }
    }

    /** In the order of their ids. */
    @RequiredArgsConstructor
    private enum Kind {
        KANABION(
                Chances.builder().doppler(5).build(),
                Chances.builder().doppler(15).build(),
                Chances.builder().doppler(30).voider(10).build()),
        DOPPLER(
                Chances.builder().doppler(5).voider(5).build(),
                Chances.builder().doppler(10).voider(10).build(),
                Chances.builder().doppler(30).voider(30).build()),
        VOIDER(
                Chances.builder().voider(5).build(),
                Chances.builder().voider(20).build(),
                Chances.builder().voider(50).build());

        private final Chances byAStrongFirstBlow;
        private final Chances byItsDeath;
        private final Chances byAnOverhit;
    }

    private static final class Run {
        private final Map<Kind, Integer> slain = new EnumMap<>(Kind.class);
        private Location wayOut;
        private boolean huntOver;
        private int grade;
        private boolean paid;

        private int slain(Kind kind) {
            return slain.getOrDefault(kind, 0);
        }
    }

    private static final class Target {
        private boolean struck;
        private int secondsAlone;
    }

    @Override
    public void register(ScriptRegistration on) {
        final NpcHooks pathfinder = on.npc(PATHFINDER)
                .firstTalk("npc_rim_maker001.htm")
                .pages(
                        "npc_rim_maker001.htm",
                        "npc_rim_maker001a.htm",
                        "npc_rim_maker001b.htm",
                        "npc_rim_maker001ba.htm",
                        "npc_rim_maker007.htm",
                        "npc_rim_maker010.htm",
                        "npc_rim_maker011.htm")
                .link("challenge", RimKamaloka::showTheLevels);
        final List<Dungeon> dungeons = LEVELS.stream()
                .map(level -> new Dungeon(level, reflections.of(level.template(), Run.class, Run::new)))
                .toList();
        for (Dungeon dungeon : dungeons) {
            pathfinder.link(dungeon.level().link(), click -> enter(click, dungeon));
            for (Kind kind : Kind.values()) {
                dungeon.runs()
                        .npc(on, dungeon.level().idOf(kind))
                        .attack(hit -> strike(hit, dungeon, kind))
                        .kill(kill -> count(kill, dungeon, kind));
            }
        }
        on.npc(REWARDER)
                .firstTalk("npc_rim_gift_giver001.htm")
                .link("Reward", click -> inItsDungeon(click, dungeons, this::reward))
                .link("Exit", click -> inItsDungeon(click, dungeons, this::leadOut));
    }

    /** The same worker stands in the runs of all levels, and a link belongs to an NPC once. */
    private static void inItsDungeon(Click click, List<Dungeon> dungeons, BiConsumer<Click, Dungeon> answer) {
        dungeons.stream()
                .filter(dungeon -> dungeon.runs().isInside(click.npc()))
                .forEach(dungeon -> answer.accept(click, dungeon));
    }

    private static void showTheLevels(Click click) {
        final String price = costsPoints() ? "; " + PRICE + " PC Cafe points are required" : "";
        click.open("npc_rim_maker002_" + click.npc().getCastle().getResidenceId() + ".htm", Map.of("price", price));
    }

    private static boolean costsPoints() {
        return GameSettings.PC_CAFE.get().enabled();
    }

    private void enter(Click click, Dungeon dungeon) {
        final Player player = click.player();
        final Level level = dungeon.level();
        final ReflectionScope<Run> runs = dungeon.runs();
        if (runs.hasRun(player) && !level.suits(player)) {
            tellOfTheLevel(player);
            return;
        }

        final Location outside = new Location(player);
        final EntryOutcome outcome = runs.enterTogether(
                player,
                List.of(player),
                level.entrance(),
                _ -> mayBegin(click, level),
                EntryRule.noneLocked(TEMPLATE_IDS));
        if (outcome == EntryOutcome.NEW) {
            if (costsPoints()) {
                Points.PC_CAFE.take(player, PRICE);
            }
            begin(player, runs, outside);
        }
    }

    private static boolean mayBegin(Click click, Level level) {
        final Player player = click.player();
        if (player.isInParty()) {
            player.tell(MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT);
            return false;
        }
        if (!level.suits(player)) {
            tellOfTheLevel(player);
            click.open("npc_rim_maker004.htm");
            return false;
        }
        if (costsPoints() && (Points.PC_CAFE.obstacle(player, PRICE) != null)) {
            click.open("npc_rim_maker003.htm");
            return false;
        }
        return true;
    }

    private static void tellOfTheLevel(Player player) {
        player.tell(MessageShown.builder(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY)
                .player(player.getAppearance().getVisibleName())
                .build());
    }

    private void begin(Player player, ReflectionScope<Run> runs, Location outside) {
        final Run run = runs.of(player);
        run.wayOut = outside;
        runs.setExit(player, outside);
        runs.spawnGroup(player, "kanabions");
        runs.lockAfter(player, RUN_IS_TAKEN_AFTER);
        final int reflection = player.getInstanceId();
        runs.timers(player).after(HUNT, () -> endTheHunt(run, runs, reflection));
    }

    private void strike(Attack hit, Dungeon dungeon, Kind kind) {
        final Npc struck = hit.npc();
        final Target target = targets.of(struck);
        target.secondsAlone = 0;
        // The HP are no sign of the first blow: they are taken before a script hears of it.
        if (target.struck) {
            return;
        }
        target.struck = true;
        if (((hit.damage() * 100L) / struck.getMaxHp()) > STRONG_BLOW_IS_OVER) {
            call(kind.byAStrongFirstBlow, dungeon, struck, hit.player());
        }
    }

    private void count(Kill kill, Dungeon dungeon, Kind kind) {
        dungeon.runs().of(kill.npc()).slain.merge(kind, 1, Integer::sum);
        final boolean isOverhit = (kill.npc() instanceof Attackable monster) && monster.isOverhit();
        call(isOverhit ? kind.byAnOverhit : kind.byItsDeath, dungeon, kill.npc(), kill.player());
    }

    private void call(Chances chances, Dungeon dungeon, Npc other, Player player) {
        // A kill is told seconds after the death.
        if (dungeon.runs().of(other).huntOver) {
            return;
        }
        chances.draw().ifPresent(kind -> {
            final Location place =
                    new Location(other.getX(), other.getY(), other.getZ() + HEIGHT_ABOVE_THE_OTHER, other.getHeading());
            final Npc called = spawns.spawn(dungeon.level().idOf(kind), place, other.getInstanceId());
            ai.attack(called, player, HATE_OF_THE_CALLED);
            timers.with(called).every(Duration.ofSeconds(1), () -> vanishWhenLeftAlone(called));
        });
    }

    private void vanishWhenLeftAlone(Npc called) {
        final Target target = targets.of(called);
        target.secondsAlone++;
        if ((target.secondsAlone > SECONDS_LEFT_ALONE) && !called.isDead()) {
            spawns.despawn(called);
        }
    }

    private static void endTheHunt(Run run, ReflectionScope<Run> runs, int reflection) {
        run.huntOver = true;
        run.grade = RimGrade.of(run.slain(Kind.KANABION), run.slain(Kind.DOPPLER), run.slain(Kind.VOIDER));
        runs.clear(reflection);
        runs.spawnGroup(reflection, "rewarder");
    }

    private void reward(Click click, Dungeon dungeon) {
        click.open("npc_rim_gift_giver003.htm");
        final Player player = click.player();
        final Run run = dungeon.runs().of(click.npc());
        if (run.paid || (run.grade == 0) || !dungeon.runs().members(click.npc()).contains(player)) {
            return;
        }
        run.paid = true;
        player.tell(ServerTextShown.builder(ScriptText.KAMALOKA_GRADE)
                .number(run.grade)
                .build());
        items.give(player, ESSENCE_OF_KAMALOKA, dungeon.level().essences());
        items.give(player, dungeon.level().prizes().get(run.grade - 1), 1);
    }

    private void leadOut(Click click, Dungeon dungeon) {
        movements.teleport(click.player(), dungeon.runs().of(click.npc()).wayOut, 0);
    }
}
