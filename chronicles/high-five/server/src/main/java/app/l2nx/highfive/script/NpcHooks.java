/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.TrapAction;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureAttacked;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSee;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcFirstTalk;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcManorBypass;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcMoveFinished;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcMoveNodeArrived;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcMoveRouteFinished;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillFinished;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillSee;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSpawn;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcTeleport;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAggroRangeEnter;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAttack;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableFactionCall;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableHate;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableKill;
import app.l2nx.highfive.mechanics.events.holders.actor.trap.OnTrapAction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class NpcHooks {
    private final ScriptRegistration on;
    private final Predicate<Npc> scope;
    private final int[] npcIds;

    /** The player clicks the NPC: the script answers instead of the NPC's own page. */
    public NpcHooks firstTalk(Consumer<Talk> handler) {
        for (int npcId : npcIds) {
            on.listen(npcId, EventType.ON_NPC_FIRST_TALK, "first talk", (OnNpcFirstTalk talk) -> {
                try {
                    if (scope.test(talk.npc())) {
                        handler.accept(on.talkOf(talk.player(), talk.npc()));
                    }
                } finally {
                    // The click is answered: until then the client waits, whatever page it shows, or none.
                    talk.player().tell(ActionCancelled.INSTANCE);
                }
            });
        }
        return this;
    }

    public NpcHooks firstTalk(String page) {
        on.requirePage(page);
        return firstTalk(talk -> talk.open(page));
    }

    /** The player asks the NPC about this script. */
    public NpcHooks talk(Consumer<Talk> handler) {
        for (int npcId : npcIds) {
            on.addTalk(npcId, scope, handler);
        }
        return this;
    }

    /** @param event the fixed text of the link after the name of the script; it works on a page of these NPCs only */
    public NpcHooks link(String event, Consumer<Click> handler) {
        for (int npcId : npcIds) {
            on.addLink(npcId, event, scope, handler);
        }
        return this;
    }

    /** Links that only open the page they are named after. */
    public NpcHooks pages(String... pages) {
        for (String page : pages) {
            on.requirePage(page);
            link(page, click -> click.open(page));
        }
        return this;
    }

    /** As {@link #pages(String...)}, for every page in the folder of the script: for one whose many pages link to one another. */
    public NpcHooks allPages() {
        return pages(on.allPages().toArray(String[]::new));
    }

    public NpcHooks manorMenu(Consumer<ManorRequest> handler) {
        return listen(
                "manor menu",
                EventType.ON_NPC_MANOR_BYPASS,
                OnNpcManorBypass::target,
                (OnNpcManorBypass chosen) -> handler.accept(ManorRequest.builder()
                        .player(chosen.player())
                        .npc(chosen.target())
                        .number(chosen.request())
                        .target(chosen.manorId())
                        .nextPeriod(chosen.nextPeriod())
                        .build()));
    }

    /** Each time the NPC appears, also again after its death. */
    public NpcHooks spawn(Consumer<Npc> handler) {
        return listen(
                "spawn", EventType.ON_NPC_SPAWN, OnNpcSpawn::npc, (OnNpcSpawn spawn) -> handler.accept(spawn.npc()));
    }

    /** Of the blow that kills it is told after {@link #died}: the NPC is dead by then. */
    public NpcHooks attack(Consumer<Attack> handler) {
        return listen(
                "attack",
                EventType.ON_ATTACKABLE_ATTACK,
                OnAttackableAttack::target,
                (OnAttackableAttack attack) -> handler.accept(Attack.builder()
                        .player(attack.attacker())
                        .npc(attack.target())
                        .damage(attack.damage())
                        .skill(attack.skill())
                        .bySummon(attack.summon())
                        .build()));
    }

    /** No swing of a weapon reaches the NPC: the script is told of it instead, monster or not. */
    public NpcHooks refuseSwings(Consumer<Npc> handler) {
        for (int npcId : npcIds) {
            on.refuse(
                    npcId,
                    EventType.ON_CREATURE_ATTACKED,
                    "swing",
                    (OnCreatureAttacked swing) -> scope.test((Npc) swing.target()),
                    swing -> handler.accept((Npc) swing.target()));
        }
        return this;
    }

    /** Runs once per dead NPC, after the rewards. */
    public NpcHooks kill(Consumer<Kill> handler) {
        return listen(
                "kill",
                EventType.ON_ATTACKABLE_KILL,
                OnAttackableKill::target,
                (OnAttackableKill kill) -> handler.accept(Kill.builder()
                        .player(kill.attacker())
                        .npc(kill.target())
                        .bySummon(kill.summon())
                        .build()));
    }

    /** With the death itself, whoever killed the NPC: also another NPC or nobody, of which {@link #kill} does not hear. */
    public NpcHooks died(Consumer<Npc> handler) {
        return listen(
                "death",
                EventType.ON_CREATURE_DEATH,
                death -> (Npc) death.target(),
                (OnCreatureDeath death) -> handler.accept((Npc) death.target()));
    }

    /** Only of a cast on a player or a summon, so never of one on the NPC itself. */
    public NpcHooks castFinished(Consumer<Cast> handler) {
        return listen(
                "cast",
                EventType.ON_NPC_SKILL_FINISHED,
                OnNpcSkillFinished::caster,
                (OnNpcSkillFinished cast) -> handler.accept(Cast.builder()
                        .npc(cast.caster())
                        .skill(cast.skill())
                        .target(cast.target())
                        .build()));
    }

    /** Another NPC of its clan is attacked nearby; told with each blow while the NPC can hear it. */
    public NpcHooks calledForHelp(Consumer<CallForHelp> handler) {
        return listen(
                "call for help",
                EventType.ON_ATTACKABLE_FACTION_CALL,
                OnAttackableFactionCall::npc,
                (OnAttackableFactionCall call) -> handler.accept(CallForHelp.builder()
                        .npc(call.npc())
                        .caller(call.caller())
                        .player(call.attacker())
                        .bySummon(call.summon())
                        .build()));
    }

    /**
     * Asked before the NPC attacks a player, or their summon, only for coming near: one that is not aggressive never does. Whoever strikes it
     * is answered all the same.
     */
    public NpcHooks attacksOnSight(Predicate<Player> whom) {
        for (int npcId : npcIds) {
            on.ask(
                    npcId,
                    EventType.ON_NPC_HATE,
                    "attack on sight",
                    (OnAttackableHate sight) -> !scope.test(sight.npc()) || whom.test(sight.player()));
        }
        return this;
    }

    public NpcHooks aggroRange(Consumer<Approach> handler) {
        return listen(
                "aggression range",
                EventType.ON_ATTACKABLE_AGGRO_RANGE_ENTER,
                OnAttackableAggroRangeEnter::npc,
                (OnAttackableAggroRangeEnter approach) -> handler.accept(Approach.builder()
                        .player(approach.player())
                        .npc(approach.npc())
                        .bySummon(approach.summon())
                        .build()));
    }

    public NpcHooks moveFinished(Consumer<Npc> handler) {
        return listen(
                "end of the way",
                EventType.ON_NPC_MOVE_FINISHED,
                OnNpcMoveFinished::npc,
                (OnNpcMoveFinished move) -> handler.accept(move.npc()));
    }

    /** Each time a creature comes into the view of the NPC. */
    public NpcHooks sees(Consumer<Sight> handler) {
        for (int npcId : npcIds) {
            // Only these look around.
            Npc.addCreatureSeeId(npcId);
        }
        return listen(
                "sight",
                EventType.ON_CREATURE_SEE,
                sight -> (Npc) sight.creature(),
                (OnCreatureSee sight) -> handler.accept(Sight.builder()
                        .npc((Npc) sight.creature())
                        .seen(sight.seen())
                        .build()));
    }

    public NpcHooks skillSeen(Consumer<SkillSeen> handler) {
        return listen(
                "skill",
                EventType.ON_NPC_SKILL_SEE,
                OnNpcSkillSee::getTarget,
                (OnNpcSkillSee cast) -> handler.accept(SkillSeen.builder()
                        .npc(cast.getTarget())
                        .caster(cast.getCaster())
                        .skill(cast.getSkill())
                        .targets(cast.getTargets())
                        .bySummon(cast.isSummon())
                        .build()));
    }

    public NpcHooks nodeReached(Consumer<Npc> handler) {
        return listen(
                "place of the route",
                EventType.ON_NPC_MOVE_NODE_ARRIVED,
                OnNpcMoveNodeArrived::npc,
                (OnNpcMoveNodeArrived node) -> handler.accept(node.npc()));
    }

    public NpcHooks teleported(Consumer<Npc> handler) {
        return listen(
                "teleport",
                EventType.ON_NPC_TELEPORT,
                OnNpcTeleport::npc,
                (OnNpcTeleport teleport) -> handler.accept(teleport.npc()));
    }

    public NpcHooks routeFinished(Consumer<Npc> handler) {
        return listen(
                "end of the route",
                EventType.ON_NPC_MOVE_ROUTE_FINISHED,
                OnNpcMoveRouteFinished::npc,
                (OnNpcMoveRouteFinished route) -> handler.accept(route.npc()));
    }

    /** The disarmed trap has left the world by then, but still names its reflection. */
    public NpcHooks disarmed(Consumer<Npc> handler) {
        return listen("disarmed trap", EventType.ON_TRAP_ACTION, OnTrapAction::trap, (OnTrapAction event) -> {
            if (event.action() == TrapAction.TRAP_DISARMED) {
                handler.accept(event.trap());
            }
        });
    }

    /** Another NPC near it has told this, see {@link ScriptEvents#send}. */
    @SuppressWarnings("unchecked")
    public <E extends ScriptEvent> NpcHooks hears(Class<E> type, Consumer<Heard<E>> handler) {
        for (int npcId : npcIds) {
            on.hear(npcId, type, heard -> {
                if (scope.test(heard.npc())) {
                    handler.accept((Heard<E>) heard);
                }
            });
        }
        return this;
    }

    private <E extends IBaseEvent> NpcHooks listen(
            String hook, EventType type, Function<E, ? extends Npc> npcOf, Consumer<E> handler) {
        final Consumer<E> inScope = event -> {
            if (scope.test(npcOf.apply(event))) {
                handler.accept(event);
            }
        };
        for (int npcId : npcIds) {
            on.listen(npcId, type, hook, inScope);
        }
        return this;
    }
}
