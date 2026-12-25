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
package app.l2nx.highfive.scripts.ai.others.NpcBuffers;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.instance.TamedBeast;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.skill.targets.AffectObject;
import app.l2nx.highfive.mechanics.skill.targets.AffectScope;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.ai.others.NpcBuffers.NpcBuffersData.NpcBuff;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Hostility;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * What a player has put up, such as a totem, a signet or a birthday cake, works again and again on those around it.
 *
 * @author UnAfraid
 */
@RequiredArgsConstructor
public final class NpcBuffers implements Script {
    private final Timers timers;
    private final Neighbours neighbours;
    private final Parties parties;
    private final Casting casting;
    private final Spawns spawns;

    private final NpcBuffersData data = new NpcBuffersData();

    @Override
    public void register(ScriptRegistration on) {
        // TODO: Cleanup once npc rework is finished and default html is configurable.
        on.npc(data.npcIds()).firstTalk(_ -> {}).spawn(this::begin);
    }

    private void begin(Npc npc) {
        final NpcBuff buff = data.buffOf(npc.getId());
        final TimerScope scope = timers.with(npc);
        // The first time by a timer too: a totem or a cake learns who has summoned it only after it has appeared.
        scope.after(Duration.ZERO, () -> vanishWithItsOwner(npc));
        scope.every(Duration.ZERO, buff.period(), () -> work(npc, buff, scope));
    }

    private void vanishWithItsOwner(Npc npc) {
        if (npc.getSummoner() instanceof Player owner) {
            final Runnable vanish = () -> spawns.despawn(npc);
            Lives.whenOver(owner, vanish);
            Lives.whenOver(npc, () -> Lives.forget(owner, vanish));
        }
    }

    private void work(Npc npc, NpcBuff buff, TimerScope scope) {
        if (npc.isDead() || !(npc.getSummoner() instanceof Player owner)) {
            scope.cancelAll();
            return;
        }

        final List<Creature> reached = reachedBy(npc, buff, owner);
        if (buff.object() != AffectObject.FRIEND) {
            answerFor(owner, reached);
        }
        casting.strikeEach(reached, buff.skill());
    }

    private List<Creature> reachedBy(Npc npc, NpcBuff buff, Player owner) {
        final int range = buff.skill().getSkill().getAffectRange();
        final List<Creature> reached = new ArrayList<>();
        if (buff.scope() == AffectScope.PARTY) {
            for (Player member : parties.partyOf(owner)) {
                if (LocationUtil.checkIfInRange(range, npc, member, true)
                        && !member.isDead()
                        && neighbours.canSee(npc, member)) {
                    reached.add(member);
                }
            }
        } else {
            neighbours.forEach(npc, range, Creature.class, target -> {
                if (!target.isDead() && isMeant(buff.object(), owner, target) && neighbours.canSee(npc, target)) {
                    reached.add(target);
                }
            });
        }
        return reached;
    }

    /** For harm to anybody but the own side: monsters turn to the owner. A dead one does nothing that others could answer. */
    private static void answerFor(Player owner, List<Creature> reached) {
        if (owner.isDead()) {
            return;
        }
        for (Creature target : reached) {
            if (target.isPlayable() && !isFriend(owner, target)) {
                PvpFlag.raiseAgainst(owner, target);
            } else if (target.isMonster()) {
                CreatureAI.tellOfAnAttack(target, owner);
            }
        }
    }

    private static boolean isMeant(AffectObject object, Player owner, Creature target) {
        return switch (object) {
            case FRIEND -> isFriend(owner, target);
            case NOT_FRIEND -> isEnemy(owner, target) && !target.isInsideZone(ZoneId.PEACE);
            // Of the Anti-Summoning Field, which does nothing to a character.
            case ALL -> (target instanceof Servitor) && !target.isInsideZone(ZoneId.PEACE);
            default -> throw new IllegalArgumentException("Nobody knows whom " + object + " means");
        };
    }

    private static boolean isFriend(Player owner, Creature target) {
        final Player other = playerBehind(target);
        return (other != null)
                && ((owner == other)
                        || owner.isInPartyWith(other)
                        || owner.isInCommandChannelWith(other)
                        || owner.isInClanWith(other)
                        || owner.isInAllyWith(other)
                        || Hostility.areOnOneSiegeSide(owner, other));
    }

    private static boolean isEnemy(Player owner, Creature target) {
        if (isFriend(owner, target)) {
            return false;
        }
        if (target instanceof TamedBeast beast) {
            return isEnemy(owner, beast.getOwner());
        }
        if (target.isMonster()) {
            return true;
        }
        final Player other = playerBehind(target);
        return (other != null)
                && ((PvpFlag.of(other) != 0)
                        || (Karma.of(other) != 0)
                        || owner.isAtWarWith(other)
                        || other.isInsideZone(ZoneId.PVP));
    }

    /** @return {@code null} for whoever is neither a player nor a summon */
    private static Player playerBehind(Creature target) {
        return switch (target) {
            case Player player -> player;
            case Summon summon -> summon.getOwner();
            default -> null;
        };
    }
}
