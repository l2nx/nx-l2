/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.mechanics.multisell.ListContainer;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.*;
import app.l2nx.highfive.oldms.OldMultisellData;
import app.l2nx.highfive.oldms.PreparedListContainer;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.shop.view.MultisellShown;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.io.File;
import java.lang.reflect.Field;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Isolated;

@ExtendWith(WorldLoopExtension.class)
@Isolated
class MultisellBytesTest {
    private final GameClient client = mock(GameClient.class);
    private final List<Object> told = new ArrayList<>();
    private int handle = 300_000_000;

    @Test
    void windows_shouldBeTheSameBytes() {
        io.netty.util.ResourceLeakDetector.setLevel(io.netty.util.ResourceLeakDetector.Level.DISABLED);
        File root = new File("").getAbsoluteFile();
        while (!new File(root, "chronicles/high-five/datapack").isDirectory()) root = root.getParentFile();
        ServerConfig.DATAPACK_ROOT = new File(root, "chronicles/high-five/datapack");
        WorldLoopExtension.runInPass(() -> {
            try {
                compare();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private void compare() throws ReflectiveOperationException {
        app.l2nx.highfive.config.GeneralConfig.CUSTOM_MULTISELL_LOAD = true;
        app.l2nx.highfive.config.GeneralConfig.CUSTOM_ITEMS_LOAD = true;
        final ItemData items = new ItemData();
        items.load();
        final Map<Integer, app.l2nx.highfive.oldms.ListContainer> old = field(OldMultisellData.class, "entries", new OldMultisellData());
        final MultisellData data = MultisellData.getInstance();
        final Map<Integer, ListContainer> now = field(MultisellData.class, "entries", data);
        assertThat(now.keySet()).isEqualTo(old.keySet());
        final Player player = mock(Player.class, withSettings().stubOnly());
        when(player.isGM()).thenReturn(true);
        final PlayerInventory bag = mock(PlayerInventory.class, withSettings().stubOnly());
        final Field inventory = Player.class.getDeclaredField("inventory");
        inventory.setAccessible(true);
        inventory.set(player, bag);
        when(player.getInventory()).thenReturn(bag);
        doAnswer(call -> told.add(call.getArgument(0))).when(player).tell(any(ViewEvent.class));
        final Npc npc = mock(Npc.class, withSettings().stubOnly());
        final Castle castle = mock(Castle.class, withSettings().stubOnly());
        when(npc.getCastle()).thenReturn(castle);
        when(npc.isInTown()).thenReturn(true);
        when(castle.getOwnerId()).thenReturn(1);
        final Multisells multisells = new Multisells();

        int frames = 0, entries = 0, different = 0;
        for (Integer id : new TreeSet<>(now.keySet())) {
            for (double tax : new double[] {0, 0.15, 0.25}) {
                when(castle.getTaxRate()).thenReturn(tax);
                for (int own = 0; own <= 3; own++) {
                    final List<Item> held = own == 0 ? List.of() : bag(now.get(id), own);
                    when(bag.getItems()).thenReturn(held);
                    told.clear();
                    multisells.open(npc, player, id, own > 0);
                    final List<String> after = MultiSellList.pages((MultisellShown) told.getFirst(), items).stream().map(this::hex).toList();
                    final PreparedListContainer list = new PreparedListContainer(old.get(id), own > 0, player, npc);
                    final List<String> before = new ArrayList<>();
                    int index = 0;
                    do {
                        before.add(hex(new OldMultiSellList(list, index)));
                        index += 40;
                    } while (index < list.getEntries().size());
                    frames += before.size();
                    entries += list.getEntries().size();
                    if (!before.equals(after)) {
                        different++;
                        if (different < 20) System.out.println("BYTES differ: list " + id + " tax " + tax + " own " + own);
                    }
                }
            }
        }
        System.out.println("BYTES multisell: " + now.size() + " lists, " + frames + " frames, " + entries + " entries, " + different + " differ");

        when(castle.getTaxRate()).thenReturn(0.0);
        final io.netty.buffer.ByteBuf out = UnpooledByteBufAllocator.DEFAULT.directBuffer(1 << 18);
        final Object rows557 = Class.forName("app.l2nx.highfive.network.protocol.p557.mapper.ShopFrames557").getConstructor(ItemData.class).newInstance(items);
        final var frames557 = (app.l2nx.highfive.network.protocol.p557.mapper.ShopFrames557) rows557;
        for (int[] what : new int[][] {{350980005, 0}, {311262512, 1}, {311262512, 2}}) {
            final boolean own = what[1] > 0;
            final List<Item> held = own ? bag(now.get(what[0]), 1).subList(0, what[1] == 1 ? 80 : 0) : List.of();
            when(bag.getItems()).thenReturn(held);
            final String name = what[0] + (own ? " own " + held.size() : " whole");
            for (int round = 0; round < 2; round++) {
                time("old 267 " + name, () -> {
                    final PreparedListContainer list = new PreparedListContainer(old.get(what[0]), own, player, npc);
                    int index = 0;
                    do {
                        free(new OldMultiSellList(list, index));
                        index += 40;
                    } while (index < list.getEntries().size());
                });
                time("new 267 " + name, () -> {
                    told.clear();
                    multisells.open(npc, player, what[0], own);
                    MultiSellList.pages((MultisellShown) told.getFirst(), items).forEach(this::free);
                });
                time("new 557 " + name, () -> {
                    told.clear();
                    multisells.open(npc, player, what[0], own);
                    frames557.write((ViewEvent) told.getFirst(), out.clear());
                });
            }
        }
        out.release();
        assertThat(different).isZero();
    }

    /** One of each first ingredient: plain, enchanted, or with everything. */
    private List<Item> bag(ListContainer list, int look) {
        final Map<Integer, Item> held = new LinkedHashMap<>();
        for (var entry : list.getEntries()) {
            final var first = entry.getIngredients().isEmpty() ? null : entry.getIngredients().getFirst();
            if (first == null || first.getTemplate() == null || first.getItemId() == 57 || first.getItemId() == 5575) continue;
            held.computeIfAbsent(first.getItemId(), _ -> {
                final Item item = new Item(handle++, first.getTemplate());
                if (first.isArmorOrWeapon() && look > 1) item.setEnchantLevel(1 + handle % 16);
                if (first.isArmorOrWeapon() && look > 2) {
                    item.setElementAttr((byte) (handle % 6), 1 + handle % 300);
                    if (handle % 2 == 0) item.setAugmentation(new Augmentation((handle % 1000 << 16) | 77));
                }
                return item;
            });
        }
        return new ArrayList<>(held.values());
    }

    private void free(ServerPacket packet) {
        packet.serialize(client, io.netty.buffer.PooledByteBufAllocator.DEFAULT).release();
    }

    private static void time(String what, Runnable work) {
        final var threads = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        for (int i = 0; i < 300; i++) work.run();
        final double[] micros = new double[9];
        final long bytes = threads.getCurrentThreadAllocatedBytes();
        for (int r = 0; r < micros.length; r++) {
            final long start = System.nanoTime();
            for (int i = 0; i < 50; i++) work.run();
            micros[r] = (System.nanoTime() - start) / 50 / 1000.0;
        }
        final long allocated = (threads.getCurrentThreadAllocatedBytes() - bytes) / (50 * micros.length);
        Arrays.sort(micros);
        System.out.println("BYTES time " + what + ": median " + micros[4] + " us, best " + micros[0] + ", worst " + micros[8] + ", " + allocated / 1024 + " KB");
    }

    private String hex(ServerPacket packet) {
        final ByteBuf frame = packet.serialize(client, UnpooledByteBufAllocator.DEFAULT);
        try {
            return ByteBufUtil.hexDump(frame);
        } finally {
            frame.release();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(Class<?> type, String name, Object owner) throws ReflectiveOperationException {
        final Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return (T) field.get(owner);
    }
}
