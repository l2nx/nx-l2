/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script.repository;

import app.l2nx.highfive.script.model.ScriptValueName;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

@Table("server_script_values")
@Builder(toBuilder = true)
public record ServerScriptValue(@Id @Embedded.Nullable Key id, long value) {
    @Builder(toBuilder = true)
    public record Key(String script, String name) {}

    public static ServerScriptValue of(ScriptValueName name, long value) {
        return new ServerScriptValue(new Key(name.script(), name.name()), value);
    }

    public ScriptValueName name() {
        return new ScriptValueName(id.script, id.name);
    }
}
