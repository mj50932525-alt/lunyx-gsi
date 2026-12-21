# LUNYX CS2 Spectator ESP (C++17)

A Windows spectator-data visualization panel. It receives Counter-Strike 2 Game State Integration (GSI) POSTs on `127.0.0.1:3000` and renders a 2D tactical view with configurable line and box markers.

## What it does / does not do

- Reads `allplayers` position, team, name, and health data supplied by GSI while observing/spectating.
- Draws line markers, box markers, names, and health in a separate DirectX 11 window.
- Does **not** read game memory, inject into CS2, or draw over the game.
- GSI does not provide a camera matrix. The view is a 2D world-coordinate projection, not an accurate camera-space overlay. Auto-fit rescales around the current player set; fixed mode uses a fixed 4000-unit range.

## Requirements

- Windows 10/11
- Visual Studio 2022 with **Desktop development with C++**
- CMake 3.20+
- Git available in PATH
- Internet access on the first configure/build (CMake downloads Dear ImGui, nlohmann/json, and cpp-httplib)

## Build

Open **x64 Native Tools Command Prompt for VS 2022**, then:

```bat
cd path\to\Lunyx-CS2-Spectator-ESP
cmake -S . -B build -A x64
cmake --build build --config Release
```

Executable:
`build\Release\LunyxCS2SpectatorESP.exe`

## Configure CS2

1. Copy `cfg\gamestate_integration_lunyx.cfg` into:
   `...\Steam\steamapps\common\Counter-Strike Global Offensive\game\csgo\cfg\`
2. Keep the token identical in the CFG and `src\main.cpp`:
   `LUNYX-CS2-LOCAL-CHANGE-ME`
3. Start the panel before launching/observing CS2.
4. Join a match as GOTV/spectator or observe a match. GSI `allplayers_*` data is spectator-only.
5. The panel should show `LISTENING :3000`, then the map and player count.

## Controls

- F8: toggle control panel
- Enable ESP: show/hide the tactical view
- Line ESP / Box ESP: independent marker toggles
- CT/T colors, line thickness, box size
- Projection: auto-fit or fixed range

## Troubleshooting

- **No players:** verify the CFG path and filename; restart CS2 after adding the CFG; ensure you are spectating; check that local port 3000 is not occupied.
- **401 Unauthorized:** the `auth.token` in the CFG must match `g_token` in `src/main.cpp`.
- **Build cannot download dependencies:** connect to the internet and rerun CMake configure.
- **Port already in use:** close the other service using port 3000 or change the port in both the C++ source and CFG URI.

This project has not been compiled or tested in this environment.
