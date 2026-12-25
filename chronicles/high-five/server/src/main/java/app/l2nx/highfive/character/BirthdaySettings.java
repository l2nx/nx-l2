/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The mail a character gets on the day it was made, each year.
 *
 * @param gift the id of the item in it
 * @param subject of the mail
 * @param text of the mail; $c1 stands for the name of the character and $s1 for its age
 */
@Validated
@ConfigurationProperties("l2nx.birthday")
public record BirthdaySettings(
        @DefaultValue("22187") @Positive int gift,
        @DefaultValue("Happy Birthday!") @NotBlank String subject,

        @DefaultValue("Hello Adventurer!! Seeing as you're one year older now, I thought I would send you some "
                + "birthday cheer :) Please find your birthday pack attached. May these gifts bring you joy "
                + "and happiness on this very special day.\n\nSincerely, Alegria")
        @NotNull
        String text) {}
