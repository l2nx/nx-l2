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
package app.l2nx.highfive.scripts.quests.Q00128_PailakaSongOfIceAndFire;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.Builder;

/**
 * Pailaka - Song of Ice and Fire (128)
 * @author Gnacik, St3eT
 */
public final class Q00128_PailakaSongOfIceAndFire implements Script {
    // NPCs
    private static final int ADLER_AT_THE_ENTRANCE = 32497;
    private static final int ADLER_IN_THE_TEMPLE = 32510;
    private static final int SINAI = 32500;
    private static final int INSPECTOR = 32507;

    // Monsters
    private static final int HILLAS = 18610;
    private static final int PAPION = 18609;
    private static final int KINSUS = 18608;
    private static final int GARGOS = 18607;
    private static final int ADIANTUM = 18620;

    // Items
    private static final int SWORD = 13034;
    private static final int ENHANCED_SWORD = 13035;
    private static final int COMPLETE_SWORD = 13036;
    private static final int BOOK_TO_HILLAS = 13130;
    private static final int BOOK_TO_THE_INSPECTOR = 13131;
    private static final int BOOK_TO_PAPION = 13132;
    private static final int BOOK_TO_KINSUS = 13133;
    private static final int BOOK_BACK_TO_THE_INSPECTOR = 13134;
    private static final int BOOK_TO_GARGOS = 13135;
    private static final int BOOK_TO_ADIANTUM = 13136;
    private static final int ESSENCE_OF_WATER = 13038;
    private static final int ESSENCE_OF_FIRE = 13039;
    private static final int INSTANT_SHIELD = 13032;
    private static final int HEALING_POTION = 13033;
    private static final int FIRE_ENHANCER = 13040;
    private static final int WATER_ENHANCER = 13041;
    private static final int PAILAKA_RING = 13294;
    private static final int PAILAKA_EARRING = 13293;
    private static final int SCROLL_OF_ESCAPE = 736;

    private static final SkillHolder VITALITY = new SkillHolder(5774, 1);

    private static final Location LAIR_OF_ADIANTUM = new Location(-53297, 185027, -4617, 33486);

    // Steps
    private static final int FIND_A_GUIDE = 1;
    private static final int DEFEAT_HILLAS = 2;
    private static final int ENHANCE_THE_SWORD = 3;
    private static final int DEFEAT_PAPION = 4;
    private static final int DEFEAT_KINSUS = 5;
    private static final int COMPLETE_THE_SWORD = 6;
    private static final int DEFEAT_GARGOS = 7;
    private static final int DEFEAT_ADIANTUM = 8;
    private static final int MEET_ADLER = 9;

    // Misc
    private static final int QUEST_ID = 128;
    private static final int TEMPLATE_ID = 43;
    private static final int MIN_LEVEL = 36;
    private static final int MAX_LEVEL = 42;
    private static final Duration FAREWELL = Duration.ofMinutes(5);

    /** The sprites of the temple in the order in which each death calls the next one. */
    private static final List<Sprite> SPRITES = List.of(
            Sprite.builder()
                    .npcId(HILLAS)
                    .step(DEFEAT_HILLAS)
                    .nextStep(ENHANCE_THE_SWORD)
                    .book(BOOK_TO_HILLAS)
                    .trophies(List.of(BOOK_TO_THE_INSPECTOR, ESSENCE_OF_WATER))
                    .nextNpcId(PAPION)
                    .nextPlace(new Location(-53903, 181484, -4555, 30456))
                    .build(),
            Sprite.builder()
                    .npcId(PAPION)
                    .step(DEFEAT_PAPION)
                    .nextStep(DEFEAT_KINSUS)
                    .book(BOOK_TO_PAPION)
                    .trophies(List.of(BOOK_TO_KINSUS))
                    .nextNpcId(KINSUS)
                    .nextPlace(new Location(-61415, 181418, -4818, 63852))
                    .build(),
            Sprite.builder()
                    .npcId(KINSUS)
                    .step(DEFEAT_KINSUS)
                    .nextStep(COMPLETE_THE_SWORD)
                    .book(BOOK_TO_KINSUS)
                    .trophies(List.of(BOOK_BACK_TO_THE_INSPECTOR, ESSENCE_OF_FIRE))
                    .nextNpcId(GARGOS)
                    .nextPlace(new Location(-61354, 183624, -4821, 63613))
                    .build(),
            Sprite.builder()
                    .npcId(GARGOS)
                    .step(DEFEAT_GARGOS)
                    .nextStep(DEFEAT_ADIANTUM)
                    .book(BOOK_TO_GARGOS)
                    .trophies(List.of(BOOK_TO_ADIANTUM))
                    .nextNpcId(ADIANTUM)
                    .nextPlace(new Location(-53297, 185027, -4617, 1512))
                    .build());

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Casting casting;

    private final ReflectionScope<Object> temple;

    /**
     * @param book that has led to it
     * @param trophies the next book, and the essence the sword needs
     */
    @Builder(toBuilder = true)
    private record Sprite(
            int npcId, int step, int nextStep, int book, List<Integer> trophies, int nextNpcId, Location nextPlace) {}

    Q00128_PailakaSongOfIceAndFire(
            Reflections reflections, Quests quests, Items items, Spawns spawns, Casting casting) {
        // Nothing is remembered of a visit.
        temple = reflections.of(TEMPLATE_ID, Object.class, Object::new);
        this.quests = quests;
        this.items = items;
        this.spawns = spawns;
        this.casting = casting;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, QUEST_ID)
                .items(
                        SWORD,
                        ENHANCED_SWORD,
                        COMPLETE_SWORD,
                        BOOK_TO_HILLAS,
                        BOOK_TO_THE_INSPECTOR,
                        BOOK_TO_PAPION,
                        BOOK_TO_KINSUS,
                        BOOK_BACK_TO_THE_INSPECTOR,
                        BOOK_TO_GARGOS,
                        BOOK_TO_ADIANTUM,
                        ESSENCE_OF_WATER,
                        ESSENCE_OF_FIRE,
                        INSTANT_SHIELD,
                        HEALING_POTION,
                        FIRE_ENHANCER,
                        WATER_ENHANCER);

        // The page of the yes, and 32497-00.htm later, lead into the temple by a link of the instance script.
        quest.start(ADLER_AT_THE_ENTRANCE)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32497-05.htm")
                .requires(player -> player.getLevel() <= MAX_LEVEL, "32497-06.htm")
                .offer("32497-01.htm")
                .pages("32497-02.htm", "32497-04.htm")
                .accept("32497-03.htm");
        quest.talk(ADLER_AT_THE_ENTRANCE).atStep(FIND_A_GUIDE).open("32497-03.htm");
        quest.talk(ADLER_AT_THE_ENTRANCE)
                .atStep(
                        DEFEAT_HILLAS,
                        ENHANCE_THE_SWORD,
                        DEFEAT_PAPION,
                        DEFEAT_KINSUS,
                        COMPLETE_THE_SWORD,
                        DEFEAT_GARGOS,
                        DEFEAT_ADIANTUM,
                        MEET_ADLER)
                .open("32497-00.htm");
        quest.talkAfterwards(ADLER_AT_THE_ENTRANCE).open("32497-07.htm");

        registerSinai(quest);
        registerInspector(quest);
        registerSprites(quest);

        quest.talk(ADLER_IN_THE_TEMPLE).atStep(MEET_ADLER).open("32510-01.htm");
        quest.link(ADLER_IN_THE_TEMPLE, "32510-02.htm").atStep(MEET_ADLER).run(this::sayFarewell);
        quest.talkAfterwards(ADLER_IN_THE_TEMPLE).open("32510-00.htm");
    }

    private void registerSinai(QuestRegistration quest) {
        quest.talk(SINAI).atStep(FIND_A_GUIDE).open("32500-01.htm");
        quest.link(SINAI, "32500-02.htm", "32500-03.htm", "32500-04.htm", "32500-05.htm")
                .atStep(FIND_A_GUIDE)
                .open();
        quest.link(SINAI, "32500-06.htm").atStep(FIND_A_GUIDE).run(click -> {
            click.progress().advanceTo(DEFEAT_HILLAS);
            items.give(click.player(), SWORD, 1);
            items.give(click.player(), BOOK_TO_HILLAS, 1);
            click.open("32500-06.htm");
        });
        quest.talk(SINAI).atStep(DEFEAT_HILLAS).run(talk -> {
            replaceLost(talk.player(), SWORD);
            talk.open("32500-00.htm");
        });
        quest.talk(SINAI)
                .atStep(
                        ENHANCE_THE_SWORD,
                        DEFEAT_PAPION,
                        DEFEAT_KINSUS,
                        COMPLETE_THE_SWORD,
                        DEFEAT_GARGOS,
                        DEFEAT_ADIANTUM,
                        MEET_ADLER)
                .open("32500-00.htm");
    }

    private void registerInspector(QuestRegistration quest) {
        quest.talk(INSPECTOR).atStep(FIND_A_GUIDE).open("32507-01.htm");
        quest.talk(INSPECTOR).atStep(DEFEAT_HILLAS).open("32507-02.htm");
        quest.talk(INSPECTOR).atStep(ENHANCE_THE_SWORD).open("32507-03.htm");
        quest.link(INSPECTOR, "32507-04.htm").atStep(ENHANCE_THE_SWORD).run(this::enhanceTheSword);
        quest.talk(INSPECTOR).atStep(DEFEAT_PAPION, DEFEAT_KINSUS).run(talk -> {
            replaceLost(talk.player(), ENHANCED_SWORD);
            talk.open("32507-05.htm");
        });
        quest.talk(INSPECTOR).atStep(COMPLETE_THE_SWORD).open("32507-06.htm");
        quest.link(INSPECTOR, "32507-07.htm").atStep(COMPLETE_THE_SWORD).open();
        quest.link(INSPECTOR, "32507-08.htm").atStep(COMPLETE_THE_SWORD).run(this::completeTheSword);
        quest.talk(INSPECTOR).atStep(DEFEAT_GARGOS, DEFEAT_ADIANTUM, MEET_ADLER).run(talk -> {
            replaceLost(talk.player(), COMPLETE_SWORD);
            talk.open("32507-09.htm");
        });
    }

    private void registerSprites(QuestRegistration quest) {
        for (Sprite sprite : SPRITES) {
            quest.kill(sprite.npcId()).atAnyStep().byKiller().run(kill -> spriteDied(kill, sprite));
        }
        // Who left the temple without a word to Adler comes back into a new one, where he has to be called again.
        quest.kill(ADIANTUM).atStep(DEFEAT_ADIANTUM, MEET_ADLER).byKiller().run(this::adiantumDied);
    }

    private void enhanceTheSword(QuestClick click) {
        final Player player = click.player();
        click.progress().advanceTo(DEFEAT_PAPION);
        items.takeAll(player, SWORD, ESSENCE_OF_WATER, BOOK_TO_THE_INSPECTOR);
        items.give(player, BOOK_TO_PAPION, 1);
        items.give(player, ENHANCED_SWORD, 1);
        click.open("32507-04.htm");
    }

    private void completeTheSword(QuestClick click) {
        final Player player = click.player();
        click.progress().advanceTo(DEFEAT_GARGOS);
        items.takeAll(player, ENHANCED_SWORD, BOOK_BACK_TO_THE_INSPECTOR, ESSENCE_OF_FIRE);
        items.give(player, COMPLETE_SWORD, 1);
        items.give(player, BOOK_TO_GARGOS, 1);
        click.open("32507-08.htm");
    }

    /** The sword can be destroyed, and only inside the temple is there another one. */
    private void replaceLost(Player player, int sword) {
        if (!items.owns(player, sword)) {
            items.give(player, sword, 1);
        }
    }

    /** The next sprite comes at every step: a new temple begins with the first one again. */
    private void spriteDied(QuestKill kill, Sprite sprite) {
        final Player player = kill.player();
        if (kill.progress().isAtStep(sprite.step())) {
            kill.progress().advanceQuietlyTo(sprite.nextStep());
            quests.playFound(player);
            items.takeAll(player, sprite.book());
            sprite.trophies().forEach(trophy -> items.give(player, trophy, 1));
        }
        spawns.spawn(sprite.nextNpcId(), sprite.nextPlace(), kill.npc().getInstanceId());
    }

    private void adiantumDied(QuestKill kill) {
        if (kill.progress().isAtStep(DEFEAT_ADIANTUM)) {
            kill.progress().advanceTo(MEET_ADLER);
            items.takeAll(kill.player(), BOOK_TO_ADIANTUM);
        }
        spawns.spawn(ADLER_IN_THE_TEMPLE, LAIR_OF_ADIANTUM, kill.npc().getInstanceId());
    }

    private void sayFarewell(QuestClick click) {
        final Player player = click.player();
        final Npc adler = click.npc();
        if (!temple.isInside(adler)) {
            click.openNothingHere();
            return;
        }

        click.progress().finish();
        temple.endIn(adler, FAREWELL);
        casting.cast(adler, player, VITALITY);
        quests.rewardExperience(player, 810_000, 50_000);
        items.give(player, PAILAKA_RING, 1);
        items.give(player, PAILAKA_EARRING, 1);
        items.give(player, SCROLL_OF_ESCAPE, 1);
        click.open("32510-02.htm");
    }
}
