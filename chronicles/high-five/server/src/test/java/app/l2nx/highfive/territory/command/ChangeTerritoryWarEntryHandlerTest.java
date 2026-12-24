/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.territory.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.TerritoryWarManager.Territory;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.territory.view.TerritoryWarShown;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(ClockBridgeExtension.class)
@ResourceLock(ClockBridgeExtension.LOCK)
class ChangeTerritoryWarEntryHandlerTest {
    private static final int CASTLE = 3;
    private static final int TERRITORY = 83;
    private static final int PLAYER = 7;

    private final Player player = mock(Player.class);
    private final Clan clan = mock(Clan.class);
    private final TerritoryWarManager war = mock(TerritoryWarManager.class);
    private final Territory territory = mock(Territory.class);
    private final Npc captain = mock(Npc.class);

    @BeforeEach
    void aCaptainTakesClansAndMercenaries() {
        final GameClient client = mock(GameClient.class);
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(player.getClient()).thenReturn(client);
        when(player.getObjectId()).thenReturn(PLAYER);
        when(player.getClan()).thenReturn(clan);
        when(player.hasAccess(ClanAccess.CASTLE_SIEGE)).thenReturn(true);
        when(player.getLevel()).thenReturn(40);
        when(player.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
        when(war.getTerritory(CASTLE)).thenReturn(territory);
        when(war.getRegisteredClans(CASTLE)).thenReturn(List.of());
        when(war.getRegisteredMercenaries(CASTLE)).thenReturn(List.of());
        when(war.getAllTerritories()).thenReturn(List.of());
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(CASTLE);
        when(captain.getCastle()).thenReturn(castle);
    }

    private void change(boolean ofClan, boolean joins) {
        try (MockedStatic<TerritoryWarManager> wars = mockStatic(TerritoryWarManager.class);
                MockedStatic<NpcServices> services = mockStatic(NpcServices.class)) {
            wars.when(TerritoryWarManager::getInstance).thenReturn(war);
            services.when(() -> NpcServices.admits(eq(player), eq(NpcService.TERRITORY_WAR_REGISTRATION), any()))
                    .thenAnswer(call -> call.<Predicate<Npc>>getArgument(2).test(captain));
            new ChangeTerritoryWarEntryHandler().handle(player, new ChangeTerritoryWarEntry(TERRITORY, ofClan, joins));
        }
    }

    @Test
    void handle_shouldRegisterTheClanOrThePlayer_andShowTheWindow() {
        change(true, true);
        verify(war).registerClan(CASTLE, clan);
        change(false, true);
        verify(war).registerMerc(CASTLE, player);
        change(true, false);
        verify(war).removeClan(CASTLE, clan);
        change(false, false);
        verify(war).removeMerc(CASTLE, player);

        verify(player, times(4)).tell(any(TerritoryWarShown.class));
    }

    /** @param told {@code null} for a client that sends what the window does not offer */
    private static Arguments refusal(
            String name, boolean ofClan, MessageKey told, Consumer<ChangeTerritoryWarEntryHandlerTest> given) {
        return Arguments.of(name, ofClan, told, given);
    }

    private static Stream<Arguments> refusals() {
        return Stream.of(
                refusal(
                        "of another castle",
                        true,
                        null,
                        test -> when(test.captain.getCastle().getResidenceId()).thenReturn(CASTLE + 1)),
                refusal(
                        "too late",
                        true,
                        MessageKey
                                .IT_IS_NOT_A_TERRITORY_WAR_REGISTRATION_PERIOD_SO_A_REQUEST_CANNOT_BE_MADE_AT_THIS_TIME,
                        test -> when(test.war.isRegistrationOver()).thenReturn(true)),
                refusal(
                        "the owner",
                        true,
                        MessageKey
                                .THE_CLAN_WHO_OWNS_THE_TERRITORY_CANNOT_PARTICIPATE_IN_THE_TERRITORY_WAR_AS_MERCENARIES,
                        test -> when(test.territory.getOwnerClan()).thenReturn(test.clan)),
                refusal(
                        "one of the owner",
                        false,
                        MessageKey
                                .THE_CLAN_WHO_OWNS_THE_TERRITORY_CANNOT_PARTICIPATE_IN_THE_TERRITORY_WAR_AS_MERCENARIES,
                        test -> when(test.territory.getOwnerClan()).thenReturn(test.clan)),
                refusal(
                        "without the right",
                        true,
                        MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT,
                        test -> when(test.player.hasAccess(any())).thenReturn(false)),
                refusal(
                        "a clan that dissolves",
                        true,
                        MessageKey
                                .YOUR_CLAN_MAY_NOT_REGISTER_TO_PARTICIPATE_IN_A_SIEGE_WHILE_UNDER_A_GRACE_PERIOD_OF_THE_CLAN_S_DISSOLUTION,
                        test -> when(test.clan.getDissolvingExpiryTime()).thenReturn(Long.MAX_VALUE)),
                refusal(
                        "a clan of another territory",
                        true,
                        MessageKey.YOU_VE_ALREADY_REQUESTED_A_TERRITORY_WAR_IN_ANOTHER_TERRITORY_ELSEWHERE,
                        test -> when(test.war.checkIsRegistered(-1, test.clan)).thenReturn(true)),
                refusal(
                        "one of a clan that fights",
                        false,
                        MessageKey.YOU_VE_ALREADY_REQUESTED_A_TERRITORY_WAR_IN_ANOTHER_TERRITORY_ELSEWHERE,
                        test -> when(test.war.checkIsRegistered(-1, test.clan)).thenReturn(true)),
                refusal(
                        "a mercenary of another territory",
                        false,
                        MessageKey.YOU_VE_ALREADY_REQUESTED_A_TERRITORY_WAR_IN_ANOTHER_TERRITORY_ELSEWHERE,
                        test -> when(test.war.checkIsRegistered(-1, PLAYER)).thenReturn(true)),
                refusal(
                        "level 39",
                        false,
                        null,
                        test -> when(test.player.getLevel()).thenReturn(39)),
                refusal(
                        "before the second class",
                        false,
                        null,
                        test -> when(test.player.getPlayerClass()).thenReturn(PlayerClass.WARRIOR)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusals")
    void handle_shouldRegisterNobody_andSayWhy(
            String name, boolean ofClan, MessageKey told, Consumer<ChangeTerritoryWarEntryHandlerTest> given) {
        given.accept(this);

        change(ofClan, true);

        verifyNothingChanged();
        if (told == null) {
            verify(player, never()).tell(any(MessageKey.class));
        } else {
            verify(player).tell(told);
        }
    }

    @Test
    void handle_shouldRegisterNobody_whoAsksTooFast() {
        when(player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION))
                .thenReturn(false);

        change(true, true);

        verifyNothingChanged();
        verify(player).tell(ServerText.DOING_THAT_TOO_FAST);
    }

    private void verifyNothingChanged() {
        verify(war, never()).registerClan(anyInt(), any());
        verify(war, never()).registerMerc(anyInt(), any());
        verify(player, never()).tell(any(TerritoryWarShown.class));
    }

    /** What keeps a clan from entering must not keep it in. */
    @Test
    void handle_shouldLetAClanLeave_thatDissolves() {
        when(clan.getDissolvingExpiryTime()).thenReturn(Long.MAX_VALUE);
        when(war.checkIsRegistered(-1, clan)).thenReturn(true);

        change(true, false);

        verify(war).removeClan(CASTLE, clan);
    }

    @Test
    void handle_shouldRegisterAMercenaryWithoutAClan() {
        when(player.getClan()).thenReturn(null);

        change(false, true);

        verify(war).registerMerc(CASTLE, player);
        verify(player, never()).tell(any(MessageKey.class));
    }
}
