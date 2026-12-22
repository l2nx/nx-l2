/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.clientpackets.ClientPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.StatSet;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.ResolvableType;

/** A whole exchange as two High Five clients see it: the bytes they send and every byte they get, in order. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class ExchangeTranscriptTest {
    private static final int SELLER = 0x1000_0001;
    private static final int BUYER = 0x1000_0002;
    private static final int SWORD = 0x1000_0011;
    private static final int ARROWS = 0x1000_0012;
    private static final int COINS = 0x1000_0013;
    private static final String ACCEPT = "55" + "01000000";
    private static final String DENY = "55" + "00000000";
    private static final String CONFIRM = "1c" + "01000000";
    private static final String CANCEL = "1c" + "00000000";

    private final List<String> transcript = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final ItemData items = mock(ItemData.class);
    private final P267Adapter adapter = new P267Adapter(new P267Mappers(
            List.of(new MessageShownMapper(mock(NpcData.class), mock(SkillData.class), items)),
            List.of(new ExchangeMappers(items), new ActionMappers())));
    private final EtcItem sword = template(20_000_060, "Sword", false);
    private final EtcItem arrows = template(20_000_061, "Arrow", true);
    private final EtcItem adena = template(Inventory.ADENA_ID, "Adena", true);
    private final List<Item> held = new ArrayList<>();
    private AnnotationConfigApplicationContext commands;
    private Client seller;
    private Client buyer;
    private long maxAdena;

    private EtcItem template(int id, String name, boolean stackable) {
        final EtcItem template =
                new EtcItem(new StatSet(Map.of("item_id", id, "name", name, "is_stackable", stackable)));
        when(items.getTemplate(id)).thenReturn(template);
        return template;
    }

    private final class Client {
        private final String name;
        private final Player player = mock(Player.class, CALLS_REAL_METHODS);
        private final GameClient game = mock(GameClient.class);
        private final GameConnection connection = mock(GameConnection.class);
        private final PlayerInventory inventory;

        Client(int handle, String name) throws ReflectiveOperationException {
            this.name = name;
            inventory = new PlayerInventory(player) {
                @Override
                public void showLater() {
                    transcript.add(name + " gets the whole inventory");
                }
            };
            // A mock runs no initializers.
            set(Player.class, "inventory", inventory);
            set(WorldObject.class, "location", new Location(0, 0, 0));
            set(Creature.class, "template", mock(CreatureTemplate.class));
            final FloodProtectors limits = mock(
                    FloodProtectors.class, call -> call.getMethod().getReturnType() == boolean.class ? true : null);
            when(game.getPlayer()).thenReturn(player);
            when(game.getFloodProtectors()).thenReturn(limits);
            when(connection.client()).thenReturn(game);
            final AccessLevel level = mock(AccessLevel.class);
            when(level.allowTransaction()).thenReturn(true);
            final PlayerAppearance appearance = mock(PlayerAppearance.class);
            when(appearance.getVisibleName()).thenReturn(name);
            doReturn(handle).when(player).getObjectId();
            doReturn(name).when(player).getName();
            doReturn(true).when(player).isOnline();
            doReturn(false).when(player).isInOfflineMode();
            doReturn(false).when(player).isAlikeDead();
            doReturn(false).when(player).isGM();
            doReturn(false).when(player).isJailed();
            doReturn(false).when(player).isCastingNow();
            doReturn(false).when(player).isCastingSimultaneouslyNow();
            doReturn(true).when(player).isInSurroundingRegion(any());
            doReturn(50.0).when(player).calculateDistance3D(any(Player.class));
            doReturn(level).when(player).getAccessLevel();
            doReturn(appearance).when(player).getAppearance();
            doReturn(mock(EffectList.class)).when(player).getEffectList();
            doReturn(inventory).when(player).getInventory();
            doReturn(80).when(player).getInventoryLimit();
            doReturn(1_000).when(player).getMaxLoad();
            doNothing().when(player).refreshOverloaded();
            doNothing().when(player).removeItemFromShortcut(anyInt());
            doReturn(game).when(player).getClient();
            doReturn(new Recorder(this)).when(player).getPort();
            doAnswer(call -> {
                        gets(adapter.serializeLegacy(
                                call.<ServerPacket>getArgument(0), game, UnpooledByteBufAllocator.DEFAULT));
                        return null;
                    })
                    .when(player)
                    .sendPacket(any(ServerPacket.class));
        }

        private void set(Class<?> declaring, String name, Object value) throws ReflectiveOperationException {
            final Field field = declaring.getDeclaredField(name);
            field.setAccessible(true);
            field.set(player, value);
        }

        void sends(String packet) {
            transcript.add(name + " sends " + packet);
            WorldLoopExtension.runInPass(() -> run(packet));
        }

        private void run(String packet) {
            final ByteBuf frame = Unpooled.wrappedBuffer(ByteBufUtil.decodeHexDump(packet));
            final Object decoded = adapter.lookup(frame).decoder().decode(frame, connection);
            if (decoded instanceof ClientPacket legacy) {
                legacy.run();
            } else {
                handlerOf(decoded.getClass()).handle(player, (Command) decoded);
            }
        }

        void gets(ByteBuf frame) {
            transcript.add(name + " gets " + ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2));
            frame.release();
        }

        void holds(int handle, EtcItem template, long count) {
            final Item item = new Item(handle, template);
            World.addObject(item);
            held.add(item);
            item.setCount(count);
            inventory.addItem(ItemProcessType.NONE, item, null, null);
        }
    }

    private final class Recorder implements ClientPort {
        private final Client client;

        Recorder(Client client) {
            this.client = client;
        }

        @Override
        public void emit(ViewEvent event) {
            adapter.serialize(event, client.game, UnpooledByteBufAllocator.DEFAULT)
                    .forEach(client::gets);
        }

        @Override
        public void emitAndClose(ViewEvent event) {
            throw new AssertionError(event);
        }

        @Override
        public void legacy(LegacyPacket packet) {
            client.gets(adapter.serializeLegacy(packet, client.game, UnpooledByteBufAllocator.DEFAULT));
        }

        @Override
        public void legacyAndClose(LegacyPacket packet) {
            throw new AssertionError(packet);
        }
    }

    @SuppressWarnings("unchecked")
    private ContextCommandHandler<Player, Command> handlerOf(Class<?> command) {
        return commands.getBeansOfType(ContextCommandHandler.class).values().stream()
                .filter(handler -> ResolvableType.forClass(handler.getClass())
                                .as(ContextCommandHandler.class)
                                .resolveGeneric(1)
                        == command)
                .findFirst()
                .orElseThrow();
    }

    @BeforeEach
    void twoClientsWithTheirItems() throws ReflectiveOperationException {
        commands = new AnnotationConfigApplicationContext("app.l2nx.highfive.exchange.command");
        final IdentityRegistry registry =
                new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
        new IdManager(registry);
        new ItemManager(mock(ItemRepository.class), registry, mock(WorldMail.class), mock(BackgroundQueries.class));
        bind(ItemData.class, ItemData::getInstance, items);
        bind(EnchantItemOptionsData.class, EnchantItemOptionsData::getInstance, mock(EnchantItemOptionsData.class));
        statics.add(mockStatic(BlockList.class));
        bind(CursedWeaponsManager.class, CursedWeaponsManager::getInstance, mock(CursedWeaponsManager.class));
        maxAdena = PlayerConfig.MAX_ADENA;
        PlayerConfig.MAX_ADENA = 1_000_000;
        seller = new Client(SELLER, "Seller");
        buyer = new Client(BUYER, "Buyer");
        WorldLoopExtension.runInPass(() -> {
            World.addObject(seller.player);
            World.addObject(buyer.player);
            seller.holds(SWORD, sword, 1);
            seller.holds(ARROWS, arrows, 10);
            buyer.holds(COINS, adena, 500);
        });
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification accessor, T instance) {
        final MockedStatic<T> mocked = mockStatic(type);
        statics.add(mocked);
        mocked.when(accessor).thenReturn(instance);
    }

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(() -> {
            held.forEach(World::removeObject);
            World.removeObject(seller.player);
            World.removeObject(buyer.player);
        });
        statics.forEach(MockedStatic::close);
        commands.close();
        PlayerConfig.MAX_ADENA = maxAdena;
    }

    @Test
    void exchange_shouldShowBothClientsTheRecordedBytes_untilBothHaveConfirmed() {
        seller.sends("1a" + "02000010");
        buyer.sends(ACCEPT);
        seller.sends("1b" + "02000010" + "11000010" + "0100000000000000");
        seller.sends("1b" + "02000010" + "12000010" + "0400000000000000");
        buyer.sends("1b" + "01000010" + "13000010" + "c800000000000000");
        seller.sends(CONFIRM);
        buyer.sends("1b" + "01000010" + "13000010" + "0100000000000000");
        buyer.sends(CONFIRM);

        assertThat(transcript)
                .containsExactly(
                        "Seller sends 1a02000010",
                        "Buyer gets 7001000010",
                        "Seller gets 6276000000010000000c000000420075007900650072000000",
                        "Buyer sends 5501000000",
                        "Seller gets 6278000000010000000c000000420075007900650072000000",
                        "Seller gets " + "14020000100200"
                                + "110000103c2d3101000000000100000000000000050000000000000000000000000000000000"
                                + "fffffffff1d8fffffeff0000000000000000000000000000000000000000120000103d2d3101"
                                + "000000000a00000000000000050000000000000000000000000000000000fffffffff1d8ffff"
                                + "feff0000000000000000000000000000000000000000",
                        "Buyer gets 6278000000010000000c000000530065006c006c00650072000000",
                        "Buyer gets " + "14010000100100"
                                + "130000103900000000000000f401000000000000040000000000000000000000000000000000"
                                + "fffffffff1d8fffffeff0000000000000000000000000000000000000000",
                        "Seller sends 1b02000010110000100100000000000000",
                        "Seller gets " + "1a010004001100"
                                + "00103c2d310101000000000000000500000000000000000000000000feff0000000000000000"
                                + "000000000000000000000000",
                        "Seller gets " + "81010002000400"
                                + "110000103c2d310101000000000000000500000000000000000000000000feff000000000000"
                                + "0000000000000000000000000000",
                        "Buyer gets " + "1b010004001100"
                                + "00103c2d310101000000000000000500000000000000000000000000feff0000000000000000"
                                + "000000000000000000000000",
                        "Seller sends 1b02000010120000100400000000000000",
                        "Seller gets " + "1a010004001200"
                                + "00103d2d310104000000000000000500000000000000000000000000feff0000000000000000"
                                + "000000000000000000000000",
                        "Seller gets " + "81010003000400"
                                + "120000103d2d310104000000000000000500000000000000000000000000feff000000000000"
                                + "0000000000000000000000000000",
                        "Buyer gets " + "1b010004001200"
                                + "00103d2d310104000000000000000500000000000000000000000000feff0000000000000000"
                                + "000000000000000000000000",
                        "Buyer sends 1b0100001013000010c800000000000000",
                        "Buyer gets " + "1a010004001300"
                                + "001039000000c8000000000000000400000000000000000000000000feff0000000000000000"
                                + "000000000000000000000000",
                        "Buyer gets " + "81010003000400"
                                + "1300001039000000c8000000000000000400000000000000000000000000feff000000000000"
                                + "0000000000000000000000000000",
                        "Seller gets " + "1b010004001300"
                                + "001039000000c8000000000000000400000000000000000000000000feff0000000000000000"
                                + "000000000000000000000000",
                        "Seller sends 1c01000000",
                        "Buyer gets 6279000000010000000c000000530065006c006c00650072000000",
                        "Buyer gets 82",
                        "Buyer sends 1b01000010130000100100000000000000",
                        "Buyer gets 627a00000000000000",
                        "Buyer sends 1c01000000",
                        "Buyer gets the whole inventory",
                        "Seller gets the whole inventory",
                        "Seller gets 1c01000000",
                        "Buyer gets 1c01000000",
                        "Buyer gets 627b00000000000000",
                        "Seller gets 627b00000000000000");
    }

    @Test
    void exchange_shouldShowBothClientsTheRecordedBytes_whenOneCancels() {
        seller.sends("1a" + "02000010");
        buyer.sends(ACCEPT);
        buyer.sends(CANCEL);

        assertThat(transcript)
                .containsExactly(
                        "Seller sends 1a02000010",
                        "Buyer gets 7001000010",
                        "Seller gets 6276000000010000000c000000420075007900650072000000",
                        "Buyer sends 5501000000",
                        "Seller gets 6278000000010000000c000000420075007900650072000000",
                        "Seller gets " + "14020000100200"
                                + "110000103c2d3101000000000100000000000000050000000000000000000000000000000000"
                                + "fffffffff1d8fffffeff0000000000000000000000000000000000000000120000103d2d3101"
                                + "000000000a00000000000000050000000000000000000000000000000000fffffffff1d8ffff"
                                + "feff0000000000000000000000000000000000000000",
                        "Buyer gets 6278000000010000000c000000530065006c006c00650072000000",
                        "Buyer gets " + "14010000100100"
                                + "130000103900000000000000f401000000000000040000000000000000000000000000000000"
                                + "fffffffff1d8fffffeff0000000000000000000000000000000000000000",
                        "Buyer sends 1c00000000",
                        "Seller gets 1c00000000",
                        "Buyer gets 1c00000000",
                        "Buyer gets 627c000000010000000c000000420075007900650072000000",
                        "Seller gets 627c000000010000000c000000420075007900650072000000");
    }

    @Test
    void exchange_shouldShowBothClientsTheRecordedBytes_whenTheRequestIsDenied() {
        seller.sends("1a" + "02000010");
        buyer.sends(DENY);

        assertThat(transcript)
                .containsExactly(
                        "Seller sends 1a02000010",
                        "Buyer gets 7001000010",
                        "Seller gets 6276000000010000000c000000420075007900650072000000",
                        "Buyer sends 5500000000",
                        "Seller gets 6277000000010000000c000000420075007900650072000000");
    }
}
