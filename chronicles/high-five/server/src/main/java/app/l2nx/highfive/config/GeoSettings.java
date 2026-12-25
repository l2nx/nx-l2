/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import app.l2nx.engine.geo.classic.ClassicGeoSettings;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.nio.file.Path;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The ground the world stands on. Read once, when the world loads.
 *
 * @param folder of the geodata, below the datapack
 * @param pathfinding whether a way around an obstacle is searched
 * @param searchAreas sides of the squares a way is searched in, in cells; one that needs a larger square is not found
 * @param diagonalSteps ways look better and cost more
 * @param straighteningPasses at most so many over a way that is found
 */
@Validated
@ConfigurationProperties("l2nx.geo")
public record GeoSettings(
        @DefaultValue("./data/geodata/") @NotBlank String folder,
        @DefaultValue("true") boolean pathfinding,

        @DefaultValue({"100", "128", "192", "256", "320", "384", "500"}) @NotEmpty
        List<@Positive Integer> searchAreas,

        @DefaultValue Weights weights,
        @DefaultValue("false") boolean diagonalSteps,
        @DefaultValue("3") @PositiveOrZero int straighteningPasses) {
    /**
     * What a step costs. The search takes the cheapest way.
     *
     * @param open on open ground
     * @param nearWall next to a wall
     * @param obstructed onto an obstacle
     * @param diagonal diagonally on open ground
     */
    public record Weights(
            @DefaultValue("0.5") @Positive float open,
            @DefaultValue("2") @Positive float nearWall,
            @DefaultValue("3") @Positive float obstructed,
            @DefaultValue("0.707") @Positive float diagonal) {}

    public Path in(Path datapack) {
        return datapack.resolve(folder);
    }

    public ClassicGeoSettings ofTheEngine() {
        return ClassicGeoSettings.builder()
                .pathfinding(pathfinding)
                .pathBufferSizes(searchAreas)
                .lowWeight(weights.open())
                .mediumWeight(weights.nearWall())
                .highWeight(weights.obstructed())
                .diagonalWeight(weights.diagonal())
                .advancedDiagonalStrategy(diagonalSteps)
                .maxPostfilterPasses(straighteningPasses)
                .build();
    }
}
