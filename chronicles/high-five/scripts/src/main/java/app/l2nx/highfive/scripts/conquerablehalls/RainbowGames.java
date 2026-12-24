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
package app.l2nx.highfive.scripts.conquerablehalls;

import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallBattle;
import app.l2nx.highfive.partition.InTurns;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/** One siege of Rainbow Springs: each clan plays in its arena, and the first to break the gourd there has the hall. */
@RequiredArgsConstructor
public final class RainbowGames implements HallBattle {
    static final int FIRST_GOURD = 35588;
    static final int FIRST_YETI = 35596;
    static final int CHEST = 35593;
    static final int ENRAGED_YETI = 35592;

    private static final int CHESTS_OF_AN_ARENA = 4;
    private static final Duration CHESTS_COME_BACK = Duration.ofSeconds(5);
    private static final Duration UNTIL_THE_FIRST_WORD = Duration.ofSeconds(10);
    private static final Duration BETWEEN_TWO_WORDS = Duration.ofMinutes(5);
    private static final int GOURD_HP_OF_A_DRINK = 1000;

    private static final int NECTAR = 2240;
    private static final int MINERAL_WATER = 2241;
    private static final int WATER = 2242;
    private static final int SULFUR = 2243;
    private static final int CURSE_OF_SULFUR = 4991;

    private final ClanHallSiege<RainbowGames> siege;
    private final RainbowRegistrations registrations;
    private final RainbowArenas places;
    private final Spawns spawns;
    private final Speech speech;
    private final TimerScope timers;

    private final List<Arena> arenas = new ArrayList<>();
    private final List<Npc> enraged = new ArrayList<>();
    /** One for all arenas, {@code null} until the first is chosen. */
    private RainbowWord word;

    @RequiredArgsConstructor
    private static final class Arena {
        private final Location center;
        private final Npc yeti;
        private final List<Npc> chests = new ArrayList<>();
        private Npc gourd;

        private Location placeOfTheGourd() {
            return new Location(center.getX() + 150, center.getY() + 150, center.getZ(), 1);
        }
    }

    @Override
    public void begins() {
        places.admitThoseInside(clan -> registrations.arenaOf(clan) >= 0);
        for (int i = 0; i < registrations.arenasInUse(); i++) {
            final Location center = RainbowArenas.PLACES.get(i);
            final Arena arena = new Arena(
                    center, spawns.spawn(FIRST_YETI + i, new Location(center.getX(), center.getY(), center.getZ(), 1)));
            arena.gourd = spawns.spawn(FIRST_GOURD + i, arena.placeOfTheGourd());
            arena.gourd.disableCoreAI(true);
            arena.gourd.setImmobilized(true);
            arenas.add(arena);
        }
        timers.every(CHESTS_COME_BACK, this::bringChests);
        timers.every(UNTIL_THE_FIRST_WORD, BETWEEN_TWO_WORDS, this::chooseWord);
    }

    @Override
    public void ends() {
        timers.cancelAll();
        for (Arena arena : arenas) {
            speech.shout(
                    arena.yeti,
                    NpcStringId
                            .GRARR_FOR_THE_NEXT_2_MINUTES_OR_SO_THE_GAME_ARENA_ARE_WILL_BE_CLEANED_THROW_ANY_ITEMS_YOU_DON_T_NEED_TO_THE_FLOOR_NOW);
            spawns.despawn(arena.gourd);
            spawns.despawn(arena.yeti);
            arena.chests.forEach(spawns::despawn);
        }
        arenas.clear();
        // Nectar alone calls about sixty for each gourd.
        new InTurns().sendAway(enraged, spawns::despawn);
        enraged.clear();
    }

    /** Empty until the first is chosen. */
    public Optional<RainbowWord> word() {
        return Optional.ofNullable(word);
    }

    private void bringChests() {
        for (Arena arena : arenas) {
            while (arena.chests.size() < CHESTS_OF_AN_ARENA) {
                arena.chests.add(spawns.spawn(
                        CHEST,
                        new Location(
                                arena.center.getX() + roll(801) - 400,
                                arena.center.getY() + roll(801) - 400,
                                arena.center.getZ())));
            }
        }
    }

    private void chooseWord() {
        word = RainbowWord.values()[roll(RainbowWord.values().length)];
        final ScreenLineShown line = ScreenLineShown.of(word.name(), Duration.ofSeconds(5));
        for (Arena arena : arenas) {
            Audience.emit(
                    line,
                    send -> World.forEachVisibleObjectInRange(
                            arena.yeti, Player.class, 750, player -> send.accept(player.getPort())));
        }
    }

    private static int roll(int bound) {
        return ClockBridge.random().nextInt(bound);
    }

    /** A drink for the yeti. */
    public void poured(SkillSeen drink) {
        final Player player = drink.caster();
        final int own = registrations.arenaOf(player.getClan());
        if (own < 0 || !drink.targets().contains(drink.npc()) || !drink.npc().isInsideRadius2D(player, 60)) {
            return;
        }
        switch (drink.skill().getId()) {
            case NECTAR -> {
                if (roll(100) < 10) {
                    enrageAYeti(player);
                }
                arenas.get(own).gourd.reduceCurrentHp(GOURD_HP_OF_A_DRINK, player, null);
            }
            case MINERAL_WATER -> Health.giveHp(arenas.get(another(own)).gourd, GOURD_HP_OF_A_DRINK);
            case WATER -> exchangeGourds(arenas.get(own), arenas.get(another(own)));
            case SULFUR -> curseTheOthers(player.getClan());
            default -> {}
        }
    }

    private void enrageAYeti(Player player) {
        final Npc yeti =
                spawns.spawn(ENRAGED_YETI, new Location(player.getX() + 10, player.getY() + 10, player.getZ()));
        enraged.add(yeti);
        speech.shout(yeti, NpcStringId.OOOH_WHO_POURED_NECTAR_ON_MY_HEAD_WHILE_I_WAS_SLEEPING);
    }

    /** There are at least two. */
    private int another(int own) {
        return (own + 1 + roll(arenas.size() - 1)) % arenas.size();
    }

    private static void exchangeGourds(Arena one, Arena other) {
        final Npc gourd = one.gourd;
        one.gourd = other.gourd;
        other.gourd = gourd;
        one.gourd.teleToLocation(one.placeOfTheGourd(), false);
        other.gourd.teleToLocation(other.placeOfTheGourd(), false);
    }

    private void curseTheOthers(Clan clan) {
        places.players()
                .filter(player -> player.getClan() != clan)
                .forEach(player ->
                        SkillData.getInstance().getSkill(CURSE_OF_SULFUR, 1).applyEffects(player, player));
    }

    public void opened(Kill chest) {
        arenas.forEach(arena -> arena.chests.remove(chest.npc()));
        if (registrations.arenaOf(chest.player().getClan()) >= 0) {
            chest.npc().dropItem(chest.player(), RainbowWord.letterOfAChest(roll(100)), 1);
        }
    }

    /** Water may have brought the gourd of another clan into the arena. */
    public void broken(Kill gourd) {
        final Clan clan = gourd.player().getClan();
        final int own = registrations.arenaOf(clan);
        if (own >= 0 && arenas.get(own).gourd == gourd.npc()) {
            siege.wonBy(clan);
        }
    }
}
