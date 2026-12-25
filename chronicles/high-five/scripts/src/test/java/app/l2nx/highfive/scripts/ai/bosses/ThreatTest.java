/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Attack;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ResourceLock(WorldLoopExtension.LOCK)
class ThreatTest {
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Npc boss = mock(Npc.class);
    private MockedStatic<World> world;
    private Player first;
    private Player second;
    private int nextHandle = 1;

    @BeforeEach
    void setUp() {
        world = mockStatic(World.class);
        first = player();
        second = player();
        life(1);
    }

    @AfterEach
    void close() {
        world.close();
    }

    private Player player() {
        final int handle = nextHandle++;
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(handle);
        world.when(() -> World.findObject(handle)).thenReturn(player);
        return player;
    }

    private void life(double part) {
        when(boss.getMaxHp()).thenReturn(100);
        when(boss.getCurrentHp()).thenReturn(100 * part);
    }

    private Creature strongestAfter(Consumer<Threat> fight) {
        return WorldLoopExtension.callInPass(() -> {
            final Threat threat = new Threat();
            fight.accept(threat);
            return threat.strongest(boss);
        });
    }

    private Attack blow(Player attacker, int damage, Skill skill) {
        return Attack.builder()
                .npc(boss)
                .player(attacker)
                .damage(damage)
                .skill(skill)
                .build();
    }

    @Test
    void blowOfAWeapon_shouldCountMoreThanASpellOfTheSameDamage() {
        final Creature strongest = strongestAfter(threat -> {
            threat.struck(blow(first, 1_000, mock(Skill.class)));
            threat.struck(blow(second, 100, null));
        });

        assertThat(strongest).isSameAs(second);
    }

    @Test
    void spell_shouldCountMore_theWeakerTheBossIs() {
        // 90,000 below a quarter of its health, 6,000 in full health; the other one stands at 50,000.
        final Consumer<Threat> fight = threat -> {
            threat.struck(blow(first, 2_700, mock(Skill.class)));
            threat.add(second, 50_000, 50_000);
        };

        assertThat(strongestAfter(fight)).isSameAs(second);
        life(0.2);
        assertThat(strongestAfter(fight)).isSameAs(first);
    }

    @Test
    void knownOne_shouldKeepAHigherThreat_andGetOneThatIsMuchHigher() {
        assertThat(strongestAfter(threat -> {
                    threat.add(first, 100_000, 100_000);
                    threat.add(first, 10, 10);
                    threat.add(second, 50_000, 50_000);
                }))
                .isSameAs(first);
        assertThat(strongestAfter(threat -> {
                    threat.add(first, 10, 10);
                    threat.add(first, 100_000, 100_000);
                    threat.add(second, 50_000, 50_000);
                }))
                .isSameAs(first);
    }

    @Test
    void knownOne_shouldKeepWhatIsAboveTheGivenNumber_notAboveTheNewThreat() {
        final Consumer<Threat> before = threat -> {
            threat.add(first, 20_000, 20_000);
            threat.add(second, 50_000, 50_000);
        };

        assertThat(strongestAfter(before.andThen(threat -> threat.add(first, 100_000, 1_000))))
                .isSameAs(second);
        assertThat(strongestAfter(before.andThen(threat -> threat.add(first, 100_000, 30_000))))
                .isSameAs(first);
    }

    @Test
    void newOne_shouldTakeThePlaceOfTheWeakest() {
        final Player third = player();
        final Player fourth = player();
        final Consumer<Threat> four = threat -> {
            threat.add(first, 100_000, 100_000);
            threat.add(second, 10_000, 10_000);
            threat.add(third, 50_000, 50_000);
            threat.add(fourth, 30_000, 30_000);
        };
        when(first.isDead()).thenReturn(true);
        when(third.isDead()).thenReturn(true);
        assertThat(strongestAfter(four)).isSameAs(fourth);

        when(fourth.isDead()).thenReturn(true);
        assertThat(strongestAfter(four)).as("the weakest is forgotten").isNull();
    }

    @Test
    void whoIsDeadOrFarOrGone_shouldBeNoThreat() {
        final Consumer<Threat> fight = threat -> threat.add(first, 100_000, 100_000);

        when(boss.calculateDistance3D(first)).thenReturn(9_001.0);
        assertThat(strongestAfter(fight)).isNull();
        when(boss.calculateDistance3D(first)).thenReturn(9_000.0);
        assertThat(strongestAfter(fight)).isSameAs(first);
        world.when(() -> World.findObject(1)).thenReturn(null);
        assertThat(strongestAfter(fight)).isNull();
    }
}
