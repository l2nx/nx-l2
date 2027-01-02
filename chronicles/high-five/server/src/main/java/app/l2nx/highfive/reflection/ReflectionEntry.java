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
package app.l2nx.highfive.reflection;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceReenterType;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class ReflectionEntry {

    private ReflectionEntry() {}

    @FunctionalInterface
    public interface Arrival {
        /** @param first whether the instance was made for this entry */
        void arrive(Player player, InstanceWorld world, boolean first);
    }

    /** @param mayCreate asked before a new instance is made; it tells the player what is missing */
    public static void enter(Player player, int templateId, Predicate<Player> mayCreate, Arrival arrival) {
        InstanceWorld existingWorld = InstanceManager.getInstance().getPlayerWorld(player);
        if (existingWorld != null && existingWorld.getTemplateId() != templateId) {
            if (existingWorld.getPlayersCount() > 0) {
                player.getPort().emit(MessageShown.of(MessageKey.IN_ANOTHER_INSTANCE_ZONE));
                return;
            }

            InstanceManager.getInstance().destroyInstance(existingWorld.getInstanceId());
            existingWorld = null;
        }

        if (existingWorld != null) {
            arrival.arrive(player, existingWorld, false);

            final Instance instance = InstanceManager.getInstance().getInstance(existingWorld.getInstanceId());
            if (instance.isRemoveBuffEnabled()) {
                removeBuffs(player, existingWorld);
            }

            if (!instance.getEnterLocs().isEmpty()) {
                player.teleToLocation(instance.getEnterLocs().getFirst(), existingWorld.getInstanceId(), 0);
            }
        } else if (mayCreate.test(player)) {
            final InstanceWorld newWorld = open(templateId);
            arrival.arrive(player, newWorld, true);

            final Instance instance = InstanceManager.getInstance().getInstance(newWorld.getInstanceId());
            if (instance.getReenterType() == InstanceReenterType.ON_ENTER) {
                Reentries.lockAll(newWorld);
            }

            if (instance.isRemoveBuffEnabled()) {
                removeBuffs(newWorld);
            }

            if (!instance.getEnterLocs().isEmpty()) {
                player.teleToLocation(instance.getEnterLocs().getFirst(), newWorld.getInstanceId(), 0);
            }
        }
    }

    static InstanceWorld open(int templateId) {
        final InstanceWorld world = new InstanceWorld();
        world.setInstance(InstanceManager.getInstance().createDynamicInstance(templateId));
        InstanceManager.getInstance().addWorld(world);
        return world;
    }

    /** @param place finds the state of the run once; what it returns is asked for each who enters */
    static EntryOutcome enterTogether(
            Player leader,
            List<Player> group,
            int templateId,
            Function<InstanceWorld, Supplier<Location>> place,
            Predicate<Player> mayBegin,
            EntryRule... rules) {
        if (hasRun(leader, templateId)) {
            enter(
                    leader,
                    templateId,
                    _ -> false,
                    (_, run, _) -> arriveAt(place.apply(run).get(), run, leader));
            return EntryOutcome.RETURNED;
        }
        if (!mayBegin.test(leader)) {
            return EntryOutcome.REFUSED;
        }

        final ViewEvent refusal = firstRefusal(leader, group, templateId, rules);
        if (refusal != null) {
            EntryRefusals.tell(leader, group, refusal);
            return EntryOutcome.REFUSED;
        }

        group.forEach(ReflectionEntry::forgetTheEmptyRun);
        enter(leader, templateId, _ -> true, (_, run, _) -> {
            group.forEach(run::addAllowed);
            final Supplier<Location> next = place.apply(run);
            arriveAt(next.get(), run, leader);
            Parting.sendAway(
                    group.stream().filter(member -> member != leader).toList(),
                    member -> mayStillEnter(member, run),
                    member -> arriveAt(next.get(), run, member));
        });
        return EntryOutcome.NEW;
    }

    /** The list of who may enter outlives the run. */
    private static boolean mayStillEnter(Player player, InstanceWorld run) {
        return (InstanceManager.getInstance().getWorld(run.getInstanceId()) != null) && run.isAllowed(player);
    }

    static boolean hasRun(Player player, int templateId) {
        final InstanceWorld own = InstanceManager.getInstance().getPlayerWorld(player);
        return (own != null) && (own.getTemplateId() == templateId);
    }

    private static void arriveAt(Location place, InstanceWorld run, Player player) {
        player.teleToLocation(place, run.getInstanceId(), 0);
    }

    /** @return {@code null} when everybody may enter */
    private static ViewEvent firstRefusal(Player leader, List<Player> group, int templateId, EntryRule... rules) {
        final EntryRule noOtherRun =
                (_, member) -> isInAnotherRun(member) ? MessageShown.of(MessageKey.IN_ANOTHER_INSTANCE_ZONE) : null;
        final List<EntryRule> all = new ArrayList<>();
        all.add(noOtherRun);
        all.add(EntryRule.noneLocked(templateId));
        all.addAll(List.of(rules));
        return group.stream()
                .flatMap(member -> (member.isGM() ? List.of(noOtherRun) : all)
                        .stream().map(rule -> rule.refusalOf(leader, member)))
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private static boolean isInAnotherRun(Player player) {
        final InstanceWorld run = InstanceManager.getInstance().getPlayerWorld(player);
        return (run != null) && (run.getPlayersCount() > 0);
    }

    private static void forgetTheEmptyRun(Player player) {
        final InstanceWorld run = InstanceManager.getInstance().getPlayerWorld(player);
        if (run != null) {
            InstanceManager.getInstance().destroyInstance(run.getInstanceId());
        }
    }

    public static void removeBuffs(InstanceWorld world) {
        for (Player player : world.getAllowed()) {
            MassWork.run(Kind.CROWD, player, () -> removeBuffs(player, world));
        }
    }

    private static void removeBuffs(Player player, InstanceWorld world) {
        final Instance instance = InstanceManager.getInstance().getInstance(world.getInstanceId());
        switch (instance.getRemoveBuffType()) {
            case ALL: {
                player.stopAllEffectsExceptThoseThatLastThroughDeath();

                final Summon summon = player.getSummon();
                if (summon != null) {
                    summon.stopAllEffectsExceptThoseThatLastThroughDeath();
                }
                break;
            }
            case WHITELIST: {
                removeAllButListed(player, instance);

                final Summon summon = player.getSummon();
                if (summon != null) {
                    removeAllButListed(summon, instance);
                }
                break;
            }
            case BLACKLIST: {
                for (BuffInfo buffInfo : player.getEffectList().getBuffs()) {
                    if (instance.isBuffException(buffInfo.getSkill().getId())) {
                        buffInfo.getEffected()
                                .getEffectList()
                                .stopSkillEffects(SkillFinishType.REMOVED, buffInfo.getSkill());
                    }
                }

                final Summon summon = player.getSummon();
                if (summon != null) {
                    for (BuffInfo buffInfo : summon.getEffectList().getBuffs()) {
                        if (instance.isBuffException(buffInfo.getSkill().getId())) {
                            buffInfo.getEffected()
                                    .getEffectList()
                                    .stopSkillEffects(SkillFinishType.REMOVED, buffInfo.getSkill());
                        }
                    }
                }
                break;
            }
        }
    }

    /** Dances, songs and what lasts through death stay too. */
    private static void removeAllButListed(Creature creature, Instance instance) {
        final EffectList effects = creature.getEffectList();
        effects.forEach(
                info -> {
                    final Skill skill = info.getSkill();
                    final boolean ends = !skill.isStayAfterDeath() && !instance.isBuffException(skill.getId());
                    if (ends) {
                        effects.remove(SkillFinishType.REMOVED, info);
                    }
                    return ends;
                },
                false);
    }
}
