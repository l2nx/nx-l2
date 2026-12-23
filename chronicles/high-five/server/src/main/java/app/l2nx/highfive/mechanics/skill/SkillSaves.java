/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.StoredEffectRows;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import app.l2nx.highfive.repository.character.model.SkillRestoreType;
import app.l2nx.highfive.skill.Cooldown;
import app.l2nx.highfive.skill.Cooldowns;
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
        return KEY.get(player).byClass();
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

    /** @return what the class in play is left with, {@code null} when the server stores no saves */
    public static List<CharacterSkillSave> ofLeaving(Player player) {
        final long now = ClockBridge.gameMillis();
        return PlayerConfig.STORE_SKILL_COOLTIME
                ? frozen(live(player, PlayerConfig.SUBCLASS_STORE_SKILL_COOLTIME, now), now)
                : null;
    }

    /** Keeps them in memory for the switch back. */
    public static void keep(Player player, int classIndex, List<CharacterSkillSave> saves) {
        if (saves != null) {
            waiting(player).put(classIndex, saves);
        }
    }

    /** Applies the saves of the class in play once; from then on its effects and cooldowns are the live ones. */
    public static void restore(Player player) {
        final List<CharacterSkillSave> stored = waiting(player).remove(player.getClassIndex());
        if (stored != null) {
            apply(player, stored);
        }
    }

    private static boolean isLive(Player player) {
        return PlayerConfig.STORE_SKILL_COOLTIME && !waiting(player).containsKey(player.getClassIndex());
    }

    /** @return the state an effect is saved with, {@code null} for one that is not saved */
    private static StoredEffect storedEffect(BuffInfo info, long now) {
        if (info == null) {
            return null;
        }

        final Skill skill = info.getSkill();

        if (skill.getAbnormalType() == AbnormalType.LIFE_FORCE_OTHERS) {
            return null;
        }

        // Toggles are skipped, unless they are necessary to be always on.
        if (skill.isToggle() && !PlayerConfig.ALT_STORE_TOGGLES) {
            return null;
        }

        // Dances and songs are not kept in retail.
        if (skill.isDance() && !PlayerConfig.ALT_STORE_DANCES) {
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
                                .classIndex(player.getClassIndex())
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
                            .classIndex(player.getClassIndex())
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
