package io.github.ytmine01.paintdeco;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class ImageRegistry {
    record ImageInfo(String id, String filename, int width, int height) {}
    private final PaintDecoPlugin plugin;
    private final Path directory;
    private final Map<String, ImageInfo> images = new LinkedHashMap<>();

    ImageRegistry(PaintDecoPlugin plugin) {
        this.plugin = plugin;
        this.directory = plugin.getDataFolder().toPath().resolve("images");
    }

    synchronized void reload() throws IOException {
        Files.createDirectories(directory);
        Map<String, ImageInfo> discovered = new LinkedHashMap<>();
        Set<String> presentIds = new java.util.HashSet<>();
        try (Stream<Path> paths = Files.list(directory)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                String filename = path.getFileName().toString();
                String lower = filename.toLowerCase(Locale.ROOT);
                if (!(lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg"))) continue;
                String id = filename.substring(0, filename.lastIndexOf('.'));
                presentIds.add(id);
                try {
                    BufferedImage image = ImageIO.read(path.toFile());
                    if (image == null) {
                        plugin.getLogger().warning("Unsupported or invalid image skipped: " + filename);
                        continue;
                    }
                    discovered.put(id, new ImageInfo(id, filename, image.getWidth(), image.getHeight()));
                } catch (IOException exception) {
                    plugin.getLogger().warning("Could not read " + filename + ": " + exception.getMessage());
                }
            }
        }
        Set<String> removed = plugin.owners().imageIds().stream().filter(id -> !presentIds.contains(id)).collect(Collectors.toSet());
        for (String id : removed) {
            OwnerStore.RemovedOwners owners = plugin.owners().removeImage(id);
            if (!owners.names().isEmpty()) {
                plugin.getLogger().warning(images.get(id).filename() + "에 연결된 소유권 정보 " + String.join(", ", owners.names()) + " 가 제거되었습니다.");
            }
        }
        images.clear();
        images.putAll(discovered);
        plugin.getLogger().info("Image scan complete: " + images.size() + " image(s), " + removed.size() + " removed.");
    }

    synchronized int size() { return images.size(); }
    synchronized List<String> unassigned(OwnerStore owners) {
        return images.keySet().stream().filter(id -> owners.ownersOf(id).isEmpty()).toList();
    }
    synchronized Map<String, ImageInfo> snapshot() { return Collections.unmodifiableMap(new LinkedHashMap<>(images)); }
}
