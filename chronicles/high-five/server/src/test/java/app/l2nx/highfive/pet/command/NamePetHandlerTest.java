/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.sql.PetNameTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NamePetHandlerTest {
    private final PetNameTable names = mock(PetNameTable.class);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final Player player = mock(Player.class);
    private final Pet pet = mock(Pet.class);

    @BeforeEach
    void aPetWithoutAName() {
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(PacketLimit.COSTLY_READ)).thenReturn(true);
        when(player.getClient()).thenReturn(client);
        when(player.hasPet()).thenReturn(true);
        when(player.getSummon()).thenReturn(pet);
        when(pet.asPet()).thenReturn(pet);
        when(pet.getTemplate()).thenReturn(mock(NpcTemplate.class));
        when(names.isValidPetName(anyString()))
                .thenAnswer(call -> !call.getArgument(0, String.class).contains("!"));
        answer(false, () -> {});
    }

    private void answer(boolean taken, Runnable meanwhile) {
        doAnswer(call -> {
                    meanwhile.run();
                    call.<Consumer<Boolean>>getArgument(2).accept(taken);
                    return null;
                })
                .when(names)
                .checkPetName(anyString(), anyInt(), any());
    }

    private void name(String name) {
        new NamePetHandler(names).handle(player, new NamePet(name));
    }

    @Test
    void handle_shouldNameAndSaveThePet() {
        name("Fluffy");

        verify(pet).setName("Fluffy");
        verify(pet).storeMe();
        verify(pet).updateAndBroadcastStatus();
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "'', YOUR_PET_S_NAME_CAN_BE_UP_TO_8_CHARACTERS_IN_LENGTH",
        "Fluffy123, YOUR_PET_S_NAME_CAN_BE_UP_TO_8_CHARACTERS_IN_LENGTH",
        "Flu ffy, THERE_IS_A_SPACE_IN_THE_NAME",
        "Fluffy!, AN_INVALID_CHARACTER_IS_INCLUDED_IN_THE_PET_S_NAME"
    })
    void handle_shouldSayWhatIsWrongWithTheName(String name, MessageKey reason) {
        name(name);

        verify(player).tell(reason);
        verify(names, never()).checkPetName(any(), anyInt(), any());
    }

    @Test
    void handle_shouldRefuse_whenAnotherPetHasTheName() {
        answer(true, () -> {});

        name("Fluffy");

        verify(player).tell(MessageKey.THIS_IS_ALREADY_IN_USE_BY_ANOTHER_PET);
        verify(pet, never()).setName(any());
    }

    @Test
    void handle_shouldRefuse_whenThePetHasAName() {
        when(pet.getName()).thenReturn("Rex");

        name("Fluffy");

        verify(player).tell(MessageKey.YOU_CANNOT_SET_THE_NAME_OF_THE_PET);
        verify(names, never()).checkPetName(eq("Fluffy"), anyInt(), any());
    }

    @Test
    void handle_shouldNameNobody_whenThePetIsGoneOnceTheAnswerComes() {
        answer(false, () -> when(player.getSummon()).thenReturn(null));

        name("Fluffy");

        verify(pet, never()).setName(any());
    }

    @Test
    void handle_shouldAskNothing_whenThePlayerAsksTooOften() {
        when(limits.admits(PacketLimit.COSTLY_READ)).thenReturn(false);

        name("Fluffy");

        verify(names, never()).checkPetName(any(), anyInt(), any());
    }
}
