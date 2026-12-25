/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The editor of the geodata for game masters.
 *
 * @param folder where the commands of a game master save changed geodata, below the datapack
 */
@ConfigurationProperties("l2nx.geo.editor")
public record GeoEditorSettings(@DefaultValue("./saves/") String folder) {}
