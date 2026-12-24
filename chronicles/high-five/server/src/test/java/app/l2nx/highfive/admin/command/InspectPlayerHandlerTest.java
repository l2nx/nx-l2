/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.admin.command.InspectPlayer.Subject;
import app.l2nx.highfive.character.view.CharacterInspected;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.henna.Hennas;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.warehouse.view.WarehouseInspected;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;

class InspectPlayerHandlerTest {
    private final Player master = mock(Player.class, RETURNS_DEEP_STUBS);
    private final Player al = mock(Player.class, RETURNS_DEEP_STUBS);
    private final List<ViewEvent> told = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void aGameMasterAndAl() {
        when(master.isGM()).thenReturn(true);
        when(master.getAccessLevel().allowAltG()).thenReturn(true);
        doAnswer(call -> told.add(call.getArgument(0))).when(master).tell(any(ViewEvent.class));
        when(al.getName()).thenReturn("Al");
        when(al.getClan()).thenReturn(null);
        when(al.getAllSkills()).thenReturn(List.of());
        when(al.getInventory().getItems()).thenReturn(List.of());
        when(al.getWarehouse().getItems()).thenReturn(List.of());
        final MockedStatic<World> world = mockStatic(World.class);
        statics.add(world);
        world.when(() -> World.getPlayer("Al")).thenReturn(al);
        final Clan clan = mock(Clan.class, RETURNS_DEEP_STUBS);
        when(clan.getLeaderName()).thenReturn("Leader");
        when(clan.getWarehouse().getItems()).thenReturn(List.of());
        final ClanTable clans = mock(ClanTable.class);
        when(clans.getClanByName("Clan")).thenReturn(clan);
        final MockedStatic<ClanTable> table = mockStatic(ClanTable.class);
        statics.add(table);
        table.when(ClanTable::getInstance).thenReturn(clans);
        final Hennas drawn = mock(Hennas.class);
        final MockedStatic<Hennas> hennas = mockStatic(Hennas.class);
        statics.add(hennas);
        hennas.when(Hennas::getInstance).thenReturn(drawn);
        final MockedStatic<QuestLog> quests = mockStatic(QuestLog.class);
        statics.add(quests);
        quests.when(() -> QuestLog.entriesOf(al)).thenReturn(List.of());
        final MockedStatic<CharacterInspected> states = mockStatic(CharacterInspected.class);
        statics.add(states);
        states.when(() -> CharacterInspected.of(al)).thenReturn(new CharacterInspected("Al", null, false, null, null));
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    private void inspect(String name, Subject subject) {
        new InspectPlayerHandler().handle(master, new InspectPlayer(name, subject));
    }

    @ParameterizedTest
    @CsvSource({
        "STATE, CharacterInspected HennasInspected",
        "CLAN,",
        "SKILLS, SkillsInspected",
        "QUESTS, QuestsInspected",
        "INVENTORY, InventoryInspected HennasInspected",
        "WAREHOUSE, WarehouseInspected"
    })
    void handle_shouldShowWhatWasAskedFor(Subject subject, String windows) {
        inspect("Al", subject);

        assertThat(told)
                .extracting(event -> event.getClass().getSimpleName())
                .containsExactly(windows == null ? new String[0] : windows.split(" "));
    }

    @Test
    void handle_shouldShowTheWarehouseOfAClan_underTheNameOfItsLeader() {
        inspect("Clan", Subject.WAREHOUSE);

        assertThat(told).containsExactly(new WarehouseInspected("Leader", 0, List.of()));
    }

    @ParameterizedTest
    @EnumSource(value = Subject.class, mode = EnumSource.Mode.EXCLUDE, names = "WAREHOUSE")
    void handle_shouldShowNothing_ofAClan(Subject subject) {
        inspect("Clan", subject);
        inspect("Nobody", subject);

        assertThat(told).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"false, true", "true, false"})
    void handle_shouldShowNothing_toWhomMayNotLook(boolean gameMaster, boolean allowed) {
        when(master.isGM()).thenReturn(gameMaster);
        when(master.getAccessLevel().allowAltG()).thenReturn(allowed);

        inspect("Al", Subject.INVENTORY);

        assertThat(told).isEmpty();
    }
}
