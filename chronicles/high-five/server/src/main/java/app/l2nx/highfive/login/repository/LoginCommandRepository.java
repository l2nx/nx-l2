/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.login.repository;

import app.l2nx.highfive.login.LoginCommand;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface LoginCommandRepository extends ListCrudRepository<LoginCommand, Long> {
    @Override
    @Query("SELECT * FROM login_commands ORDER BY seq")
    List<LoginCommand> findAll();

    @Modifying
    @Query("DELETE FROM login_commands WHERE command_id = :commandId")
    void deleteByCommandId(UUID commandId);
}
