/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.pet;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.pet.PetRepository;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

// A start of the ground in another test deletes the rows of dropped items.
@ResourceLock("ground_items")
class PetRepositoryTest extends RepositoryTest {
    private static final AtomicInteger TEMPLATES = new AtomicInteger(200_000);

    private final PetRepository repository = new PetRepository(JDBC, registry);

    @Nested
    class FindRestorable {
        @Test
        void findRestorable_shouldReturnControlItemByOwner_whenRestoreOnLogin() {
            final UUID owner = insertCharacter();
            final UUID resting = insertCharacter();
            final UUID restorable = insertPet(owner, TEMPLATES.incrementAndGet(), null, true);
            insertPet(resting, TEMPLATES.incrementAndGet(), null, false);

            assertThat(repository.findRestorable())
                    .containsEntry(registry.handleOf(owner), registry.handleOf(restorable))
                    .doesNotContainKey(registry.handleOf(resting));
        }

        @Test
        void findRestorable_shouldSkipAControlItemNoCharacterHolds() {
            final UUID master = insertCharacter();
            final UUID inClanWarehouse = insertPet(master, TEMPLATES.incrementAndGet(), null, true);
            storeInClanWarehouse(inClanWarehouse);
            final UUID onTheGround = insertPet(master, TEMPLATES.incrementAndGet(), null, true);
            JDBC.sql("UPDATE items SET owner_id = NULL, location = 'VOID', location_slot = NULL WHERE id = ?")
                    .param(onTheGround)
                    .update();

            assertThat(repository.findRestorable().values())
                    .doesNotContain(registry.handleOf(inClanWarehouse), registry.handleOf(onTheGround));
        }
    }

    @Nested
    class MasterDeletion {
        @Test
        void delete_shouldKeepThePet_whenItsControlItemIsHeldElsewhere() {
            final UUID master = insertCharacter();
            final UUID control = insertPet(master, TEMPLATES.incrementAndGet(), "Rex", false);
            storeInClanWarehouse(control);

            JDBC.sql("DELETE FROM characters WHERE id = ?").param(master).update();

            assertThat(JDBC.sql("SELECT count(*) FROM pets WHERE item_id = ?")
                            .param(control)
                            .query(Integer.class)
                            .single())
                    .isEqualTo(1);
        }
    }

    @Nested
    class NameExists {
        @Test
        void nameExists_shouldMatchIgnoringCase_whenSameControlItemTemplate() {
            final int template = TEMPLATES.incrementAndGet();
            insertPet(insertCharacter(), template, "Fluffy", false);

            assertThat(repository.nameExists("FLUFFY", template)).isTrue();
        }

        @Test
        void nameExists_shouldBeFalse_whenOtherControlItemTemplate() {
            final int template = TEMPLATES.incrementAndGet();
            insertPet(insertCharacter(), template, "Spot", false);

            assertThat(repository.nameExists("Spot", TEMPLATES.incrementAndGet()))
                    .isFalse();
        }
    }

    private UUID insertPet(UUID owner, int controlItemTemplate, String name, boolean restore) {
        final UUID control = insertItem(owner, controlItemTemplate, 1);
        JDBC.sql("""
            INSERT INTO pets (item_id, name, pet_level, current_hp, current_mp, exp, sp, fed, restore_on_login)
            VALUES (?, ?, 1, 100, 50, 0, 0, 30, ?)\
            """).params(control, name, restore).update();
        return control;
    }

    private static void storeInClanWarehouse(UUID itemId) {
        JDBC.sql("UPDATE items SET owner_id = ?, location = 'CLANWH', location_slot = NULL WHERE id = ?")
                .params(EntityIds.next(), itemId)
                .update();
    }
}
