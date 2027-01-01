/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.spawn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.SummonAnimation;
import app.l2nx.highfive.entity.actor.holders.npc.MinionHolder;
import app.l2nx.highfive.entity.actor.holders.npc.MinionList;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

class SpawnsTest {
    private final Spawns spawns = new Spawns();

    @Test
    void moveSpawnPoint_shouldNameThePlaceOfTheNextAppearance() {
        final Npc npc = mock(Npc.class, RETURNS_DEEP_STUBS);
        final Location place = new Location(1, 2, 3);

        spawns.moveSpawnPoint(npc, place);

        verify(npc.getSpawn()).setLocation(place);
    }

    @Test
    void neverBringBack_shouldLeaveThePlaceEmpty() {
        final Npc npc = mock(Npc.class, RETURNS_DEEP_STUBS);

        spawns.neverBringBack(npc);

        verify(npc.getSpawn()).stopRespawn();
    }

    @Test
    void noticeSilentMove_shouldMarkTheNpc_whateverItsDataSay() {
        final Npc npc = mock(Npc.class, RETURNS_DEEP_STUBS);

        spawns.noticeSilentMove(npc);

        verify(npc.asAttackable()).setSeeThroughSilentMove(true);
    }

    @Test
    void spawnOnTheGround_shouldTakeTheHeightOfTheGround() {
        final Spawns placed = spy(spawns);
        final Npc npc = mock(Npc.class);
        doReturn(npc).when(placed).spawn(eq(18_804), any(Location.class));
        try (MockedStatic<Geo> geo = mockStatic(Geo.class)) {
            geo.when(() -> Geo.height(10, 20, -500)).thenReturn(-560);

            assertThat(placed.spawnOnTheGround(18_804, new Location(10, 20, -500, 7)))
                    .isSameAs(npc);
        }
        verify(placed)
                .spawn(
                        eq(18_804),
                        argThat((Location place) -> (place.getX() == 10)
                                && (place.getY() == 20)
                                && (place.getZ() == -560)
                                && (place.getHeading() == 7)));
    }

    @Test
    void dismissMinions_shouldSendThemAway_alsoOfALeaderThatIsNoRaid() {
        final Npc leader = mock(Npc.class, RETURNS_DEEP_STUBS);

        spawns.dismissMinions(leader);

        verify(leader.asMonster().getMinionList()).onMasterDie(true);
    }

    @Test
    void minionsOf_shouldNameTheNpcAndItsType_whenTheDataMakeItNoMonster() {
        final Npc keeper = mock(Npc.class, RETURNS_DEEP_STUBS);
        when(keeper.asMonster()).thenReturn(null);
        when(keeper.getId()).thenReturn(20_767);
        when(keeper.getTemplate().getType()).thenReturn("Folk");

        assertThatThrownBy(() -> spawns.minionsOf(keeper))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("20767")
                .hasMessageContaining("Folk");
    }

    @Test
    void spawnMinions_shouldBringTheGroupTheLeaderHasUnderTheName() {
        final Monster leader = mock(Monster.class, RETURNS_DEEP_STUBS);
        when(leader.asMonster()).thenReturn(leader);
        when(leader.getTemplate().getParameters().getMinionList("Privates2"))
                .thenReturn(List.of(new MinionHolder(22_695, 1, 1, 0, 0), new MinionHolder(22_696, 1, 1, 0, 0)));

        try (MockedStatic<MinionList> minions = mockStatic(MinionList.class)) {
            spawns.spawnMinions(leader, "Privates2");

            minions.verify(() -> MinionList.spawnMinion(leader, 22_695));
            minions.verify(() -> MinionList.spawnMinion(leader, 22_696));
        }
    }

    @Nested
    @ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
    @Execution(ExecutionMode.SAME_THREAD)
    @ResourceLock(ClockBridgeExtension.LOCK)
    @ResourceLock(WorldLoopExtension.LOCK)
    class WithoutASpawn {
        private static final int TRAP = 18_378;
        private static final int MONSTER = 22_746;

        // Once for the world both tests share: a second one would give out the same ids again.
        @BeforeAll
        static void giveOutIds() {
            new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        }

        @Test
        void layTrap_shouldLayATrapOfNobodyThatNothingHurtsOrEnds() {
            inAWorldThatKnows(TRAP, () -> {
                final int reflection = new InstanceManager(ScriptPlay.timers())
                        .createDynamicInstance(0)
                        .getId();

                final Trap trap = spawns.layTrap(TRAP, new Location(143_680, 142_608, -11_886, 500), reflection);

                assertThat(World.findObject(trap.getObjectId())).isSameAs(trap);
                assertThat(trap.getLocation()).isEqualTo(new Location(143_680, 142_608, -11_886, 500, reflection));
                assertThat(trap.getOwner()).isNull();
                assertThat(trap.hasLifeTime()).isFalse();
                assertThat(trap.isInvul()).isTrue();
                assertThat(trap.vitals().hp()).isEqualTo(trap.getMaxHp());
            });
        }

        @Test
        void summonWithoutHome_shouldBringAMonsterInFullHealthThatBelongsToNoPlace() {
            inAWorldThatKnows(MONSTER, () -> {
                final Location place = new Location(-180_450, 185_507, -10_544, 500);

                final Npc monster = spawns.summonWithoutHome(MONSTER, place);

                assertThat(World.findObject(monster.getObjectId())).isSameAs(monster);
                assertThat(monster.getId()).isEqualTo(MONSTER);
                assertThat(monster.isMonster()).isTrue();
                assertThat(monster.getLocation()).isEqualTo(place);
                assertThat(monster.getSpawn()).isNull();
                assertThat(monster.vitals().hp()).isEqualTo(monster.getMaxHp());
                assertThat(monster.vitals().mp()).isEqualTo(monster.getMaxMp());
                assertThat(SummonAnimation.isShown(monster)).isTrue();
            });
        }

        private static void inAWorldThatKnows(int npcId, Runnable test) {
            final NpcTemplate template =
                    new NpcTemplate(new StatSet(Map.of("id", npcId, "baseHpMax", 1_000, "baseMpMax", 500)));
            template.setSkills(Map.of());
            template.setParameters(new StatSet());
            final NpcData data = mock(NpcData.class);
            when(data.getTemplate(npcId)).thenReturn(template);

            try (MockedStatic<NpcData> npcs = mockStatic(NpcData.class);
                    MockedStatic<ZoneManager> zones = mockStatic(ZoneManager.class, RETURNS_DEEP_STUBS);
                    MockedStatic<WalkingManager> walking = mockStatic(WalkingManager.class, RETURNS_DEEP_STUBS)) {
                npcs.when(NpcData::getInstance).thenReturn(data);
                WorldLoopExtension.runInPass(test);
            }
        }
    }

    @Nested
    class SpawnNear {
        @Test
        void spawnNear_shouldRefuseAPlaceThatIsNone_insteadOfStandingBesideIt() {
            assertThatThrownBy(() -> spawns.spawnNear(29019, new Location(0, 0, -100)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("29019");
        }
    }

    @Nested
    class Spawn {
        @Test
        void spawn_shouldNameTheNpcItDoesNotKnow() {
            try (MockedStatic<NpcData> data = mockStatic(NpcData.class)) {
                data.when(NpcData::getInstance).thenReturn(mock(NpcData.class));

                assertThatThrownBy(() -> spawns.spawn(999_999, new Location(1, 2, 3)))
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("999999");
            }
        }
    }
}
