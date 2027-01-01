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
package app.l2nx.highfive.scripts.ai.areas.BeastFarm;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.pet.TamedBeasts;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * A young or adult beast answers only to the player who has raised it, and only to the plain spice of its line; a baby
 * answers to everybody, and blessed and S-grade spice work on it.
 *
 * @author Fulminus, Gigiikun
 */
@RequiredArgsConstructor
public final class BeastFarm implements Script {
    private static final int GOLDEN_SPICE = 15474;
    private static final int CRYSTAL_SPICE = 15475;

    private static final int EATS = 2;
    private static final int HATE_FOR_A_BAD_MEAL = 1;
    private static final int HATE_OF_A_GROWN_ONE = 99_999;

    private static final int BETTER_SPICE_WORKS = 33;
    private static final int BETTER_SPICE_WORKS_FULLY = 75;
    private static final int YOUNG_GROWS = 40;
    private static final int ADULT_IS_TAMED = 20;
    private static final int ADULT_GROWS = 25;

    private static final List<Kind> KINDS = List.of(
            Kind.builder()
                    .name("Alpine Kookaburra")
                    .baby(18873)
                    .golden(List.of(18874, 18876, 18878))
                    .crystal(List.of(18875, 18877, 18879))
                    .tamed(18869)
                    .build(),
            Kind.builder()
                    .name("Alpine Cougar")
                    .baby(18880)
                    .golden(List.of(18881, 18883, 18885))
                    .crystal(List.of(18882, 18884, 18886))
                    .tamed(18870)
                    .build(),
            Kind.builder()
                    .name("Alpine Buffalo")
                    .baby(18887)
                    .golden(List.of(18888, 18890, 18892))
                    .crystal(List.of(18889, 18891, 18893))
                    .tamed(18871)
                    .build(),
            Kind.builder()
                    .name("Alpine Grendel")
                    .baby(18894)
                    .golden(List.of(18895, 18897, 18899))
                    .crystal(List.of(18896, 18898, 18900))
                    .tamed(18872)
                    .build());

    private static final List<Nature> NATURES = List.of(
            Nature.of("%s of Focus", 6432, 6668),
            Nature.of("%s of Guiding", 6433, 6670),
            Nature.of("%s of Swifth", 6434, 6667),
            Nature.of("Berserker %s", 6671),
            Nature.of("%s of Protect", 6669, 6672),
            Nature.of("%s of Vigor", 6431, 6666));

    private static final Map<Integer, Spice> SPICES =
            Arrays.stream(Spice.values()).collect(Collectors.toMap(spice -> spice.skillId, Function.identity()));

    private final Drops drops;
    private final NpcAi ai;
    private final Scenes scenes;
    private final Spawns spawns;
    private final TamedBeasts tamedBeasts;

    private final ScriptState<Raiser> raisers = ScriptState.of(Raiser.class, Raiser::new);

    private static final class Raiser {
        /** Stays the same over a new login; 0: nobody has raised the beast. */
        private int objectId;
    }

    @Builder(toBuilder = true)
    private record Kind(String name, int baby, List<Integer> golden, List<Integer> crystal, int tamed) {
        List<Integer> raisedWith(int plainSpice) {
            return plainSpice == GOLDEN_SPICE ? golden : crystal;
        }
    }

    @Builder(toBuilder = true)
    private record Nature(String name, List<SkillHolder> abilities) {
        static Nature of(String name, int... abilities) {
            return new Nature(
                    name,
                    Arrays.stream(abilities)
                            .mapToObj(skillId -> new SkillHolder(skillId, 1))
                            .toList());
        }
    }

    private enum Grade {
        PLAIN,
        BLESSED,
        S
    }

    @RequiredArgsConstructor
    private enum Spice {
        GOLDEN(9049, Grade.PLAIN, GOLDEN_SPICE),
        CRYSTAL(9050, Grade.PLAIN, CRYSTAL_SPICE),
        BLESSED_GOLDEN(9051, Grade.BLESSED, GOLDEN_SPICE),
        BLESSED_CRYSTAL(9052, Grade.BLESSED, CRYSTAL_SPICE),
        S_GRADE_GOLDEN(9053, Grade.S, GOLDEN_SPICE),
        S_GRADE_CRYSTAL(9054, Grade.S, CRYSTAL_SPICE);

        private final int skillId;
        private final Grade grade;
        private final int plainItem;
    }

    @Override
    public void register(ScriptRegistration on) {
        for (Kind kind : KINDS) {
            whenFed(on, kind.baby(), (seen, spice) -> feedABaby(kind, seen, spice));
            raise(on, kind, Spice.GOLDEN);
            raise(on, kind, Spice.CRYSTAL);
        }
    }

    private void raise(ScriptRegistration on, Kind kind, Spice itsSpice) {
        final List<Integer> ages = kind.raisedWith(itsSpice.plainItem);
        final int young = ages.get(0);
        final int adult = ages.get(1);
        final int fullGrown = ages.get(2);
        whenFed(on, young, (seen, spice) -> {
            if (answers(seen, spice, itsSpice) && succeeds(YOUNG_GROWS)) {
                grow(seen, adult);
            }
        });
        whenFed(on, adult, (seen, spice) -> {
            if (!answers(seen, spice, itsSpice)) {
                return;
            }
            if (succeeds(ADULT_IS_TAMED)) {
                tame(seen, kind, spice);
            } else if (succeeds(ADULT_GROWS)) {
                grow(seen, fullGrown);
            }
        });
        whenFed(on, fullGrown, this::spitOut);
    }

    private boolean answers(SkillSeen seen, Spice spice, Spice itsSpice) {
        return (spice == itsSpice)
                && (raisers.of(seen.npc()).objectId == seen.caster().getObjectId());
    }

    private static void whenFed(ScriptRegistration on, int beastId, BiConsumer<SkillSeen, Spice> outcome) {
        on.npc(beastId).skillSeen(seen -> {
            final Npc beast = seen.npc();
            // The script hears of the spice a pass later: the beast may have grown or died since.
            if (!seen.targets().contains(beast) || beast.isDead() || beast.isDecayed()) {
                return;
            }
            final Spice spice = SPICES.get(seen.skill().getId());
            if (spice != null) {
                Replication.emit(beast, GestureShown.of(beast, EATS));
                outcome.accept(seen, spice);
            }
        });
    }

    private void feedABaby(Kind kind, SkillSeen seen, Spice spice) {
        final List<Integer> ages = kind.raisedWith(spice.plainItem);
        if (spice.grade == Grade.PLAIN) {
            grow(seen, ages.getFirst());
        } else if (!succeeds(BETTER_SPICE_WORKS)) {
            ai.attack(seen.npc(), seen.caster(), HATE_FOR_A_BAD_MEAL);
        } else if (!succeeds(BETTER_SPICE_WORKS_FULLY)) {
            grow(seen, ages.getFirst());
        } else if (spice.grade == Grade.BLESSED) {
            tame(seen, kind, spice);
        } else {
            grow(seen, ages.getLast());
        }
    }

    private void spitOut(SkillSeen seen, Spice spice) {
        seen.caster().tell(ScriptText.BEAST_SPAT_OUT_FEED);
        drops.drop(seen.npc(), seen.caster(), spice.plainItem, 1);
    }

    private void grow(SkillSeen seen, int nextId) {
        final Location place = seen.npc().getLocation();
        spawns.despawn(seen.npc());
        final Npc next = spawns.spawn(nextId, place);
        raisers.of(next).objectId = seen.caster().getObjectId();
        ai.attack(next, seen.caster(), HATE_OF_A_GROWN_ONE);
        scenes.select(seen.caster(), next);
    }

    private void tame(SkillSeen seen, Kind kind, Spice spice) {
        final Location place = seen.npc().getLocation();
        spawns.despawn(seen.npc());
        final Nature nature = NATURES.get(ClockBridge.random().nextInt(NATURES.size()));
        tamedBeasts.tame(
                seen.caster(),
                place,
                TamedBeasts.Beast.builder()
                        .npcId(kind.tamed())
                        .food(spice.plainItem)
                        .name(nature.name().formatted(kind.name()))
                        .abilities(nature.abilities())
                        .build());
    }

    private static boolean succeeds(int chance) {
        return ClockBridge.random().nextInt(100) < chance;
    }
}
