/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.source.doctree.DocCommentTree;
import com.sun.source.doctree.DocTree;
import com.sun.source.doctree.LinkTree;
import com.sun.source.doctree.LiteralTree;
import com.sun.source.doctree.ParamTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.util.DocTrees;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePathScanner;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.springframework.boot.configurationmetadata.ConfigurationMetadataProperty;
import org.springframework.boot.configurationmetadata.ConfigurationMetadataRepository;
import org.springframework.boot.configurationmetadata.ConfigurationMetadataRepositoryJsonBuilder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.FileSystemResource;

/**
 * The page with every setting of a server. The names and the defaults are those of the metadata of Spring Boot. The words
 * are taken from the sources: the metadata has none for a group, and loses the others when only a part of a module is
 * compiled again.
 */
public final class SettingsReference {
    /** Set by the task that writes the page. */
    private static final String WRITE = "settings.write";

    /** The first is written by hand, for a setting read by {@code @Value}; the first of a name counts. */
    private static final List<String> METADATA = List.of(
            "META-INF/additional-spring-configuration-metadata.json", "META-INF/spring-configuration-metadata.json");

    private static final String OURS = "l2nx.";
    private static final int MANY_VALUES = 10;

    private final ConfigurationMetadataRepository metadata;
    private final PropertySource<?> shipped;
    private final Predicate<String> reloadable;
    private final Map<String, DocCommentTree> comments = new HashMap<>();
    private final List<String> withoutWords = new ArrayList<>();
    private final TreeSet<String> left;
    private final StringBuilder page = new StringBuilder();

    private SettingsReference(
            ConfigurationMetadataRepository metadata, PropertySource<?> shipped, Predicate<String> reloadable) {
        this.metadata = metadata;
        this.shipped = shipped;
        this.reloadable = reloadable;
        left = metadata.getAllProperties().keySet().stream()
                .filter(name -> name.startsWith(OURS))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    /**
     * Compares the page with the code, or writes it when the task asks for that.
     *
     * @param head everything above the first setting
     * @param shipped the {@code application.yaml} inside the server, which has other defaults for some
     * @param reloadable by the prefix of a record: whether a reload changes it while the server runs
     */
    public static void check(Path file, String head, Path shipped, Predicate<String> reloadable) throws Exception {
        final SettingsReference reference = new SettingsReference(
                metadata(),
                new YamlPropertySourceLoader()
                        .load("shipped", new FileSystemResource(shipped))
                        .getFirst(),
                reloadable);
        final String expected = head + reference.render();
        assertThat(reference.withoutWords)
                .as("settings without a @param, which an operator would have to guess")
                .isEmpty();
        if (Boolean.getBoolean(WRITE)) {
            Files.writeString(file, expected);
        }
        assertThat(file)
                .as("the page lags behind the code: ./gradlew writeSettingsReference")
                .hasContent(expected);
    }

    private static ConfigurationMetadataRepository metadata() throws IOException {
        final ConfigurationMetadataRepositoryJsonBuilder builder = ConfigurationMetadataRepositoryJsonBuilder.create();
        for (String file : METADATA) {
            for (URL source :
                    Collections.list(SettingsReference.class.getClassLoader().getResources(file))) {
                try (InputStream json = source.openStream()) {
                    builder.withJsonResource(json);
                }
            }
        }
        return builder.build();
    }

    private String render() throws Exception {
        final Map<String, Class<?>> records = new TreeMap<>();
        for (var group : metadata.getAllGroups().values()) {
            for (var source : group.getSources().values()) {
                if (group.getId().startsWith(OURS) && (source.getType() != null)) {
                    final Class<?> type = Class.forName(source.getType());
                    if (type.isAnnotationPresent(ConfigurationProperties.class)) {
                        records.put(group.getId(), type);
                    }
                }
            }
        }
        for (Map.Entry<String, Class<?>> entry : records.entrySet()) {
            page.append("\n## ").append(entry.getKey()).append("\n\n");
            page.append(
                    reloadable.test(entry.getKey())
                            ? "`//reload config` changes these while the server runs."
                            : "Read at the start.");
            page.append("\n");
            group(entry.getKey(), entry.getKey(), entry.getValue(), "");
        }
        if (!left.isEmpty()) {
            page.append("\n## Others\n\nRead at the start.\n");
            table(left.stream()
                    .map(name -> metadata.getAllProperties().get(name))
                    .map(property -> List.of(code(property.getId()), defaultOf(property), property.getDescription()))
                    .toList());
        }
        return page.toString();
    }

    /** @param otherwise its words when it has none of its own */
    private void group(String root, String prefix, Class<?> type, String otherwise) throws Exception {
        final DocCommentTree comment = commentOf(type);
        final String words =
                comment == null || comment.getFullBody().isEmpty() ? otherwise : text(comment.getFullBody());
        if (!prefix.equals(root)) {
            page.append("\n### ").append(prefix.substring(root.length() + 1)).append("\n");
        }
        if (!words.isEmpty()) {
            page.append("\n").append(words).append("\n");
        }
        final List<List<String>> rows = new ArrayList<>();
        final Map<String, RecordComponent> inner = new LinkedHashMap<>();
        for (RecordComponent component : type.getRecordComponents()) {
            final String name = prefix + "." + kebab(component.getName());
            final ConfigurationMetadataProperty property =
                    metadata.getAllProperties().get(name);
            if (property == null) {
                inner.put(name, component);
                continue;
            }
            left.remove(name);
            final String meaning = param(comment, component.getName());
            if (meaning.isEmpty()) {
                withoutWords.add(name);
            }
            rows.add(List.of(
                    code(name.substring(root.length() + 1)), defaultOf(property), meaning + valuesOf(component)));
        }
        if (!rows.isEmpty()) {
            table(rows);
        }
        for (Map.Entry<String, RecordComponent> entry : inner.entrySet()) {
            final RecordComponent component = entry.getValue();
            group(root, entry.getKey(), component.getType(), sentence(param(comment, component.getName())));
        }
    }

    private void table(List<List<String>> rows) {
        final List<List<String>> all = Stream.concat(Stream.of(List.of("Setting", "Default", "Meaning")), rows.stream())
                .toList();
        final int[] widths = IntStream.range(0, 3)
                .map(column -> all.stream()
                        .mapToInt(row -> row.get(column).length())
                        .max()
                        .orElse(0))
                .toArray();
        page.append("\n");
        for (int i = 0; i < all.size(); i++) {
            line(all.get(i), widths);
            if (i == 0) {
                line(IntStream.of(widths).mapToObj("-"::repeat).toList(), widths);
            }
        }
    }

    private void line(List<String> cells, int[] widths) {
        page.append(IntStream.range(0, widths.length)
                .mapToObj(column -> cells.get(column)
                        + " ".repeat(widths[column] - cells.get(column).length()))
                .collect(Collectors.joining(" | ", "| ", " |\n")));
    }

    private String defaultOf(ConfigurationMetadataProperty property) {
        final Object own = shipped.getProperty(property.getId());
        final Object value = own != null ? own : listOf(property.getId()).orElse(property.getDefaultValue());
        if (value instanceof Collection<?> many) {
            return many.isEmpty()
                    ? "none"
                    : code(many.stream().map(String::valueOf).collect(Collectors.joining(", ")));
        }
        if (value instanceof Object[] many) {
            return many.length == 0
                    ? "none"
                    : code(Stream.of(many).map(String::valueOf).collect(Collectors.joining(", ")));
        }
        final String written = value == null ? "" : value.toString().replaceAll("^\\[(.*)]$", "$1");
        return written.isEmpty() ? "none" : code(written.replace("\n", "\\n"));
    }

    /** A list stands in the file with a number for each of its parts, and what they consist of. */
    private Optional<Object> listOf(String name) {
        final String values = Stream.of(((EnumerablePropertySource<?>) shipped).getPropertyNames())
                .filter(part -> part.startsWith(name + "["))
                .map(part -> (part.contains("].") ? part.substring(part.indexOf("].") + 2) + " " : "")
                        + shipped.getProperty(part))
                .collect(Collectors.joining(", "));
        return values.isEmpty() ? Optional.empty() : Optional.of(values);
    }

    private static String valuesOf(RecordComponent component) {
        final Type type = component.getGenericType() instanceof ParameterizedType many
                ? many.getActualTypeArguments()[0]
                : component.getType();
        if (!(type instanceof Class<?> values)
                || !values.isEnum()
                || (values.getEnumConstants().length > MANY_VALUES)) {
            return "";
        }
        return Stream.of(values.getEnumConstants())
                .map(value -> code(value.toString().toLowerCase(Locale.ROOT).replace('_', '-')))
                .collect(Collectors.joining(", ", " (", ")"));
    }

    private static String param(DocCommentTree comment, String name) {
        return comment == null
                ? ""
                : comment.getBlockTags().stream()
                        .filter(ParamTree.class::isInstance)
                        .map(ParamTree.class::cast)
                        .filter(tag -> tag.getName().getName().contentEquals(name))
                        .map(tag -> text(tag.getDescription()))
                        .findAny()
                        .orElse("");
    }

    private static String text(List<? extends DocTree> comment) {
        return comment.stream()
                .map(part -> switch (part) {
                    case LiteralTree literal -> code(nameOf(literal.getBody().getBody()));
                    case LinkTree link ->
                        code(link.getReference().getSignature().replaceAll("^.*[.#]", ""));
                    default -> part.toString();
                })
                .collect(Collectors.joining())
                .replaceAll("\\s+", " ")
                .strip();
    }

    /** A comment names another setting as the code does. */
    private static String nameOf(String literal) {
        return literal.matches("[a-z]+([A-Z][a-z]+)+") ? kebab(literal) : literal;
    }

    private static String code(String text) {
        return "`" + text.replace("|", "\\|") + "`";
    }

    private static String sentence(String words) {
        return words.isEmpty() ? "" : Character.toUpperCase(words.charAt(0)) + words.substring(1) + ".";
    }

    private static String kebab(String name) {
        return name.replaceAll("([A-Z])", "-$1").toLowerCase(Locale.ROOT);
    }

    private DocCommentTree commentOf(Class<?> type) throws Exception {
        final Class<?> outermost = outermost(type);
        if (!comments.containsKey(outermost.getName())) {
            read(sourceOf(outermost));
            comments.putIfAbsent(outermost.getName(), null);
        }
        return comments.get(type.getName());
    }

    private static Class<?> outermost(Class<?> type) {
        return type.getEnclosingClass() == null ? type : outermost(type.getEnclosingClass());
    }

    /** Its classes or its jar lie in the {@code build} folder of the module. */
    private static Path sourceOf(Class<?> type) throws URISyntaxException {
        Path module =
                Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
        while (!module.endsWith("build")) {
            module = module.getParent();
        }
        return module.resolveSibling("src/main/java").resolve(type.getName().replace('.', '/') + ".java");
    }

    private void read(Path source) throws IOException {
        final var compiler = ToolProvider.getSystemJavaCompiler();
        try (StandardJavaFileManager files = compiler.getStandardFileManager(null, null, null)) {
            final JavacTask task = (JavacTask)
                    compiler.getTask(null, files, null, List.of("-proc:none"), null, files.getJavaFileObjects(source));
            final DocTrees docs = DocTrees.instance(task);
            for (CompilationUnitTree unit : task.parse()) {
                new TreePathScanner<Void, String>() {
                    @Override
                    public Void visitClass(ClassTree type, String outside) {
                        final String name = outside + type.getSimpleName();
                        comments.put(name, docs.getDocCommentTree(getCurrentPath()));
                        return super.visitClass(type, name + "$");
                    }
                }.scan(unit, unit.getPackageName() + ".");
            }
        }
    }
}
