# Glass Client (Minecraft 1.21.11, Fabric)

## Build on GitHub (nothing to install)
1. Make a new repository and upload the contents of this folder (Add file > Upload files).
2. Check that `.github/workflows/build.yml` is there. If not: Add file > Create new file, type that path, paste the file's contents, commit.
3. Open the Actions tab and wait for "build" to finish.
4. Open the finished run and download "glass-client" under Artifacts. Unzip it.
5. Put `glass-client-1.0.0.jar` in `.minecraft/mods` with Fabric API for 1.21.11.

## Controls
- Right Shift: open or close the menu (rebind in Controls)
- Left click a module: on/off
- Right click a module: settings (scroll for more)
- Theme tab, Glass Theme: menu and HUD colors, opacity, corners, animation speed
- HUD tab, Module List: its own colors, side, background, roundness, spacing

Settings save to `config/glassclient.json`.
Check a server's rules before using client mods there.
