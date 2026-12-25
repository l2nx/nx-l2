/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.spawn;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.holders.npc.MinionHolder;
import app.l2nx.highfive.entity.actor.holders.npc.MinionList;
import app.l2nx.highfive.entity.actor.instance.Monster;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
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
    void dismissMinions_shouldSendThemAway_alsoOfALeaderThatIsNoRaid() {
        final Npc leader = mock(Npc.class, RETURNS_DEEP_STUBS);

        spawns.dismissMinions(leader);

        verify(leader.asMonster().getMinionList()).onMasterDie(true);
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
