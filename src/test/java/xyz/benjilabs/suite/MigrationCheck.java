package xyz.benjilabs.suite;

import java.nio.file.*;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;

public class MigrationCheck {
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("plugin-check-");
        Logger log = Logger.getAnonymousLogger();
        try {
            for (String name : List.of("URLMap", "TabStats", "FallingTimber")) {
                Path old = dir.resolve(name);
                Path target = dir.resolve("BenjiLabs-" + name);
                LegacyData.importOnce(target, name, log);
                assert Files.notExists(target);
                Files.createDirectories(old.resolve("maps"));
                Files.writeString(old.resolve("config.yml"), "enabled: false");
                Files.writeString(old.resolve("player-data.yml"), "players: {}");
                Files.write(old.resolve("maps/42.png"), new byte[]{0, 1, 2, -1});
                if (name.equals("URLMap")) Files.createDirectory(target);
                LegacyData.importOnce(target, name, log);
                for (String file : List.of("config.yml", "player-data.yml", "maps/42.png")) {
                    assert Files.mismatch(old.resolve(file), target.resolve(file)) == -1;
                }
                Files.writeString(target.resolve("config.yml"), "enabled: true");
                LegacyData.importOnce(target, name, log);
                assert Files.readString(target.resolve("config.yml")).equals("enabled: true");
                assert Files.readString(old.resolve("config.yml")).equals("enabled: false");
            }
        } finally {
            try (var paths = Files.walk(dir)) {
                for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
        System.out.println("Migration and restart checks passed.");
    }
}
