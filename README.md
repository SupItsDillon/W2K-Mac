#
# Please note that this was patched by AI, I am not liable for if anything breaks or does not work properly. Use at your own risk.
#
#
# W2K for macOS

Unofficial compatibility patch and Blackbox Mac Companion 1.3 for [W2K by videogamesm12](https://github.com/VideoGameSmash12/W2K). This project is independent of the original author, Mojang and Microsoft.

The patch supplies an empty command list when W2K disables Blackbox on macOS. It also disables W2K's Integrator module, which can create Swing menus inside Minecraft. The replacement window runs in a separate Java process and communicates with the game over standard input and output.

## Features and limits

The companion includes modules and settings, players, entities, block entities, inventory, maps, the Fantasia console and chat. The original Blackbox window and its optional integrations remain disabled. Full feature parity is not guaranteed. Chat and slash commands go to the current server. Treat moderation actions as live.

Version 1.3 batches table updates and limits the chat and console history. It records timing and memory diagnostics in Minecraft's logs/blackbox-mac-timing.log without logging message contents. Performance tests used simulated data. Live performance may vary.

## Build on Apple Silicon

Use Python 3.9 or newer and JDK 25. The script defaults to the Minecraft launcher's Java runtime on Apple Silicon. Set JAVA_HOME to a JDK 25 home if needed. MC_DIR defaults to ~/Library/Application Support/minecraft.

1. Launch Minecraft Java 26.2 once with Fabric Loader 0.20.1 using the official launcher. Install Fabric API 0.161.2+26.2 in the mods directory. The build uses the launcher libraries listed in build.py, including ASM 9.10.1, Brigadier 1.3.10, Guava 33.6.0-jre, Gson 2.14.0 and Log4j API 2.26.0. Other setups may require adjusting these paths.
2. Obtain the original W2K 3.0 JAR separately. This patch targets [commit f3381f2](https://github.com/VideoGameSmash12/W2K/tree/f3381f24800210bdb2b28c227039ba923ce1f607). The script verifies the exact JAR using SHA-256 and stops on a mismatch.
3. From the extracted project directory, run the following command with your original JAR path.

```sh
python3 build.py "/path/to/W2K-3.0.jar"
```

Supported original SHA-256 is `67c5816989348fbd74fb351073b10d8d4492dec8658f35f214386f6f343dc554`. A different build from the same commit may have a different hash.

## Install

Quit Minecraft. Back up your existing mods and move older W2K and Blackbox Mac JARs outside the mods directory. Copy both JARs from dist into mods alongside Fabric API. Start Fabric 26.2 and use Command-Tab to switch to Blackbox. Closing the companion window minimises it. Quitting Minecraft ends the companion.

To revert, quit Minecraft, remove both generated JARs and restore your backup.

## Licence

See [LICENSE](LICENSE) and [NOTICE.md](NOTICE.md). The repository contains source and build tools only. Keep generated files local. Review the licences of all bundled dependencies before redistributing any patched W2K binary.
