/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.Hex;
import app.l2nx.highfive.network.protocol.Weapons;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;

/** What a client of this protocol gets for an event. */
public final class P267Frames {
    private static final P267Mappers MAPPERS = new P267Mappers(
            List.of(),
            List.of(
                    new AdminMappers(),
                    new ChannelRoomMappers(),
                    new CharacterMappers(),
                    new CombatMappers(),
                    new FriendMappers(),
                    new HennaMappers(),
                    new InventoryMappers(Weapons.ONE),
                    new WarehouseMappers(Weapons.ONE),
                    new DuelMappers(),
                    new HtmlMappers(),
                    new MessageMappers(mock(MessageShownMapper.class), null),
                    new ShopMappers(Weapons.ONE),
                    new QuestMappers(),
                    new ReplicationMappers(),
                    new ManorMappers(),
                    new AccountMappers(),
                    new MallMappers(Weapons.ONE),
                    new MinigameMappers(),
                    new OlympiadMappers(),
                    new RecordMappers(),
                    new SecondaryPasswordMappers(),
                    new ShortcutMappers(),
                    new SiegeMappers(),
                    new TerritoryMappers(),
                    new SkillMappers()));

    private P267Frames() {}

    public static String of(ViewEvent event) {
        return Hex.of(MAPPERS.serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT));
    }
}
