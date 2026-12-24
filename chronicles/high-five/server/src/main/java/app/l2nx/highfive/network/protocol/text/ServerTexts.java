/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.text;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.TextKey;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Puts the words of a text together, the same for every protocol. */
@Component
@RequiredArgsConstructor
public class ServerTexts {
    private static final Pattern PARAMETER = Pattern.compile("\\$s(\\d+)");

    private final TextFiles files;
    private final ItemData items;
    private final NpcData npcs;
    private final SkillData skills;

    public String text(TextKey key, List<MessageParam> params, String language) {
        return text(key.bundle(), key.name(), params, language);
    }

    /** For a text whose key is no {@link TextKey}. */
    public String text(String bundle, String key, List<MessageParam> params, String language) {
        final String template = files.template(bundle, key, language);
        // In one pass, so that a name with a dollar sign in it stays a name.
        return PARAMETER.matcher(template).replaceAll(found -> {
            final int index = Integer.parseInt(found.group(1)) - 1;
            return Matcher.quoteReplacement(index < params.size() ? words(params.get(index), language) : found.group());
        });
    }

    private String words(MessageParam param, String language) {
        return switch (param) {
            case MessageParam.Text(String text) -> text;
            case MessageParam.PlayerName(String name) -> name;
            case MessageParam.OwnText(TextKey key) -> text(key, List.of(), language);
            // Without the separators a language would put into it.
            case MessageParam.Numeric(long number) -> Long.toString(number);
            case MessageParam.ItemTemplate(int id) -> items.getTemplate(id).getName();
            case MessageParam.NpcTemplate(int id) -> npcs.getTemplate(id).getName();
            case MessageParam.Skill(int id, int level) ->
                skills.getSkill(id, level).getName();
            default -> throw new IllegalArgumentException("No text of ours has a parameter like " + param);
        };
    }
}
