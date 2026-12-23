package dev.ironlog;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import org.junit.jupiter.api.Test;

/** Garante as fronteiras do monólito modular: quem pode depender de quem. */
class ModuleBoundariesTest {
    private static final Map<String, Set<String>> ALLOWED = Map.ofEntries(
        Map.entry("shared", Set.of()),
        Map.entry("player", Set.of()),
        Map.entry("identity", Set.of("player", "shared")),
        Map.entry("progression", Set.of("identity")),
        Map.entry("planning", Set.of("identity")),
        Map.entry("assessment", Set.of("identity", "achievements")),
        Map.entry("achievements", Set.of("identity", "progression")),
        Map.entry("messages", Set.of("identity")),
        Map.entry("missions", Set.of("identity", "progression", "achievements")),
        Map.entry("challenges", Set.of("identity", "progression", "missions", "achievements")),
        Map.entry("training", Set.of("identity", "progression", "missions", "challenges")),
        Map.entry("demo", Set.of("progression", "achievements")),
        Map.entry("analytics", Set.of("identity", "missions")));
    private static final Pattern REF = Pattern.compile("dev\\.ironlog\\.([a-z]+)\\.");

    @Test void modulosSoDependemDoPermitido() throws IOException {
        var root = Files.exists(Path.of("src/main/java")) ? Path.of("src/main/java/dev/ironlog") : Path.of("backend/src/main/java/dev/ironlog");
        try (Stream<Path> files = Files.walk(root)) {
            for (var file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                var relative = root.relativize(file);
                if (relative.getNameCount() < 2) continue; // classe na raiz, como a IronLogApplication
                var module = relative.getName(0).toString();
                assertTrue(ALLOWED.containsKey(module), "Módulo novo sem regra de dependência: " + module);
                var used = new TreeSet<String>();
                for (var line : Files.readAllLines(file)) {
                    if (line.startsWith("package ")) continue;
                    var m = REF.matcher(line);
                    while (m.find()) used.add(m.group(1));
                }
                used.remove(module);
                var forbidden = new TreeSet<>(used);
                forbidden.removeAll(ALLOWED.get(module));
                assertTrue(forbidden.isEmpty(), file.getFileName() + " (" + module + ") depende de " + forbidden);
            }
        }
    }
}
