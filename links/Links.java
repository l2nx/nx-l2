import java.io.*;
import java.lang.classfile.*;
import java.lang.classfile.constantpool.*;
import java.lang.constant.ClassDesc;
import java.lang.management.*;
import java.net.URL;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

public class Links {
    static final Pattern NAME = Pattern.compile("(?:[\\w$]+\\.)+[A-Z][\\w$]*");
    static final ClassLoader L = Links.class.getClassLoader();
    static final Set<String> known = new HashSet<>();
    static int linked, failed;
    static final Map<String, String> byString = new LinkedHashMap<>();

    static String file(String t) { return t.replace('.', '/') + ".class"; }
    static boolean ofJdk(String t) { URL u = L.getResource(file(t)); return u != null && u.getProtocol().equals("jrt"); }

    static String place(String t) {
        URL u = L.getResource(file(t)); if (u == null) return null;
        String s = u.toString(); return s.substring(0, s.length() - file(t).length());
    }

    static boolean takes(String mode, String by, String named) {
        String at = place(by);
        return switch (mode) {
            case "all" -> true;
            case "lib" -> !at.startsWith("jrt:");
            case "same" -> at.equals(place(named));
            case "samelib" -> !at.startsWith("jrt:") && at.equals(place(named));
            default -> throw new IllegalArgumentException(mode);
        };
    }

    static void follow(Deque<String> todo, String mode) throws IOException {
        while (!todo.isEmpty()) {
            String t = todo.poll();
            try { Class.forName(t, false, L).getDeclaredMethods(); linked++; }
            catch (ClassNotFoundException | LinkageError e) { failed++; continue; }
            try (InputStream in = L.getResourceAsStream(file(t))) {
                if (in == null) continue;
                for (PoolEntry e : ClassFile.of().parse(in.readAllBytes()).constantPool()) {
                    if (e instanceof ClassEntry c) {
                        ClassDesc d = c.asSymbol(); while (d.isArray()) d = d.componentType();
                        if (d.isClassOrInterface()) { String s = d.descriptorString(); String n = s.substring(1, s.length() - 1).replace('/', '.'); if (known.add(n)) todo.add(n); }
                    } else if (!mode.equals("old") && e instanceof StringEntry x && NAME.matcher(x.stringValue()).matches() && L.getResource(file(x.stringValue())) != null) {
                        String n = x.stringValue();
                        if (mode.equals("roots")) { if (takes("samelib", t, n)) byString.putIfAbsent(n, t); }
                        else if (takes(mode, t, n) && known.add(n)) { if (n.contains("WeakHashtable")) System.out.println("LINKS " + mode + " found " + n); todo.add(n); }
                    }
                }
            }
        }
    }

    static long meta() { for (MemoryPoolMXBean p : ManagementFactory.getMemoryPoolMXBeans()) if (p.getName().equals("Metaspace")) return p.getUsage().getUsed(); return -1; }

    public static void main(String[] a) throws Exception {
        String mode = a[0];
        long m = meta(), t0 = System.nanoTime();
        Deque<String> todo = new ArrayDeque<>();
        for (Resource r : new PathMatchingResourcePatternResolver(L).getResources("classpath*:app/l2nx/**/*.class")) {
            String u = r.getURL().toString(); String n = u.substring(u.lastIndexOf("app/l2nx/"), u.length() - 6).replace('/', '.');
            if (known.add(n)) todo.add(n);
        }
        follow(todo, mode);
        System.out.printf("LINKS %-7s classes=%d failed=%d ms=%d metaspaceMB=%.1f%n", mode, linked, failed, (System.nanoTime() - t0) / 1_000_000, (meta() - m) / 1048576.0);
        if (!mode.equals("roots")) return;
        List<String> out = new ArrayList<>(); Set<String> done = new HashSet<>(); int jdk = 0, lib = 0, own = 0;
        boolean more = true;
        while (more) {
            more = false;
            for (Map.Entry<String, String> s : new ArrayList<>(byString.entrySet())) {
                if (!done.add(s.getKey()) || !known.add(s.getKey())) continue;
                more = true; int before = linked;
                follow(new ArrayDeque<>(List.of(s.getKey())), "roots");
                int n = linked - before; String who = ofJdk(s.getValue()) ? "jdk" : s.getValue().startsWith("app.l2nx.") ? "own" : "lib";
                if (who.equals("jdk")) jdk += n; else if (who.equals("own")) own += n; else lib += n;
                out.add(String.format("%6d %s %s <- %s", n, who, s.getKey(), s.getValue()));
            }
        }
        out.sort(Comparator.reverseOrder());
        System.out.printf("ROOTS n=%d classes: jdk=%d lib=%d own=%d%n", out.size(), jdk, lib, own);
        out.stream().limit(25).forEach(x -> System.out.println("ROOT " + x));
    }
}
