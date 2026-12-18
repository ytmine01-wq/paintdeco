# PaintDeco

Paper plugin for managing original image assets intended for in-world display.

## Development status

**Early development; not feature complete.** This version includes plugin bootstrap, image indexing, UUID-backed ownership persistence, ownership administration commands, and CI build automation. Actual in-world rendering, placement/break interaction, Java resource-pack generation/delivery, and Geyser/Bedrock pack generation are not implemented. Do not use this build expecting those features.

## Requirements
- Paper 26.3+
- Java 25+

## Build
```bash
gradle clean build
```
The JAR is written to `build/libs/`.

## Images
Place PNG, JPG, or JPEG files in `plugins/PaintDeco/images/`. The filename without its extension is the image ID. Original dimensions are indexed; images are not converted into map pixels.

## Commands
All commands require `paintdeco.command` (default false).
- `/paintdeco reload` — reload config, ownership data, and image index.
- `/paintdeco reload images` — rescan image files.
- `/paintdeco owner add <player> <image>`
- `/paintdeco owner remove <player> <image>`
- `/paintdeco owner list <player>`
- `/paintdeco owner addall <player>`
- `/paintdeco owner removeall <player>`
- `/paintdeco owner unassigned`

UUIDs are stored as owner keys. The last known name is retained for display. Offline-mode and online-mode UUIDs differ; changing authentication mode does not automatically migrate ownership.

## Permissions
- `paintdeco.command` — command access (default false)
- `paintdeco.build` — planned placement ownership bypass (default false)
- `paintdeco.break` — planned removal ownership bypass (default false)

LuckPerms examples:
```
/lp group admin permission set paintdeco.command true
/lp group admin permission set paintdeco.build true
/lp group admin permission set paintdeco.break true
```

## Roadmap
1. Safe placement/removal persistence and chunk lifecycle cleanup.
2. Resource-pack-based image rendering for Java clients.
3. Geyser detection and a separately generated Bedrock resource pack.
4. Automated integration tests against supported Paper versions.
