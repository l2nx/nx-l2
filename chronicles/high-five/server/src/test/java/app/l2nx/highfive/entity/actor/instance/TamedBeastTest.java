/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TamedBeastTest {
    private static final int GOLDEN_SPICE = 15_474;
    private static final Duration BETWEEN_MEALS = Duration.ofMinutes(1);

    private final CreatureAI ai = mock(CreatureAI.class);
    private int foodChecks;

    private HeldItems held;
    private List<MockedStatic<?>> bound;
    private Player owner;
    private TamedBeast beast;

    @BeforeEach
    void tame() {
        held = new HeldItems();
        final MockedStatic<NpcData> npcData = mockStatic(NpcData.class);
        final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
        final MockedStatic<WalkingManager> walking = mockStatic(WalkingManager.class);
        bound = List.of(npcData, zoneManager, walking);
        final NpcData npcs = mock(NpcData.class);
        when(npcs.getTemplate(TestNpcs.NPC_ID)).thenReturn(TestNpcs.template());
        npcData.when(NpcData::getInstance).thenReturn(npcs);
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getRegion(any(ILocational.class))).thenReturn(mock(ZoneRegion.class));
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        walking.when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));

        owner = held.player(80, 100, 1_000);
        WorldLoopExtension.runInPass(() -> {
            World.init();
            held.hold(owner.getInventory(), held.template(GOLDEN_SPICE, "is_stackable", true), 10);
            beast = new WatchedBeast(owner);
        });
    }

    @AfterEach
    void close() {
        bound.forEach(MockedStatic::close);
        held.close();
    }

    @Test
    void die_shouldStopTheCheckOfTheFood() {
        WorldLoopExtension.passAfter(BETWEEN_MEALS);
        assertThat(foodChecks).as("checks while it lives").isEqualTo(1);
        assertThat(spiceLeft()).isEqualTo(9);

        WorldLoopExtension.runInPass(() -> beast.doDie(null));
        WorldLoopExtension.passAfter(BETWEEN_MEALS);

        assertThat(foodChecks).as("checks after its death").isEqualTo(1);
    }

    @Test
    void deleteMe_shouldTakeTheBodyOutOfTheWorld_whenTheBeastHasDied() {
        final int id = WorldLoopExtension.callInPass(beast::getObjectId);
        WorldLoopExtension.runInPass(() -> beast.doDie(null));
        assertThat(WorldLoopExtension.callInPass(() -> World.findObject(id)))
                .as("the body")
                .isSameAs(beast);

        WorldLoopExtension.runInPass(beast::deleteMe);

        assertThat(WorldLoopExtension.callInPass(() -> World.findObject(id))).isNull();
    }

    private long spiceLeft() {
        return WorldLoopExtension.callInPass(
                () -> owner.getInventory().getItemByItemId(GOLDEN_SPICE).getCount());
    }

    private final class WatchedBeast extends TamedBeast {
        private WatchedBeast(Player owner) {
            super(TestNpcs.NPC_ID, owner, GOLDEN_SPICE, 0, 0, 0, true);
        }

        @Override
        public CreatureAI getAI() {
            return ai;
        }

        // In these tests only the food check calls this, so each call is one check.
        @Override
        public Player getOwner() {
            foodChecks++;
            return super.getOwner();
        }
    }
}
