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
package app.l2nx.highfive.scripts.quests.Q00333_HuntOfTheBlackLion;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.random.RandomGenerator;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Hunt Of The Black Lion (333)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00333_HuntOfTheBlackLion implements Script {
    // NPCs
    private static final int ABYSSAL_CELEBRANT_UNDRIAS = 30130;
    private static final int BLACKSMITH_RUPIO = 30471;
    private static final int IRON_GATES_LOCKIRIN = 30531;
    private static final int MERCENARY_CAPTAIN_SOPHYA = 30735;
    private static final int MERCENARY_REEDFOOT = 30736;
    private static final int GUILDSMAN_MORGON = 30737;

    // Items
    private static final int BLACK_LION_MARK = 1369;
    private static final int LIONS_CLAW = 3675;
    private static final int LIONS_EYE = 3676;
    private static final int GUILD_COIN = 3677;
    /** In the order in which they are handed over. */
    private static final int[] CARGO_BOXES = {3440, 3441, 3442, 3443};

    private static final int[] ORDERS =
            Arrays.stream(Mission.values()).mapToInt(mission -> mission.order).toArray();
    private static final int[] TROPHIES =
            Arrays.stream(Mission.values()).mapToInt(mission -> mission.trophy).toArray();

    // Rewards
    private static final int ALACRITY_POTION = 735;
    private static final int SCROLL_OF_ESCAPE = 736;
    private static final int HEALING_POTION = 1061;
    private static final int SOULSHOT_D_GRADE = 1463;
    private static final int SPIRITSHOT_D_GRADE = 2510;
    private static final int ADENA_FOR_A_TROPHY = 35;
    private static final int ADENA_FOR_A_RELIC = 30_000;
    private static final int DISCHARGE_PAY = 12_400;

    /** What Reedfoot finds in a box for a draw out of 100 below the number, one of the list; for any other draw a piece of a relic. */
    private static final NavigableMap<Integer, List<Cargo>> CARGO = new TreeMap<>(Map.of(
            40,
            List.of(
                    new Cargo(3444, "30736-04a.html"), // Gludio Apples
                    new Cargo(3445, "30736-04b.html"), // Dion Corn Meal
                    new Cargo(3446, "30736-04c.html")), // Dire Wolf Pelts
            60,
            List.of(
                    new Cargo(3447, "30736-04d.html"), // Moonstone
                    new Cargo(3448, "30736-04e.html"), // Gludio Wheat Flour
                    new Cargo(3449, "30736-04f.html")), // Spidersilk Rope
            70,
            List.of(
                    new Cargo(3450, "30736-04g.html"), // Alexandrite
                    new Cargo(3451, "30736-04h.html"), // Silver Tea Service
                    new Cargo(3452, "30736-04i.html")), // Mechanic Golem Spare Parts
            75,
            List.of(
                    new Cargo(3453, "30736-04j.html"), // Fire Emerald
                    new Cargo(3454, "30736-04k.html"), // Avellan Silk Frock
                    new Cargo(3455, "30736-04l.html")), // Feriotic Porcelain Urn
            76,
            List.of(new Cargo(3456, "30736-04m.html")))); // Imperial Diamond

    // Monsters
    private static final Map<Integer, Prey> MONSTERS = Map.ofEntries(
            Map.entry(20160, prey(Mission.UNDEAD, 0.50, 0.11)), // Neer Crawler
            Map.entry(20171, prey(Mission.UNDEAD, 0.60, 0.08)), // Specter
            Map.entry(20197, prey(Mission.UNDEAD, 0.60, 0.09)), // Sorrow Maiden
            Map.entry(20198, prey(Mission.UNDEAD, 0.50, 0.12)), // Neer Crawler Berserker
            Map.entry(20200, prey(Mission.UNDEAD, 0.50, 0.13)), // Strain
            Map.entry(20201, prey(Mission.UNDEAD, 0.50, 0.15)), // Ghoul
            Map.entry(20207, prey(Mission.OL_MAHUM, 0.50, 0.09)), // Ol Mahum Guerilla
            Map.entry(20208, prey(Mission.OL_MAHUM, 0.50, 0.10)), // Ol Mahum Raider
            Map.entry(20209, prey(Mission.OL_MAHUM, 0.50, 0.11)), // Ol Mahum Marksman
            Map.entry(20210, prey(Mission.OL_MAHUM, 0.50, 0.12)), // Ol Mahum Sergeant
            Map.entry(20211, prey(Mission.OL_MAHUM, 0.50, 0.13)), // Ol Mahum Captain
            Map.entry(20251, prey(Mission.DELU_LIZARDMEN, 0.50, 0.14)), // Delu Lizardman
            Map.entry(20252, prey(Mission.DELU_LIZARDMEN, 0.50, 0.14)), // Delu Lizardman Scout
            Map.entry(20253, prey(Mission.DELU_LIZARDMEN, 0.50, 0.15)), // Delu Lizardman Warrior
            Map.entry(20157, prey(Mission.MARSH_STAKATO, 0.55, 0.12)), // Marsh Stakato
            Map.entry(20230, prey(Mission.MARSH_STAKATO, 0.60, 0.13)), // Marsh Stakato Worker
            Map.entry(20232, prey(Mission.MARSH_STAKATO, 0.56, 0.14)), // Marsh Stakato Soldier
            Map.entry(20234, prey(Mission.MARSH_STAKATO, 0.60, 0.15))); // Marsh Stakato Drone

    // Quest Monsters
    private static final int DELU_LIZARDMAN_HEADHUNTER = 27151;
    private static final int MARSH_STAKATO_MARQUESS = 27152;
    private static final int PERCENT_OF_HEADHUNTERS = 3;
    private static final int PERCENT_OF_A_MARQUESS = 2;
    private static final Duration AVENGERS_STAY = Duration.ofMinutes(10);

    // Misc
    private static final int MIN_LEVEL = 25;
    private static final int NO_LIMIT = 0;
    private static final int WAR_MISSION = 1;
    private static final int CLAWS_FOR_SUPPLIES = 10;
    private static final int EYES_FOR_THE_BEST_SUPPLIES = 8;
    private static final int PRICE_OF_AN_OPENED_BOX = 650;
    private static final int PRICE_OF_THE_FIRST_NEWS = 200;
    private static final int NEWS_OF_REEDFOOT = 20;
    private static final int COINS_FOR_THE_BEST_PAY = 80;

    /** Since Sophya has paid for trophies the last time. */
    private static final QuestCounter NEWS_BOUGHT = QuestCounter.named("newsBought");

    private static final int MOST_NEWS = 3;

    /** The four fronts of the war; a mercenary fights at one of them at a time. */
    @RequiredArgsConstructor
    private enum Mission {
        UNDEAD("30735-10.html", 3671, 3848, 3440),
        OL_MAHUM("30735-11.html", 3672, 3849, 3441),
        DELU_LIZARDMEN("30735-12.html", 3673, 3850, 3442),
        MARSH_STAKATO("30735-13.html", 3674, 3851, 3443);

        private final String page;
        private final int order;
        private final int trophy;
        private final int cargoBox;
    }

    /** Falls into four pieces, which Rupio puts together, and is sought by one collector. */
    @RequiredArgsConstructor
    private enum Relic {
        STATUE_OF_SHILEN(
                ABYSSAL_CELEBRANT_UNDRIAS,
                3461,
                new int[] {3457, 3458, 3459, 3460},
                "30736-04n.html",
                "30471-03.html",
                "30471-04.html",
                "30471-05.html"),
        ANCIENT_TABLET(
                IRON_GATES_LOCKIRIN,
                3466,
                new int[] {3462, 3463, 3464, 3465},
                "30736-04o.html",
                "30471-06.html",
                "30471-07.html",
                "30471-08.html");

        private final int collector;
        private final int whole;
        private final int[] pieces;
        private final String pageOfAPiece;
        /** Also the link that asks Rupio for it. */
        private final String pageOfMissingPieces;

        private final String pageOfSuccess;
        private final String pageOfFailure;
    }

    @Builder(toBuilder = true)
    private record Prey(Mission mission, double chanceOfATrophy, double chanceOfABox) {}

    @Builder(toBuilder = true)
    private record Cargo(int item, String page) {}

    /** One of the kinds, as many as named. */
    @Builder(toBuilder = true)
    private record Supplies(
            int healingPotions, int soulshots, int spiritshots, int scrolls, int alacrityPotions, String page) {}

    private static final Supplies FIRST_SUPPLIES = Supplies.builder()
            .healingPotions(20)
            .soulshots(100)
            .spiritshots(50)
            .scrolls(20)
            .alacrityPotions(3)
            .page("30735-17a.html")
            .build();
    private static final Supplies BETTER_SUPPLIES = Supplies.builder()
            .healingPotions(25)
            .soulshots(200)
            .spiritshots(100)
            .scrolls(20)
            .alacrityPotions(3)
            .page("30735-18b.html")
            .build();
    private static final Supplies BEST_SUPPLIES = Supplies.builder()
            .healingPotions(50)
            .soulshots(400)
            .spiritshots(200)
            .scrolls(30)
            .alacrityPotions(4)
            .page("30735-19b.html")
            .build();

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    /** Kept on each avenger: whose kill has brought it. */
    private final ScriptState<CalledNpc> avengers = ScriptState.of(CalledNpc.class, CalledNpc::new);

    private static Prey prey(Mission mission, double chanceOfATrophy, double chanceOfABox) {
        return Prey.builder()
                .mission(mission)
                .chanceOfATrophy(chanceOfATrophy)
                .chanceOfABox(chanceOfABox)
                .build();
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 333).items(questItems());

        registerSophya(quest);
        registerTheMissions(quest);
        registerReedfoot(quest);
        registerMorgon(quest);
        registerTheRelics(quest);

        MONSTERS.forEach((monster, prey) ->
                quest.kill(monster).atStep(WAR_MISSION).byKiller().run(kill -> hunt(kill, prey)));
        quest.kill(DELU_LIZARDMAN_HEADHUNTER)
                .atStep(WAR_MISSION)
                .byEveryMember()
                .run(kill -> defeatAnAvenger(kill, Mission.DELU_LIZARDMEN, 4));
        quest.kill(MARSH_STAKATO_MARQUESS)
                .atStep(WAR_MISSION)
                .byEveryMember()
                .run(kill -> defeatAnAvenger(kill, Mission.MARSH_STAKATO, 8));
    }

    private static int[] questItems() {
        final List<int[]> kinds = List.of(
                new int[] {BLACK_LION_MARK, LIONS_CLAW, LIONS_EYE, GUILD_COIN},
                CARGO_BOXES,
                ORDERS,
                TROPHIES,
                Relic.STATUE_OF_SHILEN.pieces,
                Relic.ANCIENT_TABLET.pieces,
                new int[] {Relic.STATUE_OF_SHILEN.whole, Relic.ANCIENT_TABLET.whole});
        return kinds.stream().flatMapToInt(Arrays::stream).toArray();
    }

    private void registerSophya(QuestRegistration quest) {
        quest.start(MERCENARY_CAPTAIN_SOPHYA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30735-01.htm")
                .requires(player -> items.has(player, BLACK_LION_MARK), "30735-02.htm")
                .offer("30735-03.htm")
                .accept("30735-04.htm");
        quest.talk(MERCENARY_CAPTAIN_SOPHYA).atStep(WAR_MISSION).run(this::reportToSophya);
        quest.link(MERCENARY_CAPTAIN_SOPHYA, "30735-21.html", "30735-24a.html", "30735-25b.html")
                .atStep(WAR_MISSION)
                .open();
        quest.link(MERCENARY_CAPTAIN_SOPHYA, "30735-16.html")
                .atStep(WAR_MISSION)
                .run(this::fetchSupplies);
        quest.link(MERCENARY_CAPTAIN_SOPHYA, "30735-26.html")
                .atStep(WAR_MISSION)
                .run(this::leaveTheTroop);
    }

    private void registerTheMissions(QuestRegistration quest) {
        quest.link(
                        MERCENARY_CAPTAIN_SOPHYA,
                        "30735-05.html",
                        "30735-06.html",
                        "30735-07.html",
                        "30735-08.html",
                        "30735-09.html")
                .atStep(WAR_MISSION)
                .open();
        for (Mission mission : Mission.values()) {
            quest.link(MERCENARY_CAPTAIN_SOPHYA, mission.page)
                    .atStep(WAR_MISSION)
                    .run(click -> takeTheOrder(click, mission));
        }
        quest.link(MERCENARY_CAPTAIN_SOPHYA, "30735-20.html")
                .atStep(WAR_MISSION)
                .run(click -> {
                    items.takeAll(click.player(), ORDERS);
                    click.open("30735-20.html");
                });
    }

    private void registerReedfoot(QuestRegistration quest) {
        quest.talk(MERCENARY_REEDFOOT)
                .atStep(WAR_MISSION)
                .run(talk -> talk.open(hasAny(talk.player(), CARGO_BOXES) ? "30736-02.html" : "30736-01.html"));
        quest.link(MERCENARY_REEDFOOT, "30736-06.html", "30736-09.html")
                .atStep(WAR_MISSION)
                .open();
        quest.link(MERCENARY_REEDFOOT, "30736-03.html").atStep(WAR_MISSION).run(this::openABox);
        quest.link(MERCENARY_REEDFOOT, "30736-07.html").atStep(WAR_MISSION).run(this::buyNews);
    }

    private void registerMorgon(QuestRegistration quest) {
        quest.talk(GUILDSMAN_MORGON)
                .atStep(WAR_MISSION)
                .run(talk -> talk.open(hasAny(talk.player(), CARGO_BOXES) ? "30737-02.html" : "30737-01.html"));
        quest.link(GUILDSMAN_MORGON, "30737-06.html").atStep(WAR_MISSION).run(this::returnABox);
        quest.link(GUILDSMAN_MORGON, "30737-07.html").atStep(WAR_MISSION).open();
    }

    private void registerTheRelics(QuestRegistration quest) {
        quest.talk(BLACKSMITH_RUPIO)
                .atStep(WAR_MISSION)
                .run(talk -> talk.open(
                        hasAny(talk.player(), Relic.STATUE_OF_SHILEN.pieces)
                                        || hasAny(talk.player(), Relic.ANCIENT_TABLET.pieces)
                                ? "30471-02.html"
                                : "30471-01.html"));
        for (Relic relic : Relic.values()) {
            quest.link(BLACKSMITH_RUPIO, relic.pageOfMissingPieces)
                    .atStep(WAR_MISSION)
                    .run(click -> restore(click, relic));

            // The pages of both collectors are numbered alike.
            quest.talk(relic.collector).atStep(WAR_MISSION).run(talk -> showToTheCollector(talk, relic));
            quest.link(relic.collector, relic.collector + "-04.html")
                    .atStep(WAR_MISSION)
                    .run(click -> sellToTheCollector(click, relic));
            quest.link(relic.collector, relic.collector + "-05.html")
                    .atStep(WAR_MISSION)
                    .open();
        }
    }

    private boolean hasAny(Player player, int... itemIds) {
        return Arrays.stream(itemIds).anyMatch(itemId -> items.has(player, itemId));
    }

    private void hunt(QuestKill kill, Prey prey) {
        final Player player = kill.player();
        final Mission mission = prey.mission();
        if (!items.has(player, mission.order)) {
            return;
        }

        collectQuietly(kill, mission.trophy, prey.chanceOfATrophy());
        collectQuietly(kill, mission.cargoBox, prey.chanceOfABox());

        final int draw = ClockBridge.random().nextInt(100);
        if ((mission == Mission.DELU_LIZARDMEN) && (draw < PERCENT_OF_HEADHUNTERS)) {
            bringAnAvenger(DELU_LIZARDMAN_HEADHUNTER, kill);
            bringAnAvenger(DELU_LIZARDMAN_HEADHUNTER, kill);
        } else if ((mission == Mission.MARSH_STAKATO) && (draw < PERCENT_OF_A_MARQUESS)) {
            bringAnAvenger(MARSH_STAKATO_MARQUESS, kill);
        }
    }

    private void collectQuietly(QuestKill kill, int itemId, double chance) {
        items.collect(kill.player(), kill.npc(), itemId, 1, 1, NO_LIMIT, chance, false);
    }

    private void bringAnAvenger(int npcId, QuestKill kill) {
        final Npc avenger = spawns.spawnNear(npcId, kill.npc().getLocation());
        avengers.of(avenger).set(avenger, kill.player());
        timers.with(avenger).after(AVENGERS_STAY, () -> {
            // The kill is told a while after the death.
            if (!avenger.isDead()) {
                spawns.despawn(avenger);
            }
        });
    }

    private void defeatAnAvenger(QuestKill kill, Mission mission, int trophies) {
        final Player player = kill.player();
        if (avengers.of(kill.npc()).isCalledBy(player) && items.has(player, mission.order)) {
            items.collect(player, kill.npc(), mission.trophy, trophies, NO_LIMIT);
        }
    }

    private void takeTheOrder(QuestClick click, Mission mission) {
        if (hasAny(click.player(), ORDERS)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), mission.order, 1);
        click.open(mission.page);
    }

    private void reportToSophya(QuestTalk talk) {
        final Player player = talk.player();
        final boolean hasABox = hasAny(player, CARGO_BOXES);
        if (!hasAny(player, ORDERS)) {
            talk.open("30735-14.html");
        } else if (!hasAny(player, TROPHIES)) {
            talk.open(hasABox ? "30735-15a.html" : "30735-15.html");
        } else {
            payForTheTrophies(talk);
            talk.open(hasABox ? "30735-23.html" : "30735-22.html");
        }
    }

    private void payForTheTrophies(QuestTalk talk) {
        final Player player = talk.player();
        final long trophies = Arrays.stream(TROPHIES)
                .mapToLong(trophy -> items.count(player, trophy))
                .sum();
        items.takeAll(player, TROPHIES);

        final int claws = clawsFor(trophies);
        if (claws > 0) {
            items.give(player, LIONS_CLAW, claws);
        }
        items.rewardAdena(player, trophies * ADENA_FOR_A_TROPHY);
        talk.progress().set(NEWS_BOUGHT, 0);
    }

    private static int clawsFor(long trophies) {
        if (trophies < 20) {
            return 0;
        }
        if (trophies < 50) {
            return 1;
        }
        return trophies < 100 ? 2 : 3;
    }

    private void fetchSupplies(QuestClick click) {
        final Player player = click.player();
        final ItemHolder claws = Items.item(LIONS_CLAW, CLAWS_FOR_SUPPLIES);
        final long eyes = items.count(player, LIONS_EYE);
        final boolean areTheBest = eyes >= EYES_FOR_THE_BEST_SUPPLIES;
        final List<ItemHolder> price =
                areTheBest ? List.of(claws, Items.item(LIONS_EYE, EYES_FOR_THE_BEST_SUPPLIES)) : List.of(claws);
        if (!items.take(player, price)) {
            click.open("30735-16.html");
            return;
        }

        if (areTheBest) {
            handOut(click, BEST_SUPPLIES);
        } else {
            items.give(player, LIONS_EYE, 1);
            handOut(click, eyes < 4 ? FIRST_SUPPLIES : BETTER_SUPPLIES);
        }
    }

    private void handOut(QuestClick click, Supplies supplies) {
        final Player player = click.player();
        switch (ClockBridge.random().nextInt(4)) {
            case 0 -> items.give(player, HEALING_POTION, supplies.healingPotions());
            case 1 -> {
                if (player.isInCategory(CategoryType.MAGE_GROUP)) {
                    items.give(player, SPIRITSHOT_D_GRADE, supplies.spiritshots());
                } else {
                    items.give(player, SOULSHOT_D_GRADE, supplies.soulshots());
                }
            }
            case 2 -> items.give(player, SCROLL_OF_ESCAPE, supplies.scrolls());
            default -> items.give(player, ALACRITY_POTION, supplies.alacrityPotions());
        }
        click.open(supplies.page());
    }

    private void leaveTheTroop(QuestClick click) {
        if (!items.has(click.player(), BLACK_LION_MARK)) {
            click.openNothingHere();
            return;
        }

        items.rewardAdena(click.player(), DISCHARGE_PAY);
        click.progress().finishRepeatable();
        click.open("30735-26.html");
    }

    private OptionalInt firstBoxOf(Player player) {
        return Arrays.stream(CARGO_BOXES).filter(box -> items.has(player, box)).findFirst();
    }

    private void openABox(QuestClick click) {
        final Player player = click.player();
        final OptionalInt box = firstBoxOf(player);
        if (box.isEmpty()) {
            click.open("30736-05.html");
        } else if (!items.take(player, List.of(Items.item(box.getAsInt(), 1), Items.adena(PRICE_OF_AN_OPENED_BOX)))) {
            click.open("30736-03.html");
        } else {
            final Cargo cargo = drawCargo();
            items.give(player, cargo.item(), 1);
            click.open(cargo.page());
        }
    }

    private static Cargo drawCargo() {
        final RandomGenerator random = ClockBridge.random();
        final Map.Entry<Integer, List<Cargo>> goods = CARGO.higherEntry(random.nextInt(100));
        if (goods == null) {
            final Relic relic = random.nextInt(100) < 50 ? Relic.STATUE_OF_SHILEN : Relic.ANCIENT_TABLET;
            return new Cargo(relic.pieces[random.nextInt(relic.pieces.length)], relic.pageOfAPiece);
        }

        // Of 100 draws the first two have 33, the last one has 34.
        final int place = Math.min(random.nextInt(100) / 33, goods.getValue().size() - 1);
        return goods.getValue().get(place);
    }

    private void buyNews(QuestClick click) {
        final int bought = click.progress().get(NEWS_BOUGHT);
        if (bought >= MOST_NEWS) {
            click.open("30736-08.html");
        } else if (!items.take(click.player(), Inventory.ADENA_ID, (bought + 1L) * PRICE_OF_THE_FIRST_NEWS)) {
            click.open("30736-07.html");
        } else {
            click.progress().set(NEWS_BOUGHT, bought + 1);
            click.open("30736-08" + (char) ('a' + ClockBridge.random().nextInt(NEWS_OF_REEDFOOT)) + ".html");
        }
    }

    private void returnABox(QuestClick click) {
        final Player player = click.player();
        final OptionalInt box = firstBoxOf(player);
        if (box.isEmpty() || !items.take(player, box.getAsInt(), 1)) {
            click.open("30737-06.html");
            return;
        }

        if (!items.take(player, GUILD_COIN, COINS_FOR_THE_BEST_PAY)) {
            items.give(player, GUILD_COIN, 1);
        }
        final long coins = items.count(player, GUILD_COIN);
        if (coins < 40) {
            items.rewardAdena(player, 100);
            click.open("30737-03.html");
        } else if (coins < COINS_FOR_THE_BEST_PAY) {
            items.rewardAdena(player, 200);
            click.open("30737-04.html");
        } else {
            items.rewardAdena(player, 300);
            click.open("30737-05.html");
        }
    }

    private void restore(QuestClick click, Relic relic) {
        final List<ItemHolder> pieces = Arrays.stream(relic.pieces)
                .mapToObj(piece -> Items.item(piece, 1))
                .toList();
        if (!items.take(click.player(), pieces)) {
            click.open(relic.pageOfMissingPieces);
        } else if (ClockBridge.random().nextInt(100) < 50) {
            items.give(click.player(), relic.whole, 1);
            click.open(relic.pageOfSuccess);
        } else {
            click.open(relic.pageOfFailure);
        }
    }

    private void showToTheCollector(QuestTalk talk, Relic relic) {
        if (items.has(talk.player(), relic.whole)) {
            talk.open(relic.collector + "-03.html");
        } else {
            talk.open(relic.collector + (hasAny(talk.player(), relic.pieces) ? "-02.html" : "-01.html"));
        }
    }

    private void sellToTheCollector(QuestClick click, Relic relic) {
        if (!items.take(click.player(), relic.whole, 1)) {
            click.openNothingHere();
            return;
        }

        items.rewardAdena(click.player(), ADENA_FOR_A_RELIC);
        click.open(relic.collector + "-04.html");
    }
}
