/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.holders.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.social.model.CharacterContact;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ContactListTest {
    private static final int OWNER_ID = 268_100_001;
    private static final Map<UUID, String> STORED = stored("Charlie", "Alice", "Bob");

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final Player player = mock(Player.class);
    private final CharInfoTable names = mock(CharInfoTable.class);
    private final UUID daveId = EntityIds.next();
    private MockedStatic<CharInfoTable> namesInstance;

    @BeforeEach
    void bindManagers() {
        new IdManager(registry);
        namesInstance = mockStatic(CharInfoTable.class);
        namesInstance.when(CharInfoTable::getInstance).thenReturn(names);
        when(player.getObjectId()).thenReturn(OWNER_ID);
        when(player.getName()).thenReturn("Owner");
        when(names.getIdByName("Dave")).thenReturn(registry.handleOf(daveId));
    }

    @AfterEach
    void unbindManagers() {
        namesInstance.close();
    }

    private static Map<UUID, String> stored(String... names) {
        final Map<UUID, String> contacts = new LinkedHashMap<>();
        for (String name : names) {
            contacts.put(EntityIds.next(), name);
        }
        return contacts;
    }

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<ContactList> call) {
            final ContactList contacts = WorldLoopExtension.callInPass(() -> new ContactList(player));

            assertThatThrownBy(() -> call.accept(contacts))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<ContactList>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("getAllContacts", ContactList::getAllContacts),
                    Named.of("restore", contacts -> contacts.restore(Map.of())),
                    Named.of("add", contacts -> contacts.add("Dave")),
                    Named.of("remove", contacts -> contacts.remove("Alice")));
        }
    }

    @Nested
    class Snapshots {
        @Test
        void getAllContacts_shouldBeReadOnly() {
            final List<String> actual = WorldLoopExtension.callInPass(() -> new ContactList(player).getAllContacts());

            assertThatThrownBy(actual::clear).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void getAllContacts_shouldKeepTheStoredOrderThenAddedNames() {
            final List<String> actual = WorldLoopExtension.callInPass(() -> {
                final ContactList contacts = new ContactList(player);
                contacts.restore(STORED);
                contacts.add("Dave");
                return contacts.getAllContacts();
            });

            assertThat(actual).containsExactly("Charlie", "Alice", "Bob", "Dave");
        }
    }

    @Nested
    class Restore {
        @Test
        void restore_shouldKeepTheStoredOrder_withoutTheOwnersName() {
            final List<String> actual = WorldLoopExtension.callInPass(() -> {
                final ContactList contacts = new ContactList(player);
                contacts.restore(stored("Bob", "Owner", "Alice"));
                return contacts.getAllContacts();
            });

            assertThat(actual).containsExactly("Bob", "Alice");
        }

        @Test
        void restore_shouldReplaceTheContacts() {
            final List<String> actual = WorldLoopExtension.callInPass(() -> {
                final ContactList contacts = new ContactList(player);
                contacts.restore(STORED);
                contacts.restore(stored("Bob"));
                return contacts.getAllContacts();
            });

            assertThat(actual).containsExactly("Bob");
        }
    }

    @Nested
    class Add {
        @Test
        void add_shouldRefuse_whenTheNameDiffersOnlyInCase() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final ContactList contacts = new ContactList(player);
                contacts.restore(STORED);
                return contacts.add("ALICE");
            });

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class Rows {
        @Test
        void rows_shouldCarryTheStoredAndTheAddedContacts_withoutTheRemovedOne() {
            final UUID characterId = EntityIds.next();

            final List<CharacterContact> actual = WorldLoopExtension.callInPass(() -> {
                final ContactList contacts = new ContactList(player);
                contacts.restore(STORED);
                contacts.add("Dave");
                contacts.remove("Alice");
                return contacts.rows(characterId);
            });

            assertThat(actual)
                    .extracting(row -> row.id().contactCharacterId())
                    .containsExactly(idOf("Charlie"), idOf("Bob"), daveId);
        }

        private UUID idOf(String name) {
            return STORED.entrySet().stream()
                    .filter(contact -> contact.getValue().equals(name))
                    .findFirst()
                    .orElseThrow()
                    .getKey();
        }
    }
}
