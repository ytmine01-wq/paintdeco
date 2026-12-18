# PaintDeco

Paper plugin for placing original image textures in Minecraft worlds.

## Development status

Early development. The current implementation adds a Java resource-pack builder, image placement with one persistent ItemDisplay per image, ownership checks, placement persistence, chunk-load cleanup, and a Geyser Bedrock pack/mapping exporter. It still needs full in-game validation against the exact Paper/Geyser/client versions before production use.

## Requirements

- Paper 26.3+
- Java 25+
- For Bedrock clients: Geyser-Spigot on the same Paper server (proxy-only Geyser needs the generated files copied to the proxy's Geyser data folder).

## Build

```bash
gradle clean build
```

## Images

Place PNG, JPG, or JPEG files in `plugins/PaintDeco/images/`. The filename without its extension is the image ID. Images are stored as ordinary textures in generated packs; they are not converted to map pixels. JPG files are losslessly re-encoded as PNG texture files during pack generation.

## Java resource pack setup

1. Run `/paintdeco reload` after adding images.
2. The plugin generates `plugins/PaintDeco/generated-packs/PaintDeco-Java.zip`.
3. Host that ZIP at a public direct-download HTTPS URL.
4. Put the URL in `plugins/PaintDeco/config.yml` under `resource-pack.url`.
5. Run `/paintdeco reload` again. The plugin computes SHA-1 and requests the pack from Java clients on join/reload.

The generated pack uses the Java 26.3 resource-pack format (97.1). It is a separate pack request; existing server resource packs are not edited on disk. Actual client-side stacking behavior should be verified with the server's existing pack configuration.

## Bedrock / Geyser setup

When Geyser-Spigot is detected, PaintDeco creates:
- `plugins/PaintDeco/bedrock/PaintDeco.mcpack`
- `plugins/Geyser-Spigot/packs/PaintDeco.mcpack`
- `plugins/Geyser-Spigot/custom_mappings/PaintDeco.json`

The mapping uses Geyser custom item definitions (v2) tied to the Java `item_model` component. Ensure `gameplay.enable-custom-content: true` in Geyser's config, then reload/restart Geyser so it loads the pack and mappings. Geyser does not convert Java packs automatically. If Geyser runs on a proxy, move the generated pack and mapping to that proxy's Geyser data directory. **Important:** Geyser core does not natively render Java `ItemDisplay` entities. The generated pack and item mappings are necessary but not sufficient for Bedrock world rendering. Install a compatible display-entity bridge extension, such as [GeyserDisplayEntity](https://github.com/GeyserExtensionists/GeyserDisplayEntity), and test the image plane, rotation, and aspect ratio on supported Bedrock clients. Without that bridge, Java image placements will not be visible to Bedrock clients.

If Geyser is absent, Java functionality is unaffected and Bedrock generation is skipped. If Geyser runs only on a proxy, set `geyser.force-generation: true`; the plugin exports the `.mcpack` and mapping under `plugins/PaintDeco/bedrock/` for manual copying to the proxy.

## Commands

All commands require `paintdeco.command` (default false).

- `/paintdeco reload` — reload config, ownership, images, regenerate packs, and request the Java pack for online players.
- `/paintdeco reload images` — rescan images and regenerate packs.
- `/paintdeco give <player> <image>` — give an image placement item to an online player.
- `/paintdeco owner add <player> <image>`
- `/paintdeco owner remove <player> <image>`
- `/paintdeco owner list <player>`
- `/paintdeco owner addall <player>`
- `/paintdeco owner removeall <player>`
- `/paintdeco owner unassigned`

Right-click a block face with the PaintDeco image item to place the image. Attack the display to remove it. Removing an installation does not delete the source image or its ownership records.

## Permissions

- `paintdeco.command` — command access (default false)
- `paintdeco.build` — bypass placement ownership checks (default false)
- `paintdeco.break` — bypass removal ownership checks (default false)

LuckPerms examples:

```
/lp group admin permission set paintdeco.command true
/lp group admin permission set paintdeco.build true
/lp group admin permission set paintdeco.break true
```

Images with no assigned owner can currently be placed/removed by any player; the plugin logs a warning on placement. Assign owners before opening a server to players if this is not desired.

Owner keys are UUIDs. Offline-mode and online-mode UUIDs differ; changing authentication mode does not automatically migrate ownership.
