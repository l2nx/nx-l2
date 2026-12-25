/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.mechanics.skill;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.StoredEffectRows;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import app.l2nx.highfive.repository.character.model.SkillRestoreType;
import app.l2nx.highfive.skill.Cooldown;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.skill.EffectSettings;
import app.l2nx.highfive.skill.SkillCooldown;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The effects and the cooldowns of a character as they are stored, for each of its classes. */
public final class SkillSaves {
    private static final ComponentKey<Waiting> KEY = ComponentKey.of(Waiting.class);

    private SkillSaves() {}

    /**
     * By class index: one not in play keeps the saves it left with, the one in play its stored ones until its effects
     * are restored.
     */
    private record Waiting(Map<Integer, List<CharacterSkillSave>> byClass) {}

    private static Map<Integer, List<CharacterSkillSave>> waiting(Player player) {
        if (KEY.get(player) == null) {
            KEY.attach(player, new Waiting(new HashMap<>()));
        }
        return KEY.require(player).byClass();
    }

    /** @param savedAt the save time of the character row, which the saves of the class that was in play are read against */
    public static void load(Player player, Map<Integer, List<CharacterSkillSave>> stored, Long savedAt) {
        stored.forEach((classIndex, saves) -> waiting(player).put(classIndex, frozen(saves, savedAt)));
    }

    /** The saves of every class: what waits, and the live ones of the class in play. */
    public static List<CharacterSkillSave> rows(Player player, long now) {
        final List<CharacterSkillSave> rows = new ArrayList<>();
        waiting(player).values().forEach(rows::addAll);
        if (isLive(player)) {
            rows.addAll(live(player, true, now));
        }
        return rows;
    }

    /** Whether {@link #rows} holds an effect of the class in play, without building the rows. */
    public static boolean storesLiveEffects(Player player, long now) {
        return isLive(player)
                && player.getEffectList().getEffects().stream().anyMatch(info -> storedEffect(info, now) != null);
    }

    /**
     * Drops the saves of the skill from every class whose saves still wait: the classes not in play, and the one in play
     * before the world entry applied them.
     */
    public static void dropWaiting(Player player, int skillId) {
        waiting(player)
                .replaceAll((_, saves) -> saves.stream()
                        .filter(save -> save.id().skillId() != skillId)
                        .toList());
    }

    public static void forgetClass(Player player, int classIndex) {
        waiting(player).remove(classIndex);
    }

    /** Keeps the effects and cooldowns of the class in play for the switch back to it. */
    public static void leave(Player player) {
        final EffectSettings.Kept kept = GameSettings.EFFECTS.get().kept();
        if (kept.afterLogout()) {
            final long now = ClockBridge.gameMillis();
            waiting(player)
                    .put(PlayerClasses.of(player).getIndex(), frozen(live(player, kept.subclassEffects(), now), now));
        }
    }

    /** Applies the saves of the class in play once; from then on its effects and cooldowns are the live ones. */
    public static void restore(Player player) {
        final List<CharacterSkillSave> stored =
                waiting(player).remove(PlayerClasses.of(player).getIndex());
        if (stored != null) {
            apply(player, stored);
        }
    }

    private static boolean isLive(Player player) {
        return GameSettings.EFFECTS.get().kept().afterLogout()
                && !waiting(player).containsKey(PlayerClasses.of(player).getIndex());
    }

    /** @return the state an effect is saved with, {@code null} for one that is not saved */
    private static StoredEffect storedEffect(BuffInfo info, long now) {
        final Skill skill = info.getSkill();

        if (skill.getAbnormalType() == AbnormalType.LIFE_FORCE_OTHERS) {
            return null;
        }
        final EffectSettings.Kept kept = GameSettings.EFFECTS.get().kept();

        // Toggles are skipped, unless they are necessary to be always on.
        if (skill.isToggle() && !kept.toggles()) {
            return null;
        }

        // Dances and songs are not kept in retail.
        if (skill.isDance() && !kept.dances()) {
            return null;
        }

        return info.toStoredEffect(now);
    }

    // The effects of a class not in play keep the game time they stopped at, so they stand still until it is in play.
    private static List<CharacterSkillSave> frozen(List<CharacterSkillSave> saves, Long at) {
        return saves.stream()
                .map(save -> (save.restoreType() == SkillRestoreType.EFFECT) && (save.frozenAtGameMs() == null)
                        ? save.toBuilder().frozenAtGameMs(at).build()
                        : save)
                .toList();
    }

    private static List<CharacterSkillSave> live(Player player, boolean storeEffects, long now) {
        final List<CharacterSkillSave> saves = new ArrayList<>();
        final List<Integer> storedSkills = new ArrayList<>();

        if (storeEffects) {
            for (BuffInfo info : player.getEffectList().getEffects()) {
                final StoredEffect stored = storedEffect(info, now);
                if (stored == null) {
                    continue;
                }

                final Skill skill = info.getSkill();
                if (storedSkills.contains(skill.getReuseHashCode())) {
                    continue;
                }

                storedSkills.add(skill.getReuseHashCode());

                final Cooldown cooldown = Cooldowns.of(player, skill);
                final boolean running = (cooldown != null) && cooldown.isRunningAt(now);
                saves.add(CharacterSkillSave.builder()
                        .id(CharacterSkillSave.Key.builder()
                                .characterId(player.getCharacterId())
                                .classIndex(PlayerClasses.of(player).getIndex())
                                .skillId(skill.getId())
                                .skillLevel(skill.getLevel())
                                .build())
                        .buffOrder(saves.size() + 1)
                        .restoreType(SkillRestoreType.EFFECT)
                        .endsAtGameMs(StoredEffectRows.endsAt(stored, now))
                        .tickOriginGameMs(StoredEffectRows.tickOrigin(stored, now))
                        .reuseDelayMs(running ? cooldown.wholeMillis() : 0)
                        .reuseEndsAt(running ? cooldown.endsAt() : null)
                        .build());
            }
        }

        for (SkillCooldown cooldown : Cooldowns.ofSkills(player, now)) {
            if (storedSkills.contains(cooldown.reuseHash())) {
                continue;
            }

            saves.add(CharacterSkillSave.builder()
                    .id(CharacterSkillSave.Key.builder()
                            .characterId(player.getCharacterId())
                            .classIndex(PlayerClasses.of(player).getIndex())
                            .skillId(cooldown.skillId())
                            .skillLevel(cooldown.skillLevel())
                            .build())
                    .buffOrder(saves.size() + 1)
                    .restoreType(SkillRestoreType.REUSE)
                    .reuseDelayMs(cooldown.time().wholeMillis())
                    .reuseEndsAt(cooldown.time().endsAt())
                    .build());
        }

        return saves;
    }

    private static void apply(Player player, List<CharacterSkillSave> stored) {
        final GameClock clock = ClockBridge.clock();
        for (CharacterSkillSave save : stored) {
            final Skill skill = SkillData.getInstance()
                    .getSkill(save.id().skillId(), save.id().skillLevel());
            if (skill == null) {
                continue;
            }

            if (save.reuseEndsAt() != null) {
                final long endsAt = clock.gameMillisAtWall(save.reuseEndsAt().toEpochMilli());
                final long remaining = endsAt - clock.gameMillis();
                if (remaining > 10) {
                    Cooldowns.resume(player, skill, save.reuseDelayMs(), save.reuseEndsAt());
                }
            }

            if (save.restoreType() == SkillRestoreType.REUSE) {
                continue;
            }

            StoredEffectRows.readAnchors(
                            save.endsAtGameMs(),
                            save.tickOriginGameMs(),
                            save.frozenAtGameMs(),
                            player.getObjectId(),
                            save.id().skillId())
                    .ifPresent(effects -> skill.applyStoredEffects(player, effects));
        }
    }
}
