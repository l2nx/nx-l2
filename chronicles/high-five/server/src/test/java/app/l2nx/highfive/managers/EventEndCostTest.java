package app.l2nx.highfive.managers;

import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.ItemRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(WorldLoopExtension.class)
class EventEndCostTest {
    @Test
    void cost() {
        final HeldItems held = new HeldItems();
        final EtcItem other = held.template(20_000_100);
        final EtcItem token = held.template(20_000_101, "is_stackable", true);
        final List<app.l2nx.highfive.entity.actor.Player> owners = new java.util.ArrayList<>();
        for (int i = 0; i < 500; i++) {
            final app.l2nx.highfive.entity.actor.Player owner = held.player(200, 200, 1_000_000);
            org.mockito.Mockito.when(owner.isPlayer()).thenReturn(true);
            org.mockito.Mockito.when(owner.controller()).thenReturn(owner);
            owners.add(owner);
        }
        WorldLoopExtension.runInPass(() -> owners.forEach(app.l2nx.highfive.entity.World::addObject));
        final MassWork before = MassWork.swap(new MassWork(System::nanoTime));
        try {
            for (int round = 0; round < 6; round++) {
                final long[] took = new long[2];
                WorldLoopExtension.runInPass(() -> {
                    while (LiveItems.size() < 2_000_000) LiveItems.add(new Item(app.l2nx.highfive.managers.IdManager.getInstance().getNextId(), other));
                    owners.forEach(owner -> held.hold(owner.getInventory(), token, 5));
                });
                WorldLoopExtension.runInPass(() -> {
                    final long at = System.nanoTime();
                    ItemManager.getInstance().destroyItemsOfTemplates(List.of(20_000_101, 20_000_102, 20_000_103));
                    took[0] = System.nanoTime() - at;
                });
                for (int i = 0; i < 300; i++) WorldLoopExtension.passAfter(java.time.Duration.ofMillis(10));
                System.out.printf("EVENT END round %d: %.1f ms in the first pass, items %d%n", round, took[0] / 1e6, WorldLoopExtension.callInPass(LiveItems::size));
            }
        } finally {
            MassWork.swap(before);
            held.close();
        }
    }
}
