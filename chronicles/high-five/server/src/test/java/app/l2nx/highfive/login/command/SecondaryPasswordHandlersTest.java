/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.login.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.highfive.data.xml.SecondaryAuthData;
import app.l2nx.highfive.login.view.SecondaryPasswordAsked;
import app.l2nx.highfive.login.view.SecondaryPasswordAsked.Need;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.security.SecondaryPasswordAuth;
import app.l2nx.highfive.session.GameContexts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class SecondaryPasswordHandlersTest {
    private static final String CURRENT = "864209";
    private static final String NEXT = "975310";

    private final RecordingPort port = new RecordingPort();
    private final GameClient client = mock(GameClient.class);
    private final SecondaryPasswordAuth auth = mock(SecondaryPasswordAuth.class);
    private final SecondaryAuthData settings = mock(SecondaryAuthData.class);
    private final MockedStatic<SecondaryAuthData> data = mockStatic(SecondaryAuthData.class);

    @BeforeEach
    void theSecondPasswordIsOn() {
        data.when(SecondaryAuthData::getInstance).thenReturn(settings);
        when(settings.isEnabled()).thenReturn(true);
        when(client.getSecondaryAuth()).thenReturn(auth);
        when(client.port()).thenReturn(port);
    }

    @AfterEach
    void closeData() {
        data.close();
    }

    @Test
    void context_shouldBeTheLobby() {
        assertThat(new AskSecondaryPasswordHandler().context()).isSameAs(GameContexts.LOBBY);
        assertThat(new EnterSecondaryPasswordHandler().context()).isSameAs(GameContexts.LOBBY);
        assertThat(new SetSecondaryPasswordHandler().context()).isSameAs(GameContexts.LOBBY);
    }

    @Test
    void ask_shouldSayThatNothingIsNeeded_whenItIsOffOrEntered() {
        when(auth.isAuthed()).thenReturn(true);
        new AskSecondaryPasswordHandler().handle(client, AskSecondaryPassword.INSTANCE);
        when(settings.isEnabled()).thenReturn(false);
        new AskSecondaryPasswordHandler().handle(client, AskSecondaryPassword.INSTANCE);

        assertThat(port.events())
                .containsExactly(new SecondaryPasswordAsked(Need.NOTHING), new SecondaryPasswordAsked(Need.NOTHING));
    }

    @Test
    void ask_shouldOpenTheWindow_whenItIsOwed() {
        new AskSecondaryPasswordHandler().handle(client, AskSecondaryPassword.INSTANCE);

        verify(auth).openDialog();
        assertThat(port.events()).isEmpty();
    }

    @Test
    void set_shouldSaveTheFirst_andChangeALaterOne() {
        new SetSecondaryPasswordHandler().handle(client, new SetSecondaryPassword(null, NEXT));
        verify(auth).savePassword(NEXT);
        when(auth.passwordExist()).thenReturn(true);
        new SetSecondaryPasswordHandler().handle(client, new SetSecondaryPassword(CURRENT, NEXT));
        verify(auth).changePassword(CURRENT, NEXT);
    }

    /** Else a stolen account would get a new second password without the old one. */
    @Test
    void set_shouldSaveNoFirst_overOneThatIsThere() {
        when(auth.passwordExist()).thenReturn(true);

        new SetSecondaryPasswordHandler().handle(client, new SetSecondaryPassword(null, NEXT));

        verify(auth).passwordExist();
        verifyNoMoreInteractions(auth);
    }

    @Test
    void every_shouldCheckAndSaveNothing_whileItIsOff() {
        when(settings.isEnabled()).thenReturn(false);

        new EnterSecondaryPasswordHandler().handle(client, new EnterSecondaryPassword(CURRENT));
        new SetSecondaryPasswordHandler().handle(client, new SetSecondaryPassword(null, NEXT));

        verifyNoInteractions(auth);
    }

    @Test
    void toString_shouldNotShowThePassword() {
        assertThat(new EnterSecondaryPassword(CURRENT).toString()).doesNotContain(CURRENT);
        assertThat(new SetSecondaryPassword(CURRENT, NEXT).toString()).doesNotContain(CURRENT, NEXT);
    }
}
