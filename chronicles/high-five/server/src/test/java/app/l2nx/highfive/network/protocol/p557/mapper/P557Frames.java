/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.Hex;
import app.l2nx.highfive.network.protocol.Weapons;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;

/** What a client of this protocol gets for an event. */
public final class P557Frames {
    private static final P557Mappers MAPPERS = new P557Mappers(
            List.of(new KeyMappingLoadedMapper(), new ManorCastlesListedMapper(), new StartingClassesShownMapper()),
            List.of(
                    new AdminMappers(),
                    new ChannelRoomMappers(),
                    new CharacterMappers(),
                    new CombatMappers(),
                    new FriendMappers(),
                    new HennaMappers(),
                    new InventoryMappers(Weapons.ONE, new P557Items(Weapons.ONE)),
                    new WarehouseMappers(new P557Items(Weapons.ONE)),
                    new DuelMappers(),
                    new HtmlMappers(),
                    new MessageMappers(mock(MessageShownMapper.class)),
                    new ShopMappers(new P557Items(Weapons.ONE)),
                    new QuestMappers(),
                    new ReplicationMappers(),
                    new ManorMappers(new P557Items(Weapons.ONE)),
                    new AccountMappers(),
                    new MallMappers(new P557Items(Weapons.ONE)),
                    new MinigameMappers(),
                    new OlympiadMappers(),
                    new RecordMappers(),
                    new SecondaryPasswordMappers(),
                    new SiegeMappers(),
                    new TerritoryMappers(),
                    new SkillMappers(null)));

    private P557Frames() {}

    public static String of(ViewEvent event) {
        return Hex.of(MAPPERS.serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT));
    }
}
