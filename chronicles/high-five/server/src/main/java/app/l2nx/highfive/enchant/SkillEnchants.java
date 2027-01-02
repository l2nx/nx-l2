/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.enchant;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.EnchantSkillGroupsData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.enchant.view.SkillEnchantPriceShown;
import app.l2nx.highfive.enchant.view.SkillEnchantRoutesShown;
import app.l2nx.highfive.enchant.view.SkillEnchanted;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.holders.EnchantSkillGroup.EnchantSkillHolder;
import app.l2nx.highfive.mechanics.skill.holders.EnchantSkillLearn;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.PrivateStores;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Enchants the skills a player has learned: a step on, a step back, or another route. */
public final class SkillEnchants {
    private static final Logger ENCHANT_SKILLS_LOG = LoggerFactory.getLogger("enchant.skills");
    private static final int LEAST_LEVEL = 76;
    private static final int THIRD_CLASS = 3;
    /** A level is a hundred for its route and the step on it. */
    private static final int ROUTE = 100;

    private static final double SP_GIVEN_BACK = 0.8;
    private static final int MOST_STEPS_LOST = 4;

    private SkillEnchants() {}

    public static void show(Player player, int skillId, int level) {
        final EnchantSkillLearn routes = routesOf(skillId);
        if ((player.getLevel() < LEAST_LEVEL)
                || (routes == null)
                || (level <= 0)
                || (level != learned(player, skillId))) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        player.tell(shown(routes, level));
    }

    public static void showPrice(Player player, SkillEnchantKind kind, int skillId, int level) {
        final EnchantSkillLearn routes = routesOf(skillId);
        final int learned = learned(player, skillId);
        if ((routes == null) || (learned == 0) || (level <= 0)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        final boolean offered = switch (kind) {
            case NORMAL, SAFE -> routes.hasStep(level) && ((level % ROUTE != 1) || (learned == routes.getBaseLevel()));
            case ROUTE_CHANGE -> routes.hasStep(level) && (learned % ROUTE == level % ROUTE);
            // Back to the plain skill is no step of a route.
            case UNTRAIN -> (level <= ROUTE) || routes.getAllRoutes().contains(level / ROUTE);
        };
        player.tell(offered ? price(player, routes, kind, level) : ActionCancelled.INSTANCE);
    }

    /** Knows how it ends before it takes anything, so a refusal costs nothing. */
    public static void enchant(Player player, SkillEnchantKind kind, int skillId, int level) {
        final MessageKey refusal = refusalOf(player);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        final EnchantSkillLearn routes = routesOf(skillId);
        if (routes == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        final int before = learned(player, skillId);
        // Nothing is left of the route: the client names its hundred.
        final int wanted = (kind == SkillEnchantKind.UNTRAIN) && (level % ROUTE == 0) ? routes.getBaseLevel() : level;
        if (!isNext(routes, kind, before, wanted)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final SkillEnchantPriceShown price =
                price(player, routes, kind, kind == SkillEnchantKind.UNTRAIN ? before : wanted);
        final boolean gives = kind == SkillEnchantKind.UNTRAIN;
        if (!gives && (player.getSp() < price.sp())) {
            player.tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_SP_TO_ENCHANT_THAT_SKILL);
            return;
        }
        final int after = outcome(routes, kind, before, wanted, price.chance());
        if (!Items.chargeAll(ItemProcessType.FEE, player, itemsOf(price), player)) {
            player.tell(
                    kind == SkillEnchantKind.ROUTE_CHANGE
                            ? MessageKey.YOU_DO_NOT_HAVE_ALL_OF_THE_ITEMS_NEEDED_TO_ENCHANT_SKILL_ROUTE_CHANGE
                            : MessageKey.YOU_DO_NOT_HAVE_ALL_OF_THE_ITEMS_NEEDED_TO_ENCHANT_THAT_SKILL);
            return;
        }
        if (gives) {
            player.getStat().addSp(price.sp());
        } else {
            player.getStat().removeExpAndSp(0, price.sp(), false);
        }
        if (after != before) {
            LearnedSkills.learn(player, SkillData.getInstance().getSkill(skillId, after));
        }

        final boolean failed = after != wanted && kind != SkillEnchantKind.ROUTE_CHANGE;
        write(player, kind, skillId, before, after, price.chance());
        if (failed) {
            player.tell(ending(kind, skillId, wanted, after));
            player.tell(new SkillEnchanted(false));
        } else {
            player.tell(new SkillEnchanted(true));
            player.tell(ending(kind, skillId, wanted, after));
        }
        player.updateUserInfo();
        SkillList.showSoon(player);
        Replication.sendOwnState(player);
        player.getInventory().tellNow();
        player.tell(shown(routes, after));
        showNextPrice(player, routes, kind, after);
        Shortcuts.changeSkillLevel(player, skillId, after);
    }

    private static MessageKey refusalOf(Player player) {
        if (player.getPlayerClass().level() < THIRD_CLASS) {
            return MessageKey
                    .YOU_CANNOT_USE_THE_SKILL_ENHANCING_FUNCTION_IN_THIS_CLASS_YOU_CAN_USE_CORRESPONDING_FUNCTION_WHEN_COMPLETING_THE_THIRD_CLASS_CHANGE;
        }
        if (player.getLevel() < LEAST_LEVEL) {
            return MessageKey
                    .YOU_CANNOT_USE_THE_SKILL_ENHANCING_FUNCTION_ON_THIS_LEVEL_YOU_CAN_USE_THE_CORRESPONDING_FUNCTION_ON_LEVELS_HIGHER_THAN_76LV;
        }
        if (isBusy(player) || BuffSales.isOpen(player) || PrivateStores.isOpen(player) || Exchanges.isOpen(player)) {
            return MessageKey
                    .YOU_CANNOT_USE_THE_SKILL_ENHANCING_FUNCTION_IN_THIS_CLASS_YOU_CAN_USE_THE_SKILL_ENHANCING_FUNCTION_UNDER_OFF_BATTLE_STATUS_AND_CANNOT_USE_THE_FUNCTION_WHILE_TRANSFORMING_BATTLING_AND_ON_BOARD;
        }
        return null;
    }

    private static boolean isBusy(Player player) {
        return PlayerClasses.of(player).isChanging()
                || Shapes.isTransformed(player)
                || Shapes.isInStance(player)
                || AttackStanceTaskManager.getInstance().hasAttackStanceTask(player)
                || player.isCastingNow()
                || player.isCastingSimultaneouslyNow()
                || Vehicle.isAboard(player);
    }

    private static boolean isNext(EnchantSkillLearn routes, SkillEnchantKind kind, int before, int wanted) {
        return switch (kind) {
            case NORMAL, SAFE -> routes.hasStep(wanted) && (before == routes.getMinSkillLevel(wanted));
            case UNTRAIN ->
                routes.hasStep(before) && (wanted == (before % ROUTE == 1 ? routes.getBaseLevel() : before - 1));
            case ROUTE_CHANGE -> routes.hasStep(before) && routes.hasStep(wanted) && (before % ROUTE == wanted % ROUTE);
        };
    }

    /** @return the level the skill has then */
    private static int outcome(EnchantSkillLearn routes, SkillEnchantKind kind, int before, int wanted, int chance) {
        return switch (kind) {
            case NORMAL -> ClockBridge.random().nextInt(100) < chance ? wanted : routes.getBaseLevel();
            case SAFE -> ClockBridge.random().nextInt(100) < chance ? wanted : before;
            case UNTRAIN -> wanted;
            // Never all of the steps.
            case ROUTE_CHANGE -> wanted - ClockBridge.random().nextInt(Math.min(MOST_STEPS_LOST, wanted % ROUTE));
        };
    }

    private static MessageShown ending(SkillEnchantKind kind, int skillId, int wanted, int after) {
        return switch (kind) {
            case NORMAL ->
                after == wanted
                        ? of(MessageKey.SKILL_ENCHANT_WAS_SUCCESSFUL_S1_HAS_BEEN_ENCHANTED, skillId)
                        : MessageShown.of(MessageKey.SKILL_ENCHANT_FAILED_THE_SKILL_WILL_BE_INITIALIZED);
            case SAFE ->
                of(
                        after == wanted
                                ? MessageKey.SKILL_ENCHANT_WAS_SUCCESSFUL_S1_HAS_BEEN_ENCHANTED
                                : MessageKey
                                        .SKILL_ENCHANT_FAILED_CURRENT_LEVEL_OF_ENCHANT_SKILL_S1_WILL_REMAIN_UNCHANGED,
                        skillId);
            case UNTRAIN ->
                of(
                        after > ROUTE
                                ? MessageKey
                                        .UNTRAIN_OF_ENCHANT_SKILL_WAS_SUCCESSFUL_CURRENT_LEVEL_OF_ENCHANT_SKILL_S1_HAS_BEEN_DECREASED_BY_1
                                : MessageKey
                                        .UNTRAIN_OF_ENCHANT_SKILL_WAS_SUCCESSFUL_CURRENT_LEVEL_OF_ENCHANT_SKILL_S1_BECAME_0_AND_ENCHANT_SKILL_WILL_BE_INITIALIZED,
                        skillId);
            case ROUTE_CHANGE ->
                after == wanted
                        ? of(
                                MessageKey.ENCHANT_SKILL_ROUTE_CHANGE_WAS_SUCCESSFUL_LV_OF_ENCHANT_SKILL_S1_WILL_REMAIN,
                                skillId)
                        : MessageShown.builder(
                                        MessageKey
                                                .ENCHANT_SKILL_ROUTE_CHANGE_WAS_SUCCESSFUL_LV_OF_ENCHANT_SKILL_S1_HAS_BEEN_DECREASED_BY_S2)
                                .skill(skillId, 1)
                                .number(wanted - after)
                                .build();
        };
    }

    private static MessageShown of(MessageKey key, int skillId) {
        return MessageShown.builder(key).skill(skillId, 1).build();
    }

    private static void showNextPrice(Player player, EnchantSkillLearn routes, SkillEnchantKind kind, int level) {
        switch (kind) {
            case NORMAL, SAFE -> {
                if (!routes.isMaxEnchant(level)) {
                    player.tell(price(player, routes, kind, level + 1));
                }
            }
            case UNTRAIN -> player.tell(price(player, routes, kind, level - 1));
            case ROUTE_CHANGE -> player.tell(price(player, routes, kind, level));
        }
    }

    private static SkillEnchantRoutesShown shown(EnchantSkillLearn routes, int level) {
        final List<Integer> steps = new ArrayList<>();
        final boolean enchanted = level > ROUTE;
        if (enchanted) {
            steps.add(level);
        }
        final int step = enchanted ? level % ROUTE : 1;
        for (int route : routes.getAllRoutes()) {
            if (((route * ROUTE) + step) != level) {
                steps.add((route * ROUTE) + step);
            }
        }
        return SkillEnchantRoutesShown.builder()
                .skillId(routes.getId())
                .level(level)
                .last(enchanted && routes.isMaxEnchant(level))
                .steps(steps)
                .build();
    }

    /** A level that is no step costs what the first step does. */
    private static SkillEnchantPriceShown price(
            Player player, EnchantSkillLearn routes, SkillEnchantKind kind, int level) {
        final EnchantSkillHolder step = level > ROUTE
                ? routes.getEnchantSkillHolder(level)
                : routes.getFirstRouteGroup().getEnchantGroupDetails().getFirst();
        final SkillEnchantSettings settings = GameSettings.SKILL_ENCHANT.get();
        final int times = switch (kind) {
            case NORMAL -> settings.cost();
            case SAFE -> settings.safeCost();
            case UNTRAIN, ROUTE_CHANGE -> 1;
        };
        final boolean book = switch (kind) {
            case NORMAL -> GameSettings.SKILL_ENCHANT.get().needsBook() && ((level < ROUTE) || (level % ROUTE < 2));
            case SAFE -> true;
            case UNTRAIN, ROUTE_CHANGE -> GameSettings.SKILL_ENCHANT.get().needsBook();
        };
        return SkillEnchantPriceShown.builder()
                .kind(kind)
                .skillId(routes.getId())
                .level(level)
                .sp(
                        kind == SkillEnchantKind.UNTRAIN
                                ? (long) (step.getSpCost() * SP_GIVEN_BACK)
                                : (long) step.getSpCost() * times)
                .chance(step.getRate(player))
                .adena(step.getAdenaCost() * times)
                .bookTemplateId(
                        switch (kind) {
                            case NORMAL -> EnchantSkillGroupsData.NORMAL_ENCHANT_BOOK;
                            case SAFE -> EnchantSkillGroupsData.SAFE_ENCHANT_BOOK;
                            case UNTRAIN -> EnchantSkillGroupsData.UNTRAIN_ENCHANT_BOOK;
                            case ROUTE_CHANGE -> EnchantSkillGroupsData.CHANGE_ENCHANT_BOOK;
                        })
                .books(book ? 1 : 0)
                .build();
    }

    private static List<ItemHolder> itemsOf(SkillEnchantPriceShown price) {
        return List.of(
                new ItemHolder(Inventory.ADENA_ID, price.adena()),
                new ItemHolder(price.bookTemplateId(), price.books()));
    }

    /** What an item or a transformation gives cannot be enchanted. */
    private static int learned(Player player, int skillId) {
        return Skills.levelFrom(player, SkillSource.LEARNED, skillId);
    }

    private static EnchantSkillLearn routesOf(int skillId) {
        return EnchantSkillGroupsData.getInstance().getSkillEnchantmentBySkillId(skillId);
    }

    private static void write(Player player, SkillEnchantKind kind, int skillId, int before, int after, int chance) {
        if (GameSettings.AUDIT.get().skillEnchants()) {
            ENCHANT_SKILLS_LOG.info(
                    "{}, character {} [{}], account {}, IP {}, skill {} from {} to {}, chance {}",
                    kind,
                    player.getName(),
                    player.getObjectId(),
                    player.getAccountName(),
                    player.getIPAddress(),
                    skillId,
                    before,
                    after,
                    chance);
        }
    }
}
