# BenjiLabs-URLMap

Turns direct HTTPS images into persistent in-game maps with fit, crop and stretch modes.

[Releases](https://github.com/BenJaminL11-AU/BenjiLabs-URLMap/releases) · Paper 26.4 · Java 25

## Install or upgrade

Stop the server and back up the world and plugin data together. Remove previous URLMap and BenjiLabs-URLMap JARs, place `BenjiLabs-URLMap-1.2.2.jar` in `plugins/` and restart Paper. This plugin runs independently.

On the first run, if `plugins/BenjiLabs-URLMap/` is absent or empty, the plugin copies the original `plugins/URLMap/` data there. The old folder is retained. For later changes, edit the BenjiLabs folder.

## Join messages and updates

On each join the player sees **BenjiLabs-URLMap has loaded.** The message is private. To hide it, set `show-load-message` to `false`.

The following defaults are in `plugins/BenjiLabs-URLMap/config.yml`.

```yaml
show-load-message: true
updates:
  enabled: false
  github-repository: 'BenJaminL11-AU/BenjiLabs-URLMap'
  check-interval-hours: 6
  notify-on-join: true
```

To enable update checks, change `updates.enabled` to `true` and restart. The plugin checks GitHub in the background on startup and every six hours. Players with `urlmap.update-notify` (operators by default) get a clickable alert on join only when a cached release is newer. Joins never trigger network requests. No updates are installed automatically.

## Plugin features

Hold one empty map in your main hand. Run `/urlmap <direct-HTTPS-image-URL> [fit|crop|stretch]`. Keep the same map selected until the image arrives.

| Mode | Result |
| --- | --- |
| `fit` | Preserves the whole image with black padding. This is the default. |
| `crop` | Fills the square by cropping the sides or top and bottom. |
| `stretch` | Resizes the image to fill the square. |

Images are rendered with Minecraft's map colours at 128 × 128 pixels. Transparent areas appear black. PNG, JPEG and the first frame of a GIF are supported. The limits are 8 MiB, 16 million pixels and 8192 pixels on each side.

### Permissions and network access

- `urlmap.create` is granted to all players by default. On public servers, restrict it to trusted users if appropriate. An operator can revoke access through a permissions plugin.
- `urlmap.admin` defaults to operators. Use `/urlmap allowall` to inspect the setting, `/urlmap allowall on` to accept public HTTPS hosts outside the list and `/urlmap allowall off` to restore the list.
- Keep `allow-all: false` for the trusted list. Enter exact hostnames under `hosts`. Downloads run from your server. Restrict outbound network access at the host level as a second precaution. Avoid links with secrets because commands can appear in server logs.
- Direct links must use HTTPS and a hostname. Redirects, numeric addresses, fragments and credentials in URLs are rejected. Only two image requests run at once. The per-player delay defaults to 10 seconds. Adjust `cooldown-seconds` and restart Paper.
- Back up `plugins/BenjiLabs-URLMap/maps/` with its matching world. Keep different worlds' images separate to avoid map ID collisions.

Bundled library credits are in [NOTICE](src/main/resources/META-INF/NOTICE). The accompanying Apache licence applies to the listed third-party libraries.

## Build and release

Use JDK 25 with `.\gradlew.bat clean build` in PowerShell or `sh gradlew clean build` on Linux and macOS. The build runs assertion checks and writes the JAR to `build/libs/`. The compile target is Paper API 26.4 build 64 alpha.

For a new release, update the version in `src/main/resources/plugin.yml`, build and commit. Publish a GitHub release tagged `vX.Y.Z` with its matching JAR attached.

## Compatibility

This is an independent Paper plugin. It is not affiliated with Mojang or Microsoft. The build targets an alpha Paper API. Test on a copy of your world before deployment.
