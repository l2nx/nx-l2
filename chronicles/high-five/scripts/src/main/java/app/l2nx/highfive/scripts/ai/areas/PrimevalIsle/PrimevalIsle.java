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
package app.l2nx.highfive.scripts.ai.areas.PrimevalIsle;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.PartyDraw;
import app.l2nx.highfive.script.Approach;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Sight;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * How the dinosaurs of the Primeval Isle fight, flee and lie in wait, its eggs and its stinging plants.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class PrimevalIsle implements Script {
    private static final int ANCIENT_EGG = 18344;
    private static final int SPRIGANT_ANESTHESIA = 18345;
    private static final int SPRIGANT_DEADLY_POISON = 18346;
    private static final int SAILREN = 29065;
    private static final int ORNITHOMIMUS = 22742;
    private static final int DEINONYCHUS = 22743;
    private static final int[] MONSTERS = {
        22196, // Velociraptor
        22198, // Velociraptor
        22200, // Ornithomimus
        22202, // Ornithomimus
        22203, // Deinonychus
        22205, // Deinonychus
        22208, // Pachycephalosaurus
        22210, // Pachycephalosaurus
        22211, // Wild Strider
        22213, // Wild Strider
        22223, // Velociraptor
        22224, // Ornithomimus
        22225, // Deinonychus
        22226, // Pachycephalosaurus
        22227, // Wild Strider
        ORNITHOMIMUS,
        DEINONYCHUS,
    };
    private static final int[] TYRANNOSAURS = {22215, 22216, 22217};
    private static final Set<Integer> PREY = Set.of(
            22200, // Ornithomimus
            22201, // Ornithomimus
            22202, // Ornithomimus
            22203, // Deinonychus
            22204, // Deinonychus
            22205, // Deinonychus
            22224, // Ornithomimus
            22225 // Deinonychus
            );

    private static final int DEINONYCHUS_MESOZOIC_STONE = 14828;

    private static final SkillHolder ANESTHESIA = new SkillHolder(5085, 1);
    private static final SkillHolder DEADLY_POISON = new SkillHolder(5086, 1);
    private static final SkillHolder BERSERK = new SkillHolder(5087, 1);
    private static final SkillHolder STRONGER_BERSERK = new SkillHolder(5087, 2);
    private static final SkillHolder STUN_FROM_AFAR = new SkillHolder(5120, 1);
    private static final SkillHolder STUN = new SkillHolder(5083, 4);
    private static final SkillHolder SILENCE = new SkillHolder(5081, 4);
    private static final SkillHolder SPINNING_SLASH = new SkillHolder(5082, 4);
    private static final SkillHolder BITE = new SkillHolder(6172, 1);

    private static final int WAY_OF_A_FLIGHT = 3_000;
    private static final int RANGE_OF_THE_EGG = 500;
    private static final int REACH_OF_THE_AMBUSH = 800;
    private static final int TOO_FAR_FOR_ITS_TEETH = 100;
    /** Percent of its HP. */
    private static final int BERSERK_BELOW = 60;

    private static final Duration STINGS_EVERY = Duration.ofSeconds(15);
    private static final Duration UNTIL_THE_AMBUSH = Duration.ofSeconds(6);
    private static final Duration UNTIL_THE_NEXT_LOOK = Duration.ofMinutes(30);
    private static final Duration LINE_STAYS = Duration.ofSeconds(6);
    /** While it casts its haste, for three seconds at most. */
    private static final Duration UNTIL_IT_LOOKS_AGAIN = Duration.ofSeconds(1);

    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Speech speech;
    private final Neighbours neighbours;
    private final Items items;

    private final ScriptState<Dinosaur> dinosaurs = ScriptState.of(Dinosaur.class, Dinosaur::new);
    private final ScriptState<Tyrannosaur> tyrannosaurs = ScriptState.of(Tyrannosaur.class, Tyrannosaur::new);
    private final ScriptState<Egg> eggs = ScriptState.of(Egg.class, Egg::new);

    private static final class Dinosaur {
        private boolean fled;
        private boolean strengthened;
        private int factorOfChances = 1;
    }

    private static final class Tyrannosaur {
        private boolean hasNoticedSomebody;
    }

    private static final class Egg {
        private boolean broken;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(MONSTERS).sees(this::monsterSees).attack(this::monsterStruck);
        on.npc(TYRANNOSAURS)
                .spawn(this::tyrannosaurAppeared)
                .sees(this::tyrannosaurSees)
                .aggroRange(this::notice)
                .attack(this::tyrannosaurStruck);
        on.npc(SPRIGANT_ANESTHESIA).spawn(sprigant -> sting(sprigant, ANESTHESIA));
        on.npc(SPRIGANT_DEADLY_POISON).spawn(sprigant -> sting(sprigant, DEADLY_POISON));
        on.npc(ANCIENT_EGG).attack(this::eggStruck).kill(this::findStoneRarely);
        on.npc(ORNITHOMIMUS).kill(kill -> {
            if (dinosaurs.of(kill.npc()).fled) {
                findStoneRarely(kill);
            }
        });
        on.npc(SAILREN).kill(kill -> {
            final Player finder = PartyDraw.draw(kill.player(), kill.npc(), _ -> true);
            if (finder != null) {
                findStone(finder);
            }
        });
        on.requireItem(DEINONYCHUS_MESOZOIC_STONE);
    }

    /** The data count so: a chance of 0 comes true once in a hundred. */
    private static boolean comesTrue(int chance) {
        return ClockBridge.random().nextInt(100) <= chance;
    }

    private static double hpPercentOf(Npc npc) {
        return (npc.getCurrentHp() / npc.getMaxHp()) * 100;
    }

    private void monsterSees(Sight sight) {
        if (sight.seen() instanceof Player player) {
            meet(sight.npc(), player);
        }
    }

    private void meet(Npc monster, Player player) {
        // Another skill would take the place of the haste that is being cast, and casting it cannot flee. It is told of
        // each player once.
        if (casting.isCasting(monster, hasteOf(monster))) {
            timers.with(monster, player).after(UNTIL_IT_LOOKS_AGAIN, () -> {
                if (!monster.isDead()) {
                    meet(monster, player);
                }
            });
            return;
        }
        final Dinosaur dinosaur = dinosaurs.of(monster);
        if (isFrightened(monster, dinosaur)) {
            dinosaur.fled = true;
            ai.forgetHate(monster);
            movements.fleeFrom(monster, player.getLocation(), WAY_OF_A_FLIGHT);
            return;
        }
        final StatSet data = monster.getTemplate().getParameters();
        if (data.getInt("ag_type", 0) != 1) {
            return;
        }
        if (comesTrue(data.getInt("ProbPhysicalSpecial1", 0) * dinosaur.factorOfChances)) {
            castWhenReady(monster, player, data.getObject("PhysicalSpecial1", SkillHolder.class));
        } else if (comesTrue(data.getInt("ProbPhysicalSpecial2", 0) * dinosaur.factorOfChances)) {
            castWhenReady(monster, player, data.getObject("PhysicalSpecial2", SkillHolder.class));
        }
    }

    private static SkillHolder hasteOf(Npc monster) {
        return monster.getTemplate().getParameters().getObject("SelfRangeBuff1", SkillHolder.class);
    }

    private static boolean isFrightened(Npc monster, Dinosaur dinosaur) {
        return switch (monster.getId()) {
            case DEINONYCHUS -> ClockBridge.random().nextInt(100) < 30;
            case ORNITHOMIMUS -> !dinosaur.fled;
            default -> false;
        };
    }

    private void castWhenReady(Npc npc, Creature target, SkillHolder skill) {
        if (casting.canCast(npc, skill)) {
            casting.cast(npc, target, skill);
        }
    }

    /** @return whether the cast has begun */
    private boolean castOnTheSpot(Npc npc, SkillHolder skill) {
        if (!casting.canCast(npc, skill)) {
            return false;
        }
        // On its way it begins no cast.
        movements.halt(npc);
        return casting.cast(npc, skill);
    }

    private void monsterStruck(Attack hit) {
        final Npc monster = hit.npc();
        final Dinosaur dinosaur = dinosaurs.of(monster);
        dinosaur.factorOfChances = hpPercentOf(monster) <= 50 ? 2 : 1;
        if (!dinosaur.strengthened && (hpPercentOf(monster) <= 30)) {
            strengthen(monster, dinosaur);
        }
    }

    private void strengthen(Npc monster, Dinosaur dinosaur) {
        final Creature enemy = ai.enemyOf(monster);
        ai.forgetHate(monster);
        final SkillHolder haste = hasteOf(monster);
        // Muted it fights on without: canCast would let it turn away with every blow.
        if (!monster.isSkillDisabled(haste.getSkill())) {
            dinosaur.strengthened = true;
            final boolean begun = castOnTheSpot(monster, haste);
            movements.run(monster);
            if (begun) {
                return;
            }
        }
        if (enemy == null) {
            return;
        }
        final StatSet data = monster.getTemplate().getParameters();
        if (comesTrue(data.getInt("ProbPhysicalSpecial1", 0) * dinosaur.factorOfChances)) {
            castWhenReady(monster, enemy, data.getObject("PhysicalSpecial1", SkillHolder.class));
        }
        if (comesTrue(data.getInt("ProbPhysicalSpecial2", 0) * dinosaur.factorOfChances)) {
            castWhenReady(monster, enemy, data.getObject("PhysicalSpecial2", SkillHolder.class));
        }
    }

    private void tyrannosaurAppeared(Npc tyrannosaur) {
        final StatSet data = tyrannosaur.getTemplate().getParameters();
        if (data.getInt("CollectGhost", 0) == 1) {
            vanishAfter(tyrannosaur, Duration.ofMinutes(data.getInt("CollectGhostDespawnTime", 30)));
        }
    }

    private void vanishAfter(Npc tyrannosaur, Duration delay) {
        timers.with(tyrannosaur).after(delay, () -> {
            if (tyrannosaur.isDead()) {
                return;
            }
            if (tyrannosaur.isInCombat()) {
                vanishAfter(tyrannosaur, UNTIL_THE_NEXT_LOOK);
            } else {
                spawns.despawn(tyrannosaur);
            }
        });
    }

    private void tyrannosaurSees(Sight sight) {
        final Npc tyrannosaur = sight.npc();
        calmDownOnceHealed(tyrannosaur);
        if ((sight.seen() instanceof Npc prey)
                && PREY.contains(prey.getId())
                && !casting.isCasting(tyrannosaur, BERSERK)) {
            casting.cast(tyrannosaur, prey, BITE);
            movements.run(tyrannosaur);
        }
    }

    private void notice(Approach approach) {
        final Npc tyrannosaur = approach.npc();
        calmDownOnceHealed(tyrannosaur);
        final Tyrannosaur state = tyrannosaurs.of(tyrannosaur);
        if (state.hasNoticedSomebody
                || casting.isCasting(tyrannosaur, BERSERK)
                || (levelOfBerserkOn(tyrannosaur) > 0)) {
            return;
        }
        state.hasNoticedSomebody = true;
        speech.wonder(tyrannosaur);
        ai.forgetHate(tyrannosaur);
        final int prey = approach.player().getObjectId();
        timers.with(tyrannosaur).after(UNTIL_THE_AMBUSH, () -> ambush(tyrannosaur, state, prey));
    }

    private void ambush(Npc tyrannosaur, Tyrannosaur state, int handle) {
        state.hasNoticedSomebody = false;
        final Player prey = World.getPlayer(handle);
        if ((prey != null) && prey.isInsideRadius3D(tyrannosaur, REACH_OF_THE_AMBUSH)) {
            if (!casting.isCasting(tyrannosaur, BERSERK)) {
                casting.cast(tyrannosaur, prey, STUN_FROM_AFAR);
            }
            ai.attack(tyrannosaur, prey);
        }
    }

    private void tyrannosaurStruck(Attack hit) {
        final Npc tyrannosaur = hit.npc();
        calmDownOnceHealed(tyrannosaur);
        // Another skill would take the place of a Berserk that is being cast.
        if (casting.isCasting(tyrannosaur, BERSERK) || goesBerserk(tyrannosaur)) {
            return;
        }
        final int anger = angerOf(tyrannosaur);
        if (tyrannosaur.calculateDistance3D(hit.player()) > TOO_FAR_FOR_ITS_TEETH) {
            castByChance(tyrannosaur, hit.player(), STUN_FROM_AFAR, 10 * anger);
            return;
        }
        final Creature enemy = ai.enemyOf(tyrannosaur);
        castByChance(tyrannosaur, enemy, STUN_FROM_AFAR, 10 * anger);
        castByChance(tyrannosaur, enemy, STUN, 5 * anger);
        castByChance(tyrannosaur, enemy, SILENCE, 3 * anger);
        castByChance(tyrannosaur, enemy, SPINNING_SLASH, 5 * anger);
    }

    /** Berserk has no end of its own, and nobody tells of a wound that has healed. */
    private void calmDownOnceHealed(Npc tyrannosaur) {
        if ((levelOfBerserkOn(tyrannosaur) > 0) && (hpPercentOf(tyrannosaur) > BERSERK_BELOW)) {
            casting.end(tyrannosaur, BERSERK);
        }
    }

    private boolean goesBerserk(Npc tyrannosaur) {
        final double hp = hpPercentOf(tyrannosaur);
        if (hp > BERSERK_BELOW) {
            return false;
        }
        final SkillHolder rage = hp <= 30 ? STRONGER_BERSERK : BERSERK;
        final int level = levelOfBerserkOn(tyrannosaur);
        if ((level >= rage.getSkillLevel()) || !castOnTheSpot(tyrannosaur, rage)) {
            return false;
        }
        if (level > 0) {
            // The stronger one is not laid over the weaker one.
            casting.end(tyrannosaur, BERSERK);
        }
        return true;
    }

    private int levelOfBerserkOn(Npc tyrannosaur) {
        return casting.levelOn(tyrannosaur, BERSERK.getSkillId());
    }

    /** What the chances of its skills are multiplied by. */
    private int angerOf(Npc tyrannosaur) {
        return switch (levelOfBerserkOn(tyrannosaur)) {
            case 2 -> 5;
            case 1 -> 3;
            default -> tyrannosaurs.of(tyrannosaur).hasNoticedSomebody ? 1 : 0;
        };
    }

    private void castByChance(Npc npc, Creature target, SkillHolder skill, int chance) {
        if (comesTrue(chance)) {
            castWhenReady(npc, target, skill);
        }
    }

    private void sting(Npc sprigant, SkillHolder skill) {
        timers.with(sprigant).every(STINGS_EVERY, () -> {
            if (!sprigant.isDead()) {
                casting.cast(sprigant, skill);
            }
        });
    }

    private void eggStruck(Attack hit) {
        final Egg egg = eggs.of(hit.npc());
        if (egg.broken || !comesTrue(80)) {
            return;
        }
        egg.broken = true;
        final Playable attacker = hit.attacker();
        neighbours.forEach(hit.npc(), RANGE_OF_THE_EGG, Attackable.class, monster -> {
            if (ClockBridge.random().nextBoolean()) {
                ai.attack(monster, attacker);
            }
        });
    }

    private void findStoneRarely(Kill kill) {
        if (ClockBridge.random().nextInt(100) < 3) {
            findStone(kill.player());
        }
    }

    private void findStone(Player player) {
        if (player.isInventoryUnder80(false)) {
            items.give(player, DEINONYCHUS_MESOZOIC_STONE, 1);
            if (!player.hasPet()) {
                items.use(player, DEINONYCHUS_MESOZOIC_STONE);
            }
            player.tell(ScreenLineShown.of(NpcStringId.LIFE_STONE_FROM_THE_BEGINNING_ACQUIRED, LINE_STAYS));
        } else {
            player.tell(ScreenLineShown.of(
                    NpcStringId
                            .WHEN_INVENTORY_WEIGHT_NUMBER_ARE_MORE_THAN_80_THE_LIFE_STONE_FROM_THE_BEGINNING_CANNOT_BE_ACQUIRED,
                    LINE_STAYS));
        }
    }
}
