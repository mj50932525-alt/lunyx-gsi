package com.example.data

object ProjectGenerator {

    fun generateProjectFiles(config: VisualizerConfig): List<GeneratedFile> {
        val exeName = config.executableName.trim().ifEmpty { "LunyxCS2SpectatorESP" }
            .replace(Regex("[^A-Za-z0-9_]"), "")
            .ifEmpty { "LunyxCS2SpectatorESP" }
        val folderName = config.projectFolderName.trim().ifEmpty { "Lunyx-CS2-Spectator-ESP" }
        val port = config.port.coerceIn(1024, 65535)
        val token = config.authToken.trim().ifEmpty { "LUNYX-CS2-LOCAL-CHANGE-ME" }

        val cmake = generateCMakeLists(exeName)
        val readme = generateReadme(folderName, exeName, port, token)
        val mainCpp = CppSourceTemplate.generateMainCpp(config.copy(executableName = exeName, port = port, authToken = token))
        val gsiCfg = generateGsiConfig(port, token)
        val requirements = generateRequirements()
        val gitignore = generateGitignore()

        return listOf(
            GeneratedFile(
                relativePath = "CMakeLists.txt",
                fileName = "CMakeLists.txt",
                language = "cmake",
                description = "CMake 3.20+ build config with FetchContent for ImGui, nlohmann/json, cpp-httplib",
                content = cmake
            ),
            GeneratedFile(
                relativePath = "README.md",
                fileName = "README.md",
                language = "md",
                description = "Complete installation, Visual Studio 2022 build, CS2 CFG, and troubleshooting guide",
                content = readme
            ),
            GeneratedFile(
                relativePath = "src/main.cpp",
                fileName = "main.cpp",
                language = "cpp",
                description = "Complete Win32, DirectX 11, Dear ImGui, HTTP GSI server, and 2D tactical visualizer",
                content = mainCpp
            ),
            GeneratedFile(
                relativePath = "cfg/gamestate_integration.cfg",
                fileName = "gamestate_integration.cfg",
                language = "cfg",
                description = "CS2 Game State Integration config template (rename to gamestate_integration_lunyx.cfg in csgo/cfg)",
                content = gsiCfg
            ),
            GeneratedFile(
                relativePath = "cfg/gamestate_integration_lunyx.cfg",
                fileName = "gamestate_integration_lunyx.cfg",
                language = "cfg",
                description = "Ready-to-copy CS2 GSI config matching the gamestate_integration_*.cfg convention",
                content = gsiCfg
            ),
            GeneratedFile(
                relativePath = "requirements.txt",
                fileName = "requirements.txt",
                language = "txt",
                description = "Toolchain prerequisites and pinned C++ dependency versions",
                content = requirements
            ),
            GeneratedFile(
                relativePath = ".gitignore",
                fileName = ".gitignore",
                language = "git",
                description = "Build artifacts, Visual Studio cache, and CMake preset ignores",
                content = gitignore
            )
        )
    }

    private fun generateCMakeLists(exeName: String): String = """
cmake_minimum_required(VERSION 3.20)
project($exeName LANGUAGES CXX)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_WIN32_EXECUTABLE TRUE)

include(FetchContent)
FetchContent_Declare(imgui
  GIT_REPOSITORY https://github.com/ocornut/imgui.git
  GIT_TAG v1.91.9b
  GIT_SHALLOW TRUE)
FetchContent_GetProperties(imgui)
if(NOT imgui_POPULATED)
  FetchContent_Populate(imgui)
endif()

FetchContent_Declare(json
  GIT_REPOSITORY https://github.com/nlohmann/json.git
  GIT_TAG v3.12.0
  GIT_SHALLOW TRUE)
FetchContent_MakeAvailable(json)

FetchContent_Declare(httplib
  GIT_REPOSITORY https://github.com/yhirose/cpp-httplib.git
  GIT_TAG v0.18.3
  GIT_SHALLOW TRUE)
FetchContent_MakeAvailable(httplib)

add_executable($exeName
  src/main.cpp
  ${'$'}{imgui_SOURCE_DIR}/imgui.cpp
  ${'$'}{imgui_SOURCE_DIR}/imgui_draw.cpp
  ${'$'}{imgui_SOURCE_DIR}/imgui_tables.cpp
  ${'$'}{imgui_SOURCE_DIR}/imgui_widgets.cpp
  ${'$'}{imgui_SOURCE_DIR}/backends/imgui_impl_win32.cpp
  ${'$'}{imgui_SOURCE_DIR}/backends/imgui_impl_dx11.cpp)

target_include_directories($exeName PRIVATE
  ${'$'}{imgui_SOURCE_DIR}
  ${'$'}{imgui_SOURCE_DIR}/backends)
target_link_libraries($exeName PRIVATE
  d3d11 dxgi dwmapi nlohmann_json::nlohmann_json httplib::httplib)
target_compile_definitions($exeName PRIVATE
  UNICODE _UNICODE WIN32_LEAN_AND_MEAN NOMINMAX)
if(MSVC)
  target_compile_options($exeName PRIVATE /W4 /permissive-)
endif()
""".trimIndent() + "\n"

    private fun generateGsiConfig(port: Int, token: String): String = """
"LUNYX CS2 Spectator GSI v1"
{
  "uri" "http://127.0.0.1:$port"
  "timeout" "5.0"
  "buffer" "0.1"
  "throttle" "0.1"
  "heartbeat" "15.0"
  "auth"
  {
    "token" "$token"
  }
  "data"
  {
    "provider" "1"
    "map" "1"
    "round" "1"
    "allplayers_id" "1"
    "allplayers_state" "1"
    "allplayers_position" "1"
    "allplayers_weapons" "0"
    "allplayers_match_stats" "0"
  }
}
""".trimIndent() + "\n"

    private fun generateRequirements(): String = """
# LUNYX CS2 Spectator ESP — Requirements & Pinned Dependencies
# Note: This is a C++17 / CMake project. CMake FetchContent automatically
# downloads the C++ libraries below during the first configure step.

[System / Build Toolchain]
OS: Windows 10 / 11 (x64)
Compiler: Visual Studio 2022 (Desktop development with C++ workload, MSVC v143)
Build System: CMake >= 3.20
VCS: Git (available on PATH)
Graphics SDK: Windows 10/11 SDK (DirectX 11, DXGI, DWM)

[Fetched C++17 Dependencies (CMake FetchContent)]
ocornut/imgui == v1.91.9b
nlohmann/json == v3.12.0
yhirose/cpp-httplib == v0.18.3

[Game Requirement]
Counter-Strike 2 with Game State Integration (GSI) config placed in csgo/cfg/
""".trimIndent() + "\n"

    private fun generateGitignore(): String = """
# Build outputs
build/
out/
bin/
cmake-build-*/
CMakeFiles/
CMakeCache.txt
CMakeUserPresets.json

# Visual Studio
.vs/
*.sln
*.vcxproj*
*.user
*.suo
*.db
*.VC.db

# Binaries & debug symbols
*.exe
*.obj
*.pdb
*.ilk
*.lib
*.exp

# Editor & OS files
.vscode/
.idea/
Thumbs.db
.DS_Store
""".trimIndent() + "\n"

    private fun generateReadme(
        folderName: String,
        exeName: String,
        port: Int,
        token: String
    ): String = """
# LUNYX CS2 Spectator ESP (C++17)

A standalone Windows spectator-data visualization panel. It receives authorized Counter-Strike 2 Game State Integration (GSI) HTTP POSTs on `127.0.0.1:$port` and renders a 2D tactical view with configurable line and box markers using **DirectX 11** and **Dear ImGui**.

## What it does / does not do

- Reads `allplayers` position, team, name, and health data supplied by CS2 GSI while observing/spectating.
- Displays map name, live connection status, packet counters, and spectator player roster.
- Draws line markers, corner-bracket box markers, names, and health bars in a separate DirectX 11 window.
- Does **not** read game memory, inject into CS2, bypass anti-cheat, or draw over the game window.
- GSI does not provide a camera matrix. The view is a 2D world-coordinate projection, not an accurate camera-space overlay. Auto-fit rescales dynamically around the active player set; fixed mode uses a 4000-unit range.

## Project Structure

```text
$folderName/
├── CMakeLists.txt
├── README.md
├── src/
│   └── main.cpp
├── cfg/
│   ├── gamestate_integration.cfg
│   └── gamestate_integration_lunyx.cfg
├── requirements.txt
└── .gitignore
```

## Requirements

- Windows 10/11 (64-bit)
- Visual Studio 2022 with **Desktop development with C++**
- CMake 3.20+
- Git available in `PATH`
- Internet access on the first configure/build (CMake downloads Dear ImGui `v1.91.9b`, nlohmann/json `v3.12.0`, and cpp-httplib `v0.18.3`)

## Build Instructions

Open **x64 Native Tools Command Prompt for VS 2022**, then run:

```bat
cd path\to\$folderName
cmake -S . -B build -A x64
cmake --build build --config Release
```

Output executable:
```text
build\Release\$exeName.exe
```

## Configure Counter-Strike 2 (GSI)

1. Copy `cfg\gamestate_integration_lunyx.cfg` into your CS2 cfg directory:
   ```text
   ...\Steam\steamapps\common\Counter-Strike Global Offensive\game\csgo\cfg\
   ```
   *(If you use `gamestate_integration.cfg`, rename it to `gamestate_integration_lunyx.cfg` so CS2 auto-loads it via the `gamestate_integration_*.cfg` pattern.)*
2. Verify `auth.token` matches `g_token` in `src\main.cpp`:
   ```text
   $token
   ```
3. Launch `$exeName.exe` before starting/spectating a CS2 match.
4. Join a match as GOTV/spectator or observe a match. CS2 only emits `allplayers_*` position data while spectating.
5. The top bar displays `LISTENING :$port`, then transitions to `LIVE :$port` with the map name and CT/T counts.

## Controls

- **F8**: Toggle control panel visibility
- **Enable Visualization**: Pause/resume the tactical view
- **Line ESP / Box ESP**: Independent marker toggles
- **Show Player Names / Health Bars / Eliminated Players**: Display toggles
- **CT / T Team Colors**: Live RGBA color pickers
- **Line Thickness**: 1.0 px – 5.0 px
- **Box Size**: 16 px – 64 px
- **Projection Mode**: Auto-Fit (dynamic bounds) or Fixed Range (4000u)

## Troubleshooting

- **No players appearing:** Verify the CFG path and `gamestate_integration_*.cfg` filename; restart CS2 after copying the CFG; confirm you are spectating (not playing live).
- **401 Unauthorized:** Ensure `auth.token` in the CFG matches `g_token` in `src/main.cpp`.
- **Port already in use:** Close any other service listening on port `$port`, or change the port in both `src/main.cpp` (`kListenPort`) and the CFG `"uri"`.
- **CMake cannot download dependencies:** Verify internet access and `git --version` works in your command prompt, then rerun `cmake -S . -B build -A x64`.
""".trimIndent() + "\n"
}
