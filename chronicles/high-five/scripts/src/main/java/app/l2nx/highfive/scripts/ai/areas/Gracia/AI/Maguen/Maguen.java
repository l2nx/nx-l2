/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.Maguen;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.quest.PartyDraw;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * The Maguens of the Seed of Annihilation: one comes to a player after the kill of an elite, shows one plasma after the other and gives
 * the one that is caught with the collector. Three of them make a blessing. Nemo hands out the collector and calls a Maguen for practice.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class Maguen implements Script {
    private static final int MAGUEN = 18839;
    private static final int NEMO = 32735;
    private static final int[] ELITES = {22750, 22751, 22752, 22753, 22757, 22758, 22759, 22763, 22764, 22765};

    private static final int COLLECTOR = 15487;
    private static final int COLLAR = 15488;
    private static final int ELITE_COLLAR = 15489;
    /** What the collector casts. */
    private static final int MAGUEN_MACHINE = 9060;

    /** In a thousand, and as much again for each of the party. */
    private static final int CHANCE_OF_A_MAGUEN = 10;

    private static final int NEAR_THE_BODY = 2000;
    private static final int MOST_FOR_PRACTICE = 18;
    private static final int NEAR_ITS_PLAYER = 100;
    private static final int SHOWS_NOTHING = 4;
    private static final int KINDS_OF_GESTURES = 3;
    private static final int MOST_OF_A_PLASMA = 3;
    private static final int CHANCE_OF_THE_LOWER_BLESSING = 70;

    private static final Duration A_LINE_STAYS = Duration.ofSeconds(4);
    private static final Duration ITS_TIME = Duration.ofMinutes(1);
    private static final Duration BETWEEN_TWO_LOOKS = Duration.ofSeconds(1);
    private static final Duration UNTIL_THE_FIRST_PLASMA = Duration.ofSeconds(4);
    private static final Duration UNTIL_THE_END_OF_THE_SHOW = Duration.ofMillis(500);
    private static final Duration UNTIL_THE_END_AFTER_A_BLESSING = Duration.ofSeconds(3);
    private static final Duration UNTIL_THE_END_AFTER_A_PLASMA = Duration.ofSeconds(1);

    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final Casting casting;
    private final Death death;
    private final Scenes scenes;
    private final Items items;
    private final ScriptState<Visit> visits = ScriptState.of(Visit.class, Visit::new);

    /** In the order of the looks that show them, from 1 on. */
    @RequiredArgsConstructor
    private enum Plasma {
        BISTAKON(6367, 6343, NpcStringId.ENOUGH_MAGUEN_PLASMA_BISTAKON_HAVE_GATHERED),
        COKRAKON(6368, 6365, NpcStringId.ENOUGH_MAGUEN_PLASMA_COKRAKON_HAVE_GATHERED),
        REPTILIKON(6369, 6366, NpcStringId.ENOUGH_MAGUEN_PLASMA_LEPTILIKON_HAVE_GATHERED);

        private static final List<Plasma> ALL = List.of(values());

        private final int skillId;
        private final int blessingId;
        private final NpcStringId enough;

        private static Plasma drawn() {
            return ALL.get(ClockBridge.random().nextInt(ALL.size()));
        }

        private SkillHolder skill(int level) {
            return new SkillHolder(skillId, level);
        }
    }

    /** Of a Maguen to its player. */
    private static final class Visit {
        private int playerHandle;
        private boolean isForPractice;
        /** {@code null} while it shows nothing. */
        private Plasma shown;
        /** The search for the player and what it shows then. They end with the catch. */
        private TimerScope steps;

        private TimerScope end;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ELITES).kill(this::mayCome);
        on.npc(MAGUEN).skillSeen(this::giveThePlasma).castFinished(this::weigh);
        on.npc(NEMO)
                .firstTalk("32735.html")
                .pages("32735-01.html")
                .link("giveCollector", this::giveTheCollector)
                .link("summonMaguen", this::callForPractice);
    }

    private void mayCome(Kill kill) {
        final Player killer = kill.player();
        final Party party = killer.getParty();
        if (party == null) {
            return;
        }
        final Player drawn = PartyDraw.draw(killer, kill.npc(), _ -> true);
        final int chance = CHANCE_OF_A_MAGUEN + (CHANCE_OF_A_MAGUEN * party.getMemberCount());
        if ((drawn != null)
                && (ClockBridge.random().nextInt(1000) < chance)
                && (kill.npc().calculateDistance3D(killer) < NEAR_THE_BODY)) {
            bring(kill.npc(), drawn, false);
        }
    }

    private void bring(Npc beside, Player player, boolean isForPractice) {
        final Npc maguen = spawns.summonNear(MAGUEN, beside.getLocation());
        final Visit visit = visits.of(maguen);
        visit.playerHandle = player.getObjectId();
        visit.isForPractice = isForPractice;
        visit.steps = timers.with(maguen, player);
        visit.end = timers.with(maguen, player);
        scenes.changeTitle(maguen, player.getName());
        movements.run(maguen);
        movements.follow(maguen, player);
        tell(player, NpcStringId.MAGUEN_APPEARANCE);
        visit.steps.every(BETWEEN_TWO_LOOKS, () -> lookForThePlayer(maguen, player, visit.steps));
        timers.with(maguen).after(ITS_TIME, () -> spawns.despawn(maguen));
    }

    private static void tell(Player player, NpcStringId line) {
        player.tell(ScreenLineShown.of(line, A_LINE_STAYS));
    }

    private void lookForThePlayer(Npc maguen, Player player, TimerScope steps) {
        if (maguen.calculateDistance3D(player) < NEAR_ITS_PLAYER) {
            steps.cancelAll();
            steps.after(UNTIL_THE_FIRST_PLASMA, () -> showTheFirst(maguen, steps));
        }
    }

    private void showTheFirst(Npc maguen, TimerScope steps) {
        movements.stay(maguen);
        show(maguen);
        steps.after(drawnWait(5000, 300), () -> showTheSecond(maguen, steps));
    }

    private void showTheSecond(Npc maguen, TimerScope steps) {
        scenes.changeLook(maguen, SHOWS_NOTHING);
        show(maguen);
        steps.after(drawnWait(4600, 600), () -> showTheThird(maguen, steps));
    }

    private void showTheThird(Npc maguen, TimerScope steps) {
        scenes.changeLook(maguen, SHOWS_NOTHING);
        show(maguen);
        steps.after(drawnWait(4200, 900), () -> endTheShow(maguen));
    }

    private static Duration drawnWait(long leastMillis, int moreMillis) {
        return Duration.ofMillis(leastMillis + ClockBridge.random().nextInt(moreMillis));
    }

    private void show(Npc maguen) {
        final Plasma plasma = Plasma.drawn();
        visits.of(maguen).shown = plasma;
        scenes.changeLook(maguen, 1 + plasma.ordinal());
        gesture(maguen);
    }

    private static void gesture(Npc maguen) {
        Replication.emit(
                maguen, GestureShown.of(maguen, 1 + ClockBridge.random().nextInt(KINDS_OF_GESTURES)));
    }

    private void endTheShow(Npc maguen) {
        visits.of(maguen).shown = null;
        scenes.changeLook(maguen, SHOWS_NOTHING);
        gesture(maguen);
        planTheEnd(maguen, UNTIL_THE_END_OF_THE_SHOW);
    }

    /** The first plan stands: the blessing ends as a skill too. */
    private void planTheEnd(Npc maguen, Duration wait) {
        final TimerScope end = visits.of(maguen).end;
        if (!end.isRunning()) {
            end.after(wait, () -> death.kill(maguen, null));
        }
    }

    private void takeAll(Player player) {
        Plasma.ALL.forEach(plasma -> take(player, plasma));
    }

    private void take(Player player, Plasma plasma) {
        casting.end(player, plasma.skill(1));
    }

    /** Once: no step is to come any more after the catch, nor when its player has left. */
    private void giveThePlasma(SkillSeen seen) {
        final Npc maguen = seen.npc();
        final Player player = seen.caster();
        final Visit visit = visits.of(maguen);
        if ((seen.skill().getId() != MAGUEN_MACHINE)
                || (visit.shown == null)
                || !visit.steps.isRunning()
                || (visit.playerHandle != player.getObjectId())) {
            return;
        }

        visit.steps.cancelAll();
        if (visit.isForPractice) {
            showTheCatch(maguen, player, visit.shown);
            return;
        }
        final int gathered = casting.levelOn(player, visit.shown.skillId);
        if (gathered < MOST_OF_A_PLASMA) {
            casting.cast(maguen, player, visit.shown.skill(gathered + 1));
        } else {
            takeAll(player);
            planTheEnd(maguen, UNTIL_THE_END_AFTER_A_PLASMA);
        }
    }

    /** As Nemo says, it is no real Maguen: the player sees the catch and gets no plasma. */
    private void showTheCatch(Npc maguen, Player player, Plasma plasma) {
        Replication.emit(maguen, SkillAnimationPlayed.of(maguen, player, plasma.skillId, 1, 0));
        scenes.changeLook(maguen, SHOWS_NOTHING);
        planTheEnd(maguen, UNTIL_THE_END_AFTER_A_PLASMA);
    }

    /** Two Maguens may give one plasma each at the same time, so there may be more than makes a blessing. */
    private void weigh(Cast cast) {
        final Npc maguen = cast.npc();
        final Player player = cast.target();
        final List<Plasma> gathered = Plasma.ALL.stream()
                .filter(plasma -> casting.levelOn(player, plasma.skillId) > 0)
                .toList();
        final int levels = gathered.stream()
                .mapToInt(plasma -> casting.levelOn(player, plasma.skillId))
                .sum();
        final Plasma full = gathered.stream()
                .filter(plasma -> casting.levelOn(player, plasma.skillId) == MOST_OF_A_PLASMA)
                .findFirst()
                .orElse(null);
        if (full != null) {
            tell(player, full.enough);
            take(player, full);
            bless(maguen, player, full);
        } else if (gathered.size() == Plasma.ALL.size()) {
            tell(player, NpcStringId.THE_PLASMAS_HAVE_FILLED_THE_AEROSCOPE_AND_ARE_HARMONIZED);
            takeAll(player);
            bless(maguen, player, Plasma.drawn());
        } else {
            if (levels >= MOST_OF_A_PLASMA) {
                tell(
                        player,
                        NpcStringId
                                .THE_PLASMAS_HAVE_FILLED_THE_AEROSCOPE_BUT_THEY_ARE_RAMMING_INTO_EACH_OTHER_EXPLODING_AND_DYING);
                takeAll(player);
            }
            planTheEnd(maguen, UNTIL_THE_END_AFTER_A_PLASMA);
        }
        scenes.changeLook(maguen, SHOWS_NOTHING);
    }

    private void bless(Npc maguen, Player player, Plasma plasma) {
        final int level = ClockBridge.random().nextInt(100) < CHANCE_OF_THE_LOWER_BLESSING ? 1 : 2;
        casting.cast(maguen, player, new SkillHolder(plasma.blessingId, level));
        if (ClockBridge.random().nextInt(10_000) == 0) {
            items.give(player, ClockBridge.random().nextInt(20) == 0 ? ELITE_COLLAR : COLLAR, 1);
        }
        planTheEnd(maguen, UNTIL_THE_END_AFTER_A_BLESSING);
    }

    private void giveTheCollector(Click click) {
        final Player player = click.player();
        if (items.has(player, COLLECTOR)) {
            click.open("32735-03.html");
        } else if (!player.isInventoryUnder90(false)) {
            click.open("32735-04.html");
        } else {
            items.give(player, COLLECTOR, 1);
            click.open("32735-02.html");
        }
    }

    private void callForPractice(Click click) {
        final Player player = click.player();
        if (practices().anyMatch(visit -> visit.playerHandle == player.getObjectId())
                || (practices().count() >= MOST_FOR_PRACTICE)) {
            click.open("32735-06.html");
            return;
        }
        bring(click.npc(), player, true);
        click.open("32735-05.html");
    }

    private Stream<Visit> practices() {
        return spawns.findAll(MAGUEN).stream()
                .filter(maguen -> !maguen.isDead())
                .map(visits::of)
                .filter(visit -> visit.isForPractice);
    }
}
