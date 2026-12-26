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
package app.l2nx.highfive.scripts.quests.Q00311_ExpulsionOfEvilSpirits;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.SavedDates;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.QuietStay;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * Expulsion of Evil Spirits (311)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00311_ExpulsionOfEvilSpirits implements Script {
    private static final ServerValue ALTAR_AGAIN_AT =
            ServerValue.named("Q00311_ExpulsionOfEvilSpirits", "altarAgainAt");

    // NPCs
    private static final int CHAIREN = 32655;
    private static final int ALTAR = 18811;
    private static final int VARANGKA = 18808;
    private static final int RETAINER = 18809;
    private static final int PAGE = 18810;

    // Items
    private static final int PROTECTION_SOULS_PENDANT = 14848;
    private static final int SOUL_CORE_CONTAINING_EVIL_SPIRIT = 14881;
    private static final int RAGNA_ORCS_AMULET = 14882;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_AN_AMULET = Map.ofEntries(
            Map.entry(22691, 0.694), // Ragna Orc
            Map.entry(22692, 0.716), // Ragna Orc Warrior
            Map.entry(22693, 0.736), // Ragna Orc Hero
            Map.entry(22694, 0.712), // Ragna Orc Commander
            Map.entry(22695, 0.698), // Ragna Orc Healer
            Map.entry(22696, 0.692), // Ragna Orc Shaman
            Map.entry(22697, 0.640), // Ragna Orc Seer
            Map.entry(22698, 0.716), // Ragna Orc Archer
            Map.entry(22699, 0.752), // Ragna Orc Sniper
            Map.entry(22701, 0.716), // Varangka's Dre Vanul
            Map.entry(22702, 0.662)); // Varangka's Destroyer

    // Skill
    private static final SkillHolder ALTARS_CURSE = new SkillHolder(6148, 1);
    private static final int LOOK_OF_THE_CURSE_MILLIS = 1000;

    // Locations
    private static final int ALTAR_ZONE = 20201;
    private static final Location ALTAR_PLACE = new Location(74120, -101920, -960, 32760);
    private static final Location VARANGKA_PLACE = new Location(74914, -101922, -967);

    // Misc
    private static final int MIN_LEVEL = 80;
    private static final int NO_LIMIT = 0;
    private static final int LOTS_OF_THE_KILLER = 2;
    private static final int CORES_FOR_A_PENDANT = 10;
    /** The least that multisell 2010 asks for anything. */
    private static final int AMULETS_FOR_THE_CHEAPEST_TRADE = 24;

    private static final int KILLS_TO_A_CORE = 100;
    /** With each kill from that one on a core is likelier by one part. */
    private static final double PARTS_OF_THE_CHANCE = 20;

    private static final int PERCENT_OF_HITS_THAT_CALL = 20;
    /** No blow of somebody else draws them off soon. */
    private static final int HATE_OF_THE_CALLER = 99999;

    private static final Duration BETWEEN_TWO_CURSES = Duration.ofSeconds(3);
    private static final Duration VARANGKA_WAITS = Duration.ofMinutes(10);
    private static final Duration LEAST_ABSENCE_OF_A_HELPER = Duration.ofMinutes(1);
    private static final Duration LONGEST_ABSENCE_OF_A_HELPER = Duration.ofMinutes(2);
    private static final Duration LEAST_ABSENCE_OF_THE_ALTAR = Duration.ofHours(4);
    private static final Duration LONGEST_ABSENCE_OF_THE_ALTAR = Duration.ofHours(8);

    private static final int HUNT_RAGNA_ORCS = 1;
    private static final QuestCounter KILLS = QuestCounter.named("kills");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final SavedDates dates;
    private final NpcAi ai;
    private final Casting casting;
    private final Death death;
    private final CalledNpc called = new CalledNpc();

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 311).items(SOUL_CORE_CONTAINING_EVIL_SPIRIT, RAGNA_ORCS_AMULET);

        quest.start(CHAIREN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32655-02.htm")
                .offer("32655-01.htm")
                .pages("32655-03.htm")
                .accept("32655-04.htm");
        quest.talk(CHAIREN).atStep(HUNT_RAGNA_ORCS).run(this::askForTheTrophies);
        quest.link(CHAIREN, "32655-15.html").atStep(HUNT_RAGNA_ORCS).open();
        quest.link(CHAIREN, "32655-11.html").atStep(HUNT_RAGNA_ORCS).run(this::sellAPendant);
        quest.link(CHAIREN, "32655-13.html").atStep(HUNT_RAGNA_ORCS).run(this::quit);

        final int[] hunted = CHANCES_OF_AN_AMULET.keySet().stream()
                .mapToInt(Integer::intValue)
                .toArray();
        quest.kill(hunted)
                .atStep(HUNT_RAGNA_ORCS)
                .byRandomMemberWithKillerLots(LOTS_OF_THE_KILLER)
                .run(this::hunt);
        quest.kill(VARANGKA).atStep(HUNT_RAGNA_ORCS).byEveryMember().run(this::takeThePendantOfTheCaller);

        on.npc(ALTAR).attack(this::struck);
        on.npc(VARANGKA).died(_ -> endTheFight());
        on.npc(RETAINER, PAGE).died(this::helperDied);
        on.whenLoaded(() -> {
            if (!dates.resume(ALTAR_AGAIN_AT, this::raiseTheAltar)) {
                raiseTheAltar();
            }
        });
    }

    private void askForTheTrophies(QuestTalk talk) {
        talk.open(hasTrophies(talk.player()) ? "32655-06.html" : "32655-05.html");
    }

    private void sellAPendant(QuestClick click) {
        switch (items.exchange(
                click.player(),
                Items.item(SOUL_CORE_CONTAINING_EVIL_SPIRIT, CORES_FOR_A_PENDANT),
                Items.item(PROTECTION_SOULS_PENDANT, 1))) {
            case DONE -> click.open("32655-11.html");
            case NOT_ENOUGH -> click.open("32655-12.html");
            case REFUSED -> {}
        }
    }

    private void quit(QuestClick click) {
        if (canTrade(click.player())) {
            click.open("32655-14.html");
        } else {
            click.progress().finishRepeatable();
            click.open("32655-13.html");
        }
    }

    private boolean hasTrophies(Player player) {
        return items.has(player, RAGNA_ORCS_AMULET) || items.has(player, SOUL_CORE_CONTAINING_EVIL_SPIRIT);
    }

    private boolean canTrade(Player player) {
        return (items.count(player, SOUL_CORE_CONTAINING_EVIL_SPIRIT) >= CORES_FOR_A_PENDANT)
                || (items.count(player, RAGNA_ORCS_AMULET) >= AMULETS_FOR_THE_CHEAPEST_TRADE);
    }

    private void hunt(QuestKill kill) {
        final Player player = kill.player();
        final Npc monster = kill.npc();
        final int kills = kill.progress().get(KILLS) + 1;
        final boolean coreFound = (kills >= KILLS_TO_A_CORE)
                && items.collect(
                        player,
                        monster,
                        SOUL_CORE_CONTAINING_EVIL_SPIRIT,
                        1,
                        NO_LIMIT,
                        ((kills - KILLS_TO_A_CORE) + 1) / PARTS_OF_THE_CHANCE);
        kill.progress().set(KILLS, coreFound ? 0 : kills);

        final double chance = CHANCES_OF_AN_AMULET.get(monster.getId());
        items.collect(player, monster, RAGNA_ORCS_AMULET, 1, 1, NO_LIMIT, chance, false);
    }

    private void takeThePendantOfTheCaller(QuestKill kill) {
        if (called.isCalledBy(kill.player())) {
            items.take(kill.player(), PROTECTION_SOULS_PENDANT, 1);
        }
    }

    private void raiseTheAltar() {
        final Npc altar = spawns.spawn(ALTAR, ALTAR_PLACE);
        death.prevent(altar);
        timers.with(altar).every(BETWEEN_TWO_CURSES, () -> curseTheUnprotected(altar));
    }

    private void curseTheUnprotected(Npc altar) {
        if (altar.isDead()) {
            return;
        }
        for (Player player : ZoneManager.getInstance().getZoneById(ALTAR_ZONE).getPlayersInside()) {
            if (!player.isDead() && !items.has(player, PROTECTION_SOULS_PENDANT)) {
                Replication.emit(
                        altar,
                        SkillAnimationPlayed.of(
                                altar,
                                player,
                                ALTARS_CURSE.getSkillId(),
                                ALTARS_CURSE.getSkillLevel(),
                                LOOK_OF_THE_CURSE_MILLIS));
                casting.strike(altar, player, ALTARS_CURSE);
            }
        }
    }

    private void struck(Attack attack) {
        final Player player = attack.player();
        if (!attack.npc().isDead()
                && quests.of(player, getClass()).isStarted()
                && items.has(player, PROTECTION_SOULS_PENDANT)
                && (ClockBridge.random().nextInt(100) < PERCENT_OF_HITS_THAT_CALL)
                && company().isEmpty()) {
            callVarangka(player);
        }
    }

    private void callVarangka(Player player) {
        final Npc varangka = spawns.spawn(VARANGKA, VARANGKA_PLACE);
        called.set(varangka, player);
        QuietStay.begin(
                varangka,
                VARANGKA_WAITS,
                timers,
                () -> company().stream().anyMatch(Npc::isInCombat),
                () -> company().forEach(spawns::despawn));

        final Npc retainer = spawns.spawn(RETAINER, besideVarangka());
        final Npc page = spawns.spawn(PAGE, besideVarangka());
        for (Npc npc : List.of(varangka, retainer, page)) {
            ai.attack(npc, player, HATE_OF_THE_CALLER);
        }
    }

    private static Location besideVarangka() {
        final RandomGenerator random = ClockBridge.random();
        return new Location(
                VARANGKA_PLACE.getX() + random.nextInt(10, 51),
                VARANGKA_PLACE.getY() + random.nextInt(10, 51),
                VARANGKA_PLACE.getZ());
    }

    private List<Npc> company() {
        return living(VARANGKA, RETAINER, PAGE);
    }

    private void helperDied(Npc helper) {
        final int helperId = helper.getId();
        for (Npc varangka : living(VARANGKA)) {
            timers.with(varangka)
                    .after(
                            between(LEAST_ABSENCE_OF_A_HELPER, LONGEST_ABSENCE_OF_A_HELPER),
                            () -> helpAgain(helperId, varangka));
        }
    }

    private void helpAgain(int helperId, Npc varangka) {
        // Her timers end with the body, not with the death.
        if (varangka.isDead()) {
            return;
        }
        final Npc helper = spawns.spawnNear(helperId, varangka.getLocation());
        final Creature enemy = ai.enemyOf(varangka);
        if (enemy != null) {
            ai.attack(helper, enemy, HATE_OF_THE_CALLER);
        }
    }

    /** Whoever killed her. */
    private void endTheFight() {
        living(ALTAR, RETAINER, PAGE).forEach(npc -> death.kill(npc, null));
        dates.runAt(
                ALTAR_AGAIN_AT,
                Instant.ofEpochMilli(ClockBridge.wallMillis())
                        .plus(between(LEAST_ABSENCE_OF_THE_ALTAR, LONGEST_ABSENCE_OF_THE_ALTAR)),
                this::raiseTheAltar);
    }

    private List<Npc> living(Integer... npcIds) {
        return Stream.of(npcIds)
                .map(spawns::find)
                .filter(npc -> (npc != null) && !npc.isDead())
                .toList();
    }

    private static Duration between(Duration least, Duration most) {
        return Duration.ofMillis(ClockBridge.random().nextLong(least.toMillis(), most.toMillis() + 1));
    }
}
