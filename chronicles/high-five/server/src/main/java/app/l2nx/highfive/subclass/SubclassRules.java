/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.subclass;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.data.xml.CategoryData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.VillageMaster;
import app.l2nx.highfive.playerclass.PlayerClasses;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Which subclasses a player may have. The pages and the actions ask the same: what the client names may be anything. */
final class SubclassRules {
    private static final int LEAST_LEVEL = 75;

    private static final Set<PlayerClass> NEVER = EnumSet.of(PlayerClass.OVERLORD, PlayerClass.WARSMITH);

    /** Who has a class of a set can have none of the others in it. */
    private static final List<Set<PlayerClass>> ALIKE = List.of(
            EnumSet.of(
                    PlayerClass.DARK_AVENGER,
                    PlayerClass.PALADIN,
                    PlayerClass.TEMPLE_KNIGHT,
                    PlayerClass.SHILLIEN_KNIGHT),
            EnumSet.of(PlayerClass.TREASURE_HUNTER, PlayerClass.ABYSS_WALKER, PlayerClass.PLAINS_WALKER),
            EnumSet.of(PlayerClass.HAWKEYE, PlayerClass.SILVER_RANGER, PlayerClass.PHANTOM_RANGER),
            EnumSet.of(PlayerClass.WARLOCK, PlayerClass.ELEMENTAL_SUMMONER, PlayerClass.PHANTOM_SUMMONER),
            EnumSet.of(PlayerClass.SORCERER, PlayerClass.SPELLSINGER, PlayerClass.SPELLHOWLER));

    private SubclassRules() {}

    /** The classes this trainer can give the player, now or in the place of one they have. */
    static Set<PlayerClass> available(Player player, VillageMaster trainer) {
        return possible(player).stream()
                .filter(trainer::isMasterOf)
                .filter(playerClass -> !has(player, playerClass))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(PlayerClass.class)));
    }

    static boolean isAvailable(Player player, VillageMaster trainer, int classId) {
        final PlayerClass playerClass = PlayerClass.getPlayerClass(classId);
        return (playerClass != null) && available(player, trainer).contains(playerClass);
    }

    private static boolean has(Player player, PlayerClass playerClass) {
        return player.getPlayerClass().equalsOrChildOf(playerClass)
                || PlayerClasses.of(player).getAll().stream()
                        .anyMatch(subclass -> subclass.getPlayerClass().equalsOrChildOf(playerClass));
    }

    /** By the base class, the race and the sex. Nothing before the second transfer of the base class. */
    private static Set<PlayerClass> possible(Player player) {
        final PlayerClass active =
                PlayerClass.getPlayerClass(PlayerClasses.of(player).getBase());
        final PlayerClass base = active.level() > 2 ? active.getParent() : active;
        final CategoryData categories = CategoryData.getInstance();
        if (!categories.isInCategory(CategoryType.THIRD_CLASS_GROUP, base.getId())) {
            return Set.of();
        }
        final Set<PlayerClass> possible = categories.getCategoryByType(CategoryType.THIRD_CLASS_GROUP).stream()
                .map(PlayerClass::getPlayerClass)
                .filter(playerClass -> !NEVER.contains(playerClass) && (playerClass != base))
                .filter(playerClass -> suits(player, playerClass))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(PlayerClass.class)));
        ALIKE.stream().filter(alike -> alike.contains(base)).forEach(possible::removeAll);
        return possible;
    }

    private static boolean suits(Player player, PlayerClass playerClass) {
        if (player.getRace() == Race.KAMAEL) {
            return (playerClass.getRace() == Race.KAMAEL) && suitsAKamael(player, playerClass);
        }
        return switch (playerClass.getRace()) {
            case KAMAEL -> false;
            case ELF -> player.getRace() != Race.DARK_ELF;
            case DARK_ELF -> player.getRace() != Race.ELF;
            default -> true;
        };
    }

    private static boolean suitsAKamael(Player player, PlayerClass playerClass) {
        return switch (playerClass) {
            case MALE_SOULBREAKER -> !player.getAppearance().isFemale();
            case FEMALE_SOULBREAKER -> player.getAppearance().isFemale();
            case INSPECTOR ->
                PlayerClasses.of(player).has(2)
                        && (PlayerClasses.of(player).get(2).getLevel() >= LEAST_LEVEL);
            default -> true;
        };
    }

    static boolean hasRoom(Player player) {
        return PlayerClasses.of(player).getAll().size() < PlayerConfig.MAX_SUBCLASS;
    }

    /** The quests stand for the first subclass and for each further one. */
    static boolean mayAdd(Player player, VillageMaster trainer) {
        return hasRoom(player)
                && (player.getLevel() >= LEAST_LEVEL)
                && PlayerClasses.of(player).getAll().stream().allMatch(subclass -> subclass.getLevel() >= LEAST_LEVEL)
                && (GameSettings.SUBCLASS.get().withoutQuests() || trainer.checkQuests(player));
    }
}
