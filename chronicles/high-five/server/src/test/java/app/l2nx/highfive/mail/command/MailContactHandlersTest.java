/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mail.ContactList;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.mail.view.MailContactAdded;
import app.l2nx.highfive.mail.view.MailContactsShown;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

class MailContactHandlersTest {
    private final Player player = mock(Player.class);
    private final ContactList contacts = mock(ContactList.class);
    private final MockedStatic<ContactList> books = mockStatic(ContactList.class);
    private final WorldMail mail = mock(WorldMail.class);

    @BeforeEach
    void aPlayerWithContacts() {
        when(mail.enabled()).thenReturn(true);
        books.when(() -> ContactList.of(player)).thenReturn(contacts);
    }

    @AfterEach
    void closeBooks() {
        books.close();
    }

    private void withMail(Runnable handled) {
        try (MockedStatic<WorldMail> holder = mockStatic(WorldMail.class)) {
            holder.when(WorldMail::getInstance).thenReturn(mail);
            handled.run();
        }
    }

    private void askForAll() {
        withMail(() -> {
            new AddMailContactHandler().handle(player, new AddMailContact("Al"));
            new RemoveMailContactHandler().handle(player, new RemoveMailContact("Bo"));
            new ShowMailContactsHandler().handle(player, ShowMailContacts.INSTANCE);
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void add_shouldTellWhetherTheNameIsTaken(boolean added) {
        when(contacts.add("Al")).thenReturn(added);

        withMail(() -> new AddMailContactHandler().handle(player, new AddMailContact("Al")));

        verify(player).tell(new MailContactAdded("Al", added));
    }

    @Test
    void removeAndShow_shouldWorkOnTheBookOfThePlayer() {
        when(contacts.getAllContacts()).thenReturn(List.of("Al"));

        askForAll();

        verify(contacts).remove("Bo");
        verify(player).tell(new MailContactsShown(List.of("Al")));
    }

    @Test
    void every_shouldDoNothing_withoutMail() {
        when(mail.enabled()).thenReturn(false);

        askForAll();

        verifyNoInteractions(contacts);
        verify(player, never()).tell(any(ViewEvent.class));
    }
}
